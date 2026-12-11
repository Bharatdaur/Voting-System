package com.voting.system.dto.voter;

import com.voting.system.dto.admin.AdminDtos.ContestantResponse;
import com.voting.system.entity.PollStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class VoterDtos {

    private VoterDtos() {}

    public record VoterProfileUpdateRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120, message = "Full name must be 2-120 characters")
        String fullName
    ) {}

    public record VoterPollSummaryResponse(
        UUID id,
        String title,
        String description,
        String category,
        Instant startTime,
        Instant endTime,
        PollStatus status,
        long contestantCount,
        boolean hasVoted,
        boolean votingCurrentlyOpen
    ) {}

    public record VoterPollDetailResponse(
        VoterPollSummaryResponse poll,
        List<ContestantResponse> contestants
    ) {}

    public record CastVoteRequest(
        @NotNull(message = "Contestant ID is required")
        UUID contestantId
    ) {}

    public record VoteConfirmationResponse(
        UUID pollId,
        String pollTitle,
        String participationStatus,
        String message,
        Instant submittedAt
    ) {}

    public record VotingHistoryItemResponse(
        UUID pollId,
        String pollTitle,
        String category,
        PollStatus pollStatus,
        String participationStatus,
        Instant submittedAt
    ) {}

    public record VoterDashboardResponse(
        String voterName,
        String enrollmentNumber,
        long openPollsCount,
        long upcomingPollsCount,
        long votesCastCount,
        List<VoterPollSummaryResponse> activePolls
    ) {}
}
