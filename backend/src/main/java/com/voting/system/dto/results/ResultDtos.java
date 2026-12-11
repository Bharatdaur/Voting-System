package com.voting.system.dto.results;

import com.voting.system.entity.PollStatus;
import java.util.List;
import java.util.UUID;

public final class ResultDtos {

    private ResultDtos() {}

    public record ContestantRankingItem(
        UUID contestantId,
        String fullName,
        String department,
        int studyYear,
        String photoUrl,
        long voteCount,
        double votePercentage,
        int rank,
        boolean tie
    ) {}

    public record PollResultsResponse(
        UUID pollId,
        String title,
        String category,
        PollStatus status,
        long totalEligibleVoters,
        long totalTurnout,
        double turnoutPercentage,
        long totalVotesCounted,
        boolean hasTieForFirst,
        List<ContestantRankingItem> winners,
        List<ContestantRankingItem> rankings
    ) {}
}
