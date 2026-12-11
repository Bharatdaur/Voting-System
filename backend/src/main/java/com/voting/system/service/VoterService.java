package com.voting.system.service;

import com.voting.system.audit.AuditService;
import com.voting.system.dto.admin.AdminDtos.ContestantResponse;
import com.voting.system.dto.auth.UserProfileResponse;
import com.voting.system.dto.results.ResultDtos.PollResultsResponse;
import com.voting.system.dto.voter.VoterDtos.CastVoteRequest;
import com.voting.system.dto.voter.VoterDtos.VoteConfirmationResponse;
import com.voting.system.dto.voter.VoterDtos.VoterDashboardResponse;
import com.voting.system.dto.voter.VoterDtos.VoterPollDetailResponse;
import com.voting.system.dto.voter.VoterDtos.VoterPollSummaryResponse;
import com.voting.system.dto.voter.VoterDtos.VoterProfileUpdateRequest;
import com.voting.system.dto.voter.VoterDtos.VotingHistoryItemResponse;
import com.voting.system.entity.BallotEntity;
import com.voting.system.entity.PollEntity;
import com.voting.system.entity.PollStatus;
import com.voting.system.entity.Role;
import com.voting.system.entity.UserEntity;
import com.voting.system.entity.VoterPollParticipationEntity;
import com.voting.system.exception.BadRequestException;
import com.voting.system.exception.ConflictException;
import com.voting.system.exception.ForbiddenException;
import com.voting.system.exception.ResourceNotFoundException;
import com.voting.system.mapper.DtoMapper;
import com.voting.system.repository.BallotRepository;
import com.voting.system.repository.PollContestantRepository;
import com.voting.system.repository.PollRepository;
import com.voting.system.repository.UserRepository;
import com.voting.system.repository.VoterPollParticipationRepository;
import com.voting.system.security.AuthenticatedUser;
import com.voting.system.security.SecurityContextHelper;
import com.voting.system.util.ClientIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VoterService {

    private static final List<PollStatus> VOTER_VISIBLE_STATUSES =
        List.of(PollStatus.OPEN, PollStatus.SCHEDULED, PollStatus.CLOSED, PollStatus.ARCHIVED);

    private final UserRepository userRepository;
    private final PollRepository pollRepository;
    private final PollContestantRepository pollContestantRepository;
    private final VoterPollParticipationRepository participationRepository;
    private final BallotRepository ballotRepository;
    private final ResultService resultService;
    private final AuditService auditService;
    private final DtoMapper dtoMapper;

    public VoterService(
        UserRepository userRepository,
        PollRepository pollRepository,
        PollContestantRepository pollContestantRepository,
        VoterPollParticipationRepository participationRepository,
        BallotRepository ballotRepository,
        ResultService resultService,
        AuditService auditService,
        DtoMapper dtoMapper
    ) {
        this.userRepository = userRepository;
        this.pollRepository = pollRepository;
        this.pollContestantRepository = pollContestantRepository;
        this.participationRepository = participationRepository;
        this.ballotRepository = ballotRepository;
        this.resultService = resultService;
        this.auditService = auditService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public VoterDashboardResponse getDashboard() {
        AuthenticatedUser current = SecurityContextHelper.requireCurrentUser();
        UserEntity voter = userRepository.findById(current.userId())
            .orElseThrow(() -> new ResourceNotFoundException("Voter account not found."));

        Set<UUID> votedPollIds = new HashSet<>(participationRepository.findVotedPollIdsByVoterId(voter.getId()));
        List<PollEntity> openPolls = pollRepository.findByStatusOrderByStartTimeAsc(PollStatus.OPEN);
        long upcomingCount = pollRepository.countByStatus(PollStatus.SCHEDULED);

        List<VoterPollSummaryResponse> activePollSummaries = openPolls.stream()
            .map(p -> toVoterPollSummary(p, votedPollIds.contains(p.getId())))
            .toList();

        return new VoterDashboardResponse(
            voter.getFullName(),
            voter.getEnrollmentNumber(),
            openPolls.size(),
            upcomingCount,
            votedPollIds.size(),
            activePollSummaries
        );
    }

    @Transactional
    public UserProfileResponse updateProfile(VoterProfileUpdateRequest request, HttpServletRequest httpRequest) {
        AuthenticatedUser current = SecurityContextHelper.requireCurrentUser();
        UserEntity voter = userRepository.findById(current.userId())
            .orElseThrow(() -> new ResourceNotFoundException("Voter account not found."));

        voter.setFullName(request.fullName().trim());
        UserEntity saved = userRepository.save(voter);

        auditService.logEvent(
            saved.getId(),
            Role.VOTER,
            "VOTER_PROFILE_UPDATED",
            "USER",
            saved.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest),
            "Updated permitted profile fields"
        );
        return dtoMapper.toUserProfile(saved);
    }

    @Transactional(readOnly = true)
    public List<VoterPollSummaryResponse> listPolls(PollStatus status) {
        AuthenticatedUser current = SecurityContextHelper.requireCurrentUser();
        Set<UUID> votedPollIds = new HashSet<>(participationRepository.findVotedPollIdsByVoterId(current.userId()));

        List<PollEntity> polls;
        if (status != null) {
            if (status == PollStatus.DRAFT) {
                return List.of();
            }
            polls = pollRepository.findByStatusOrderByStartTimeAsc(status);
        } else {
            polls = pollRepository.findByStatusInOrderByStartTimeAsc(VOTER_VISIBLE_STATUSES);
        }

        return polls.stream()
            .map(p -> toVoterPollSummary(p, votedPollIds.contains(p.getId())))
            .toList();
    }

    @Transactional(readOnly = true)
    public VoterPollDetailResponse getPollDetail(UUID pollId) {
        AuthenticatedUser current = SecurityContextHelper.requireCurrentUser();
        PollEntity poll = requireVoterVisiblePoll(pollId);
        boolean hasVoted = participationRepository.existsByPoll_IdAndVoter_Id(pollId, current.userId());
        List<ContestantResponse> contestants = pollContestantRepository.findByPollIdWithContestant(pollId).stream()
            .map(pc -> dtoMapper.toContestantResponse(pc.getContestant()))
            .toList();
        return new VoterPollDetailResponse(toVoterPollSummary(poll, hasVoted), contestants);
    }

    @Transactional(readOnly = true)
    public List<ContestantResponse> getPollContestants(UUID pollId) {
        requireVoterVisiblePoll(pollId);
        return pollContestantRepository.findByPollIdWithContestant(pollId).stream()
            .map(pc -> dtoMapper.toContestantResponse(pc.getContestant()))
            .toList();
    }

    /**
     * Critical transactional voting operation:
     * 1. Verifies active VOTER account and OPEN poll within [startTime, endTime].
     * 2. Verifies contestant belongs to the poll.
     * 3. Inserts participation record (enforcing UNIQUE(poll_id, voter_id) at DB level).
     * 4. Inserts anonymous ballot (NO voter_id) in the same ACID transaction.
     * 5. Never logs voter identity alongside contestant selection.
     */
    @Transactional
    public VoteConfirmationResponse castVote(
        UUID pollId,
        CastVoteRequest request,
        HttpServletRequest httpRequest
    ) {
        AuthenticatedUser current = SecurityContextHelper.requireCurrentUser();
        if (current.role() != Role.VOTER) {
            throw new ForbiddenException("Only voters may cast ballots.");
        }

        UserEntity voter = userRepository.findById(current.userId())
            .orElseThrow(() -> new ResourceNotFoundException("Voter account not found."));
        if (!voter.isActive()) {
            throw new ForbiddenException("Inactive voter accounts cannot cast votes.");
        }

        PollEntity poll = pollRepository.findById(pollId)
            .orElseThrow(() -> new ResourceNotFoundException("Poll not found."));

        Instant now = Instant.now();
        if (poll.getStatus() != PollStatus.OPEN) {
            throw new ConflictException("POLL_NOT_OPEN", "This poll is not currently open for voting.");
        }
        if (now.isBefore(poll.getStartTime()) || now.isAfter(poll.getEndTime())) {
            throw new ConflictException("OUTSIDE_VOTING_WINDOW", "Voting is closed outside the scheduled time window.");
        }

        if (!pollContestantRepository.existsByPoll_IdAndContestant_Id(pollId, request.contestantId())) {
            throw new BadRequestException("INVALID_CONTESTANT", "Selected contestant does not belong to this poll.");
        }

        if (participationRepository.existsByPoll_IdAndVoter_Id(pollId, voter.getId())) {
            throw new ConflictException("ALREADY_VOTED", "You have already voted in this poll.");
        }

        VoterPollParticipationEntity participation = new VoterPollParticipationEntity();
        participation.setPoll(poll);
        participation.setVoter(voter);
        participation.setParticipationStatus("SUBMITTED");
        participation.setSubmittedAt(now);
        participationRepository.saveAndFlush(participation);

        BallotEntity ballot = new BallotEntity();
        ballot.setPollId(poll.getId());
        ballot.setContestantId(request.contestantId());
        ballot.setSubmittedAt(now);
        ballotRepository.saveAndFlush(ballot);

        // Privacy rule: NEVER log contestantId together with voterId
        auditService.logEvent(
            voter.getId(),
            Role.VOTER,
            "VOTE_SUBMITTED",
            "POLL",
            poll.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest),
            "Voter participation recorded for poll"
        );

        return new VoteConfirmationResponse(
            poll.getId(),
            poll.getTitle(),
            "SUBMITTED",
            "Your anonymous vote has been recorded.",
            now
        );
    }

    @Transactional(readOnly = true)
    public List<VotingHistoryItemResponse> getVotingHistory() {
        AuthenticatedUser current = SecurityContextHelper.requireCurrentUser();
        return participationRepository.findHistoryByVoterId(current.userId()).stream()
            .map(vpp -> new VotingHistoryItemResponse(
                vpp.getPoll().getId(),
                vpp.getPoll().getTitle(),
                vpp.getPoll().getCategory(),
                vpp.getPoll().getStatus(),
                vpp.getParticipationStatus(),
                vpp.getSubmittedAt()
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public PollResultsResponse getClosedPollResults(UUID pollId) {
        PollEntity poll = requireVoterVisiblePoll(pollId);
        if (poll.getStatus() != PollStatus.CLOSED && poll.getStatus() != PollStatus.ARCHIVED) {
            throw new ForbiddenException("Results are published only after the poll is closed.");
        }
        return resultService.calculatePollResults(pollId);
    }

    private PollEntity requireVoterVisiblePoll(UUID pollId) {
        PollEntity poll = pollRepository.findById(pollId)
            .orElseThrow(() -> new ResourceNotFoundException("Poll not found."));
        if (poll.getStatus() == PollStatus.DRAFT) {
            throw new ResourceNotFoundException("Poll not found.");
        }
        return poll;
    }

    private VoterPollSummaryResponse toVoterPollSummary(PollEntity poll, boolean hasVoted) {
        Instant now = Instant.now();
        boolean currentlyOpen = poll.getStatus() == PollStatus.OPEN
            && !now.isBefore(poll.getStartTime())
            && !now.isAfter(poll.getEndTime());
        long contestantCount = pollContestantRepository.countByPoll_Id(poll.getId());

        return new VoterPollSummaryResponse(
            poll.getId(),
            poll.getTitle(),
            poll.getDescription(),
            poll.getCategory(),
            poll.getStartTime(),
            poll.getEndTime(),
            poll.getStatus(),
            contestantCount,
            hasVoted,
            currentlyOpen
        );
    }
}
