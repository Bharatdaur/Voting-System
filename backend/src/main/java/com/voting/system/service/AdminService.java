package com.voting.system.service;

import com.voting.system.audit.AuditService;
import com.voting.system.dto.admin.AdminDtos.AdminDashboardResponse;
import com.voting.system.dto.admin.AdminDtos.AssignContestantsRequest;
import com.voting.system.dto.admin.AdminDtos.AuditLogResponse;
import com.voting.system.dto.admin.AdminDtos.ContestantRequest;
import com.voting.system.dto.admin.AdminDtos.ContestantResponse;
import com.voting.system.dto.admin.AdminDtos.ParticipantItemResponse;
import com.voting.system.dto.admin.AdminDtos.PollDetailResponse;
import com.voting.system.dto.admin.AdminDtos.PollParticipationResponse;
import com.voting.system.dto.admin.AdminDtos.PollRequest;
import com.voting.system.dto.admin.AdminDtos.PollResponse;
import com.voting.system.dto.admin.AdminDtos.VoterStatusUpdateRequest;
import com.voting.system.dto.admin.AdminDtos.VoterSummaryResponse;
import com.voting.system.dto.results.ResultDtos.PollResultsResponse;
import com.voting.system.entity.ContestantEntity;
import com.voting.system.entity.PollContestantEntity;
import com.voting.system.entity.PollEntity;
import com.voting.system.entity.PollStatus;
import com.voting.system.entity.Role;
import com.voting.system.entity.UserEntity;
import com.voting.system.entity.VoterPollParticipationEntity;
import com.voting.system.exception.BadRequestException;
import com.voting.system.exception.ConflictException;
import com.voting.system.exception.ResourceNotFoundException;
import com.voting.system.mapper.DtoMapper;
import com.voting.system.repository.AuditLogRepository;
import com.voting.system.repository.BallotRepository;
import com.voting.system.repository.ContestantRepository;
import com.voting.system.repository.PollContestantRepository;
import com.voting.system.repository.PollRepository;
import com.voting.system.repository.RefreshTokenRepository;
import com.voting.system.repository.UserRepository;
import com.voting.system.repository.VoterPollParticipationRepository;
import com.voting.system.security.AuthenticatedUser;
import com.voting.system.security.SecurityContextHelper;
import com.voting.system.util.ClientIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final PollRepository pollRepository;
    private final ContestantRepository contestantRepository;
    private final PollContestantRepository pollContestantRepository;
    private final VoterPollParticipationRepository participationRepository;
    private final BallotRepository ballotRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditLogRepository auditLogRepository;
    private final ResultService resultService;
    private final ReportExportService reportExportService;
    private final AuditService auditService;
    private final DtoMapper dtoMapper;

    public AdminService(
        UserRepository userRepository,
        PollRepository pollRepository,
        ContestantRepository contestantRepository,
        PollContestantRepository pollContestantRepository,
        VoterPollParticipationRepository participationRepository,
        BallotRepository ballotRepository,
        RefreshTokenRepository refreshTokenRepository,
        AuditLogRepository auditLogRepository,
        ResultService resultService,
        ReportExportService reportExportService,
        AuditService auditService,
        DtoMapper dtoMapper
    ) {
        this.userRepository = userRepository;
        this.pollRepository = pollRepository;
        this.contestantRepository = contestantRepository;
        this.pollContestantRepository = pollContestantRepository;
        this.participationRepository = participationRepository;
        this.ballotRepository = ballotRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditLogRepository = auditLogRepository;
        this.resultService = resultService;
        this.reportExportService = reportExportService;
        this.auditService = auditService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboard() {
        List<PollResponse> recentPolls = pollRepository.findRecentPolls().stream()
            .limit(5)
            .map(this::toPollResponseWithCounts)
            .toList();

        return new AdminDashboardResponse(
            pollRepository.count(),
            pollRepository.countByStatus(PollStatus.OPEN),
            pollRepository.countByStatus(PollStatus.SCHEDULED),
            contestantRepository.count(),
            userRepository.countByRole(Role.VOTER),
            userRepository.countByRoleAndActive(Role.VOTER, true),
            ballotRepository.count(),
            recentPolls
        );
    }

    @Transactional(readOnly = true)
    public List<VoterSummaryResponse> listVoters(String search, Boolean active) {
        Map<UUID, Long> counts = new HashMap<>();
        for (Object[] row : participationRepository.countParticipationPerVoter()) {
            counts.put((UUID) row[0], (Long) row[1]);
        }
        return userRepository.searchVoters(search, active).stream()
            .map(v -> dtoMapper.toVoterSummary(v, counts.getOrDefault(v.getId(), 0L)))
            .toList();
    }

    @Transactional
    public VoterSummaryResponse updateVoterStatus(
        UUID voterId,
        VoterStatusUpdateRequest request,
        HttpServletRequest httpRequest
    ) {
        AuthenticatedUser admin = SecurityContextHelper.requireCurrentUser();
        UserEntity voter = userRepository.findById(voterId)
            .orElseThrow(() -> new ResourceNotFoundException("Voter not found."));

        if (voter.getRole() != Role.VOTER) {
            throw new BadRequestException("Status updates through this endpoint apply only to VOTER accounts.");
        }

        boolean nextActive = request.active();
        voter.setActive(nextActive);
        if (!nextActive) {
            voter.setTokenVersion(voter.getTokenVersion() + 1);
            refreshTokenRepository.revokeAllForUser(voter.getId(), Instant.now());
        }
        UserEntity saved = userRepository.save(voter);

        auditService.logEvent(
            admin.userId(),
            Role.ADMIN,
            nextActive ? "VOTER_ACTIVATED" : "VOTER_DEACTIVATED",
            "USER",
            saved.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest),
            "Voter enrollment=" + saved.getEnrollmentNumber() + " active=" + nextActive
        );

        long participated = participationRepository.countByVoter_Id(saved.getId());
        return dtoMapper.toVoterSummary(saved, participated);
    }

    @Transactional
    public PollResponse createPoll(PollRequest request, HttpServletRequest httpRequest) {
        validatePollTimes(request.startTime(), request.endTime());
        AuthenticatedUser admin = SecurityContextHelper.requireCurrentUser();
        UserEntity adminEntity = userRepository.findById(admin.userId())
            .orElseThrow(() -> new ResourceNotFoundException("Admin account not found."));

        PollEntity poll = new PollEntity();
        poll.setTitle(request.title().trim());
        poll.setDescription(request.description() != null ? request.description().trim() : null);
        poll.setCategory(request.category().trim());
        poll.setStartTime(request.startTime());
        poll.setEndTime(request.endTime());
        poll.setStatus(PollStatus.DRAFT);
        poll.setCreatedBy(adminEntity);

        PollEntity saved = pollRepository.save(poll);

        auditService.logEvent(
            admin.userId(),
            Role.ADMIN,
            "POLL_CREATED",
            "POLL",
            saved.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest),
            "Created poll '" + saved.getTitle() + "'"
        );

        return toPollResponseWithCounts(saved);
    }

    @Transactional(readOnly = true)
    public List<PollResponse> listPolls(PollStatus status) {
        List<PollEntity> polls = status != null
            ? pollRepository.findByStatusOrderByStartTimeAsc(status)
            : pollRepository.findAllByOrderByCreatedAtDesc();
        return polls.stream().map(this::toPollResponseWithCounts).toList();
    }

    @Transactional(readOnly = true)
    public PollDetailResponse getPollDetail(UUID pollId) {
        PollEntity poll = pollRepository.findById(pollId)
            .orElseThrow(() -> new ResourceNotFoundException("Poll not found."));
        List<ContestantResponse> contestants = pollContestantRepository.findByPollIdWithContestant(pollId).stream()
            .map(pc -> dtoMapper.toContestantResponse(pc.getContestant()))
            .toList();
        return new PollDetailResponse(toPollResponseWithCounts(poll), contestants);
    }

    @Transactional
    public PollResponse updatePoll(UUID pollId, PollRequest request, HttpServletRequest httpRequest) {
        validatePollTimes(request.startTime(), request.endTime());
        AuthenticatedUser admin = SecurityContextHelper.requireCurrentUser();
        PollEntity poll = pollRepository.findById(pollId)
            .orElseThrow(() -> new ResourceNotFoundException("Poll not found."));

        if (poll.getStatus() == PollStatus.CLOSED || poll.getStatus() == PollStatus.ARCHIVED) {
            throw new ConflictException("POLL_LOCKED", "Closed or archived polls cannot be edited.");
        }

        poll.setTitle(request.title().trim());
        poll.setDescription(request.description() != null ? request.description().trim() : null);
        poll.setCategory(request.category().trim());
        poll.setStartTime(request.startTime());
        poll.setEndTime(request.endTime());

        PollEntity saved = pollRepository.save(poll);

        auditService.logEvent(
            admin.userId(),
            Role.ADMIN,
            "POLL_UPDATED",
            "POLL",
            saved.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest),
            "Updated poll '" + saved.getTitle() + "'"
        );

        return toPollResponseWithCounts(saved);
    }

    @Transactional
    public PollResponse schedulePoll(UUID pollId, HttpServletRequest httpRequest) {
        AuthenticatedUser admin = SecurityContextHelper.requireCurrentUser();
        PollEntity poll = pollRepository.findById(pollId)
            .orElseThrow(() -> new ResourceNotFoundException("Poll not found."));

        if (poll.getStatus() != PollStatus.DRAFT) {
            throw new ConflictException("INVALID_TRANSITION", "Only DRAFT polls can be scheduled.");
        }
        if (pollContestantRepository.countByPoll_Id(pollId) < 2) {
            throw new ConflictException("INSUFFICIENT_CONTESTANTS", "Assign at least 2 contestants before scheduling a poll.");
        }

        poll.setStatus(PollStatus.SCHEDULED);
        PollEntity saved = pollRepository.save(poll);
        auditService.logEvent(admin.userId(), Role.ADMIN, "POLL_SCHEDULED", "POLL", saved.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest), "Scheduled poll '" + saved.getTitle() + "'");
        return toPollResponseWithCounts(saved);
    }

    @Transactional
    public PollResponse openPoll(UUID pollId, HttpServletRequest httpRequest) {
        AuthenticatedUser admin = SecurityContextHelper.requireCurrentUser();
        PollEntity poll = pollRepository.findById(pollId)
            .orElseThrow(() -> new ResourceNotFoundException("Poll not found."));

        if (poll.getStatus() != PollStatus.DRAFT && poll.getStatus() != PollStatus.SCHEDULED) {
            throw new ConflictException("INVALID_TRANSITION", "Only DRAFT or SCHEDULED polls can be opened.");
        }
        if (pollContestantRepository.countByPoll_Id(pollId) < 2) {
            throw new ConflictException("INSUFFICIENT_CONTESTANTS", "Assign at least 2 contestants before opening a poll.");
        }

        poll.setStatus(PollStatus.OPEN);
        PollEntity saved = pollRepository.save(poll);
        auditService.logEvent(admin.userId(), Role.ADMIN, "POLL_OPENED", "POLL", saved.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest), "Opened poll '" + saved.getTitle() + "'");
        return toPollResponseWithCounts(saved);
    }

    @Transactional
    public PollResponse closePoll(UUID pollId, HttpServletRequest httpRequest) {
        AuthenticatedUser admin = SecurityContextHelper.requireCurrentUser();
        PollEntity poll = pollRepository.findById(pollId)
            .orElseThrow(() -> new ResourceNotFoundException("Poll not found."));

        if (poll.getStatus() != PollStatus.OPEN) {
            throw new ConflictException("INVALID_TRANSITION", "Only OPEN polls can be closed.");
        }

        poll.setStatus(PollStatus.CLOSED);
        PollEntity saved = pollRepository.save(poll);
        auditService.logEvent(admin.userId(), Role.ADMIN, "POLL_CLOSED", "POLL", saved.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest), "Closed poll '" + saved.getTitle() + "'");
        return toPollResponseWithCounts(saved);
    }

    @Transactional
    public PollResponse archivePoll(UUID pollId, HttpServletRequest httpRequest) {
        AuthenticatedUser admin = SecurityContextHelper.requireCurrentUser();
        PollEntity poll = pollRepository.findById(pollId)
            .orElseThrow(() -> new ResourceNotFoundException("Poll not found."));

        if (poll.getStatus() != PollStatus.CLOSED) {
            throw new ConflictException("INVALID_TRANSITION", "Only CLOSED polls can be archived.");
        }

        poll.setStatus(PollStatus.ARCHIVED);
        PollEntity saved = pollRepository.save(poll);
        auditService.logEvent(admin.userId(), Role.ADMIN, "POLL_ARCHIVED", "POLL", saved.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest), "Archived poll '" + saved.getTitle() + "'");
        return toPollResponseWithCounts(saved);
    }

    @Transactional
    public ContestantResponse createContestant(ContestantRequest request, HttpServletRequest httpRequest) {
        validatePhotoUrl(request.photoUrl());
        AuthenticatedUser admin = SecurityContextHelper.requireCurrentUser();

        ContestantEntity contestant = new ContestantEntity();
        contestant.setFullName(request.fullName().trim());
        contestant.setDepartment(request.department().trim());
        contestant.setStudyYear(request.studyYear());
        contestant.setDescription(request.description() != null ? request.description().trim() : null);
        contestant.setPhotoUrl(blankToNull(request.photoUrl()));

        ContestantEntity saved = contestantRepository.save(contestant);
        auditService.logEvent(admin.userId(), Role.ADMIN, "CONTESTANT_CREATED", "CONTESTANT", saved.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest), "Added contestant '" + saved.getFullName() + "'");
        return dtoMapper.toContestantResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ContestantResponse> listContestants(String search) {
        return contestantRepository.searchContestants(search).stream()
            .map(dtoMapper::toContestantResponse)
            .toList();
    }

    @Transactional
    public ContestantResponse updateContestant(UUID contestantId, ContestantRequest request, HttpServletRequest httpRequest) {
        validatePhotoUrl(request.photoUrl());
        AuthenticatedUser admin = SecurityContextHelper.requireCurrentUser();
        ContestantEntity contestant = contestantRepository.findById(contestantId)
            .orElseThrow(() -> new ResourceNotFoundException("Contestant not found."));

        contestant.setFullName(request.fullName().trim());
        contestant.setDepartment(request.department().trim());
        contestant.setStudyYear(request.studyYear());
        contestant.setDescription(request.description() != null ? request.description().trim() : null);
        contestant.setPhotoUrl(blankToNull(request.photoUrl()));

        ContestantEntity saved = contestantRepository.save(contestant);
        auditService.logEvent(admin.userId(), Role.ADMIN, "CONTESTANT_UPDATED", "CONTESTANT", saved.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest), "Updated contestant '" + saved.getFullName() + "'");
        return dtoMapper.toContestantResponse(saved);
    }

    @Transactional
    public void deleteContestant(UUID contestantId, HttpServletRequest httpRequest) {
        AuthenticatedUser admin = SecurityContextHelper.requireCurrentUser();
        ContestantEntity contestant = contestantRepository.findById(contestantId)
            .orElseThrow(() -> new ResourceNotFoundException("Contestant not found."));

        if (ballotRepository.existsByContestantId(contestantId) || pollContestantRepository.existsByContestant_Id(contestantId)) {
            throw new ConflictException(
                "CONTESTANT_IN_USE",
                "Cannot delete a contestant assigned to polls or linked to existing ballots. Unassign from draft polls first."
            );
        }

        contestantRepository.delete(contestant);
        auditService.logEvent(admin.userId(), Role.ADMIN, "CONTESTANT_DELETED", "CONTESTANT", contestantId.toString(),
            ClientIpUtil.resolveClientIp(httpRequest), "Deleted contestant '" + contestant.getFullName() + "'");
    }

    @Transactional
    public List<ContestantResponse> assignContestantsToPoll(
        UUID pollId,
        AssignContestantsRequest request,
        HttpServletRequest httpRequest
    ) {
        AuthenticatedUser admin = SecurityContextHelper.requireCurrentUser();
        PollEntity poll = pollRepository.findById(pollId)
            .orElseThrow(() -> new ResourceNotFoundException("Poll not found."));

        if (poll.getStatus() == PollStatus.CLOSED || poll.getStatus() == PollStatus.ARCHIVED) {
            throw new ConflictException("POLL_LOCKED", "Cannot modify contestants of a closed or archived poll.");
        }

        for (UUID contestantId : request.contestantIds()) {
            ContestantEntity contestant = contestantRepository.findById(contestantId)
                .orElseThrow(() -> new ResourceNotFoundException("Contestant not found: " + contestantId));

            if (!pollContestantRepository.existsByPoll_IdAndContestant_Id(pollId, contestantId)) {
                PollContestantEntity link = new PollContestantEntity();
                link.setPoll(poll);
                link.setContestant(contestant);
                pollContestantRepository.save(link);
            }
        }

        auditService.logEvent(admin.userId(), Role.ADMIN, "POLL_CONTESTANTS_ASSIGNED", "POLL", pollId.toString(),
            ClientIpUtil.resolveClientIp(httpRequest), "Assigned " + request.contestantIds().size() + " contestant(s) to poll");

        return pollContestantRepository.findByPollIdWithContestant(pollId).stream()
            .map(pc -> dtoMapper.toContestantResponse(pc.getContestant()))
            .toList();
    }

    @Transactional
    public void removeContestantFromPoll(UUID pollId, UUID contestantId, HttpServletRequest httpRequest) {
        AuthenticatedUser admin = SecurityContextHelper.requireCurrentUser();
        PollEntity poll = pollRepository.findById(pollId)
            .orElseThrow(() -> new ResourceNotFoundException("Poll not found."));

        if (poll.getStatus() != PollStatus.DRAFT && poll.getStatus() != PollStatus.SCHEDULED) {
            throw new ConflictException("POLL_ACTIVE_OR_CLOSED", "Contestants can only be removed while poll is DRAFT or SCHEDULED.");
        }
        if (ballotRepository.existsByPollIdAndContestantId(pollId, contestantId)) {
            throw new ConflictException("BALLOTS_EXIST", "Cannot remove a contestant who has already received ballots.");
        }

        PollContestantEntity link = pollContestantRepository.findByPoll_IdAndContestant_Id(pollId, contestantId)
            .orElseThrow(() -> new ResourceNotFoundException("Contestant is not assigned to this poll."));
        pollContestantRepository.delete(link);

        auditService.logEvent(admin.userId(), Role.ADMIN, "POLL_CONTESTANT_REMOVED", "POLL", pollId.toString(),
            ClientIpUtil.resolveClientIp(httpRequest), "Removed contestant " + contestantId + " from poll");
    }

    @Transactional(readOnly = true)
    public PollResultsResponse getPollResults(UUID pollId) {
        return resultService.calculatePollResults(pollId);
    }

    @Transactional
    public byte[] exportPollResults(UUID pollId, String format, HttpServletRequest httpRequest) {
        AuthenticatedUser admin = SecurityContextHelper.requireCurrentUser();
        PollResultsResponse results = resultService.calculatePollResults(pollId);
        String normalizedFormat = format == null ? "csv" : format.trim().toLowerCase();

        byte[] content = switch (normalizedFormat) {
            case "csv" -> reportExportService.exportCsv(results);
            case "pdf" -> reportExportService.exportPdf(results);
            default -> throw new BadRequestException("INVALID_FORMAT", "Supported export formats are 'csv' and 'pdf'.");
        };

        auditService.logEvent(
            admin.userId(),
            Role.ADMIN,
            "REPORT_EXPORTED",
            "POLL",
            pollId.toString(),
            ClientIpUtil.resolveClientIp(httpRequest),
            "Exported poll results as " + normalizedFormat.toUpperCase()
        );
        return content;
    }

    /**
     * Exposes voter turnout participation for a poll WITHOUT ever linking to ballot choices.
     */
    @Transactional(readOnly = true)
    public PollParticipationResponse getPollParticipation(UUID pollId) {
        PollEntity poll = pollRepository.findById(pollId)
            .orElseThrow(() -> new ResourceNotFoundException("Poll not found."));

        long eligible = userRepository.countByRoleAndActive(Role.VOTER, true);
        List<VoterPollParticipationEntity> records = participationRepository.findParticipantsByPollId(pollId);

        List<ParticipantItemResponse> participants = records.stream()
            .map(r -> new ParticipantItemResponse(
                r.getVoter().getId(),
                r.getVoter().getFullName(),
                r.getVoter().getEnrollmentNumber(),
                r.getParticipationStatus(),
                r.getSubmittedAt()
            ))
            .toList();

        double pct = eligible > 0 ? Math.round((records.size() * 10000.0) / eligible) / 100.0 : 0.0;
        return new PollParticipationResponse(poll.getId(), poll.getTitle(), eligible, records.size(), pct, participants);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getAuditLogs(String action, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        return auditLogRepository.findFiltered(action, PageRequest.of(safePage, safeSize))
            .map(dtoMapper::toAuditLogResponse);
    }

    private PollResponse toPollResponseWithCounts(PollEntity poll) {
        long contestants = pollContestantRepository.countByPoll_Id(poll.getId());
        long participants = participationRepository.countByPoll_Id(poll.getId());
        return dtoMapper.toPollResponse(poll, contestants, participants);
    }

    private static void validatePollTimes(Instant startTime, Instant endTime) {
        if (!endTime.isAfter(startTime)) {
            throw new BadRequestException("INVALID_TIME_WINDOW", "End time must be strictly after start time.");
        }
    }

    private static void validatePhotoUrl(String photoUrl) {
        if (photoUrl != null && !photoUrl.isBlank()) {
            String trimmed = photoUrl.trim().toLowerCase();
            if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) {
                throw new BadRequestException("INVALID_PHOTO_URL", "Photo URL must begin with http:// or https://.");
            }
        }
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
