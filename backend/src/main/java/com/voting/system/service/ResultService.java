package com.voting.system.service;

import com.voting.system.dto.results.ResultDtos.ContestantRankingItem;
import com.voting.system.dto.results.ResultDtos.PollResultsResponse;
import com.voting.system.entity.PollEntity;
import com.voting.system.entity.Role;
import com.voting.system.exception.ResourceNotFoundException;
import com.voting.system.repository.BallotRepository;
import com.voting.system.repository.BallotRepository.ContestantVoteTallyProjection;
import com.voting.system.repository.PollRepository;
import com.voting.system.repository.UserRepository;
import com.voting.system.repository.VoterPollParticipationRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes aggregate poll results strictly from anonymous BALLOTS via COUNT() and GROUP BY.
 * Never exposes voter identities or individual ballot timestamps.
 */
@Service
public class ResultService {

    private final PollRepository pollRepository;
    private final BallotRepository ballotRepository;
    private final VoterPollParticipationRepository participationRepository;
    private final UserRepository userRepository;

    public ResultService(
        PollRepository pollRepository,
        BallotRepository ballotRepository,
        VoterPollParticipationRepository participationRepository,
        UserRepository userRepository
    ) {
        this.pollRepository = pollRepository;
        this.ballotRepository = ballotRepository;
        this.participationRepository = participationRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PollResultsResponse calculatePollResults(UUID pollId) {
        PollEntity poll = pollRepository.findById(pollId)
            .orElseThrow(() -> new ResourceNotFoundException("Poll not found."));

        List<ContestantVoteTallyProjection> rows = ballotRepository.aggregateResultsByPollId(pollId);
        long totalVotesCounted = rows.stream()
            .mapToLong(r -> r.getTotalVotes() != null ? r.getTotalVotes() : 0L)
            .sum();

        long totalEligibleVoters = userRepository.countByRoleAndActive(Role.VOTER, true);
        long totalTurnout = participationRepository.countByPoll_Id(pollId);
        double turnoutPercentage = totalEligibleVoters > 0
            ? roundTwoDecimals((totalTurnout * 100.0) / totalEligibleVoters)
            : 0.0;

        Map<Long, Integer> countFrequencies = new HashMap<>();
        for (ContestantVoteTallyProjection row : rows) {
            long votes = row.getTotalVotes() != null ? row.getTotalVotes() : 0L;
            countFrequencies.merge(votes, 1, Integer::sum);
        }

        List<ContestantRankingItem> rankings = new ArrayList<>();
        int currentRank = 0;
        long previousVotes = -1;

        for (int i = 0; i < rows.size(); i++) {
            ContestantVoteTallyProjection row = rows.get(i);
            long votes = row.getTotalVotes() != null ? row.getTotalVotes() : 0L;
            if (i == 0 || votes != previousVotes) {
                currentRank = i + 1;
                previousVotes = votes;
            }
            boolean isTie = countFrequencies.getOrDefault(votes, 0) > 1;
            double votePct = totalVotesCounted > 0
                ? roundTwoDecimals((votes * 100.0) / totalVotesCounted)
                : 0.0;

            rankings.add(new ContestantRankingItem(
                row.getContestantId(),
                row.getFullName(),
                row.getDepartment(),
                row.getStudyYear(),
                row.getPhotoUrl(),
                votes,
                votePct,
                currentRank,
                isTie
            ));
        }

        List<ContestantRankingItem> winners = totalVotesCounted > 0
            ? rankings.stream().filter(item -> item.rank() == 1).toList()
            : List.of();
        boolean hasTieForFirst = winners.size() > 1;

        return new PollResultsResponse(
            poll.getId(),
            poll.getTitle(),
            poll.getCategory(),
            poll.getStatus(),
            totalEligibleVoters,
            totalTurnout,
            turnoutPercentage,
            totalVotesCounted,
            hasTieForFirst,
            winners,
            rankings
        );
    }

    private static double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
