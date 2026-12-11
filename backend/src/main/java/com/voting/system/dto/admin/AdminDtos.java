package com.voting.system.dto.admin;

import com.voting.system.entity.PollStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AdminDtos {

    private AdminDtos() {}

    public record PollRequest(
        @NotBlank(message = "Poll title is required")
        @Size(min = 3, max = 150, message = "Title must be 3-150 characters")
        String title,

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        String description,

        @NotBlank(message = "Category is required")
        @Size(min = 2, max = 80, message = "Category must be 2-80 characters")
        String category,

        @NotNull(message = "Start time is required")
        Instant startTime,

        @NotNull(message = "End time is required")
        Instant endTime
    ) {}

    public record PollResponse(
        UUID id,
        String title,
        String description,
        String category,
        Instant startTime,
        Instant endTime,
        PollStatus status,
        UUID createdById,
        String createdByName,
        long contestantCount,
        long participationCount,
        Instant createdAt,
        Instant updatedAt
    ) {}

    public record ContestantRequest(
        @NotBlank(message = "Contestant name is required")
        @Size(min = 2, max = 120, message = "Name must be 2-120 characters")
        String fullName,

        @NotBlank(message = "Department is required")
        @Size(min = 2, max = 80, message = "Department must be 2-80 characters")
        String department,

        @jakarta.validation.constraints.Min(value = 1, message = "Study year must be between 1 and 6")
        @jakarta.validation.constraints.Max(value = 6, message = "Study year must be between 1 and 6")
        int studyYear,

        @Size(max = 2000)
        String description,

        @Size(max = 500)
        String photoUrl
    ) {}

    public record ContestantResponse(
        UUID id,
        String fullName,
        String department,
        int studyYear,
        String description,
        String photoUrl,
        Instant createdAt
    ) {}

    public record PollDetailResponse(
        PollResponse poll,
        List<ContestantResponse> contestants
    ) {}

    public record AssignContestantsRequest(
        @NotNull(message = "Contestant IDs list is required")
        @jakarta.validation.constraints.NotEmpty(message = "At least one contestant ID is required")
        List<UUID> contestantIds
    ) {}

    public record VoterSummaryResponse(
        UUID id,
        String fullName,
        String email,
        String enrollmentNumber,
        boolean active,
        boolean emailVerified,
        long pollsParticipatedCount,
        Instant createdAt
    ) {}

    public record VoterStatusUpdateRequest(
        @NotNull(message = "Active flag is required")
        Boolean active
    ) {}

    public record ParticipantItemResponse(
        UUID voterId,
        String fullName,
        String enrollmentNumber,
        String participationStatus,
        Instant submittedAt
    ) {}

    public record PollParticipationResponse(
        UUID pollId,
        String pollTitle,
        long totalEligibleVoters,
        long totalParticipated,
        double turnoutPercentage,
        List<ParticipantItemResponse> participants
    ) {}

    public record AuditLogResponse(
        UUID id,
        UUID actorId,
        String actorRole,
        String action,
        String targetType,
        String targetId,
        String ipAddress,
        String details,
        Instant createdAt
    ) {}

    public record AdminDashboardResponse(
        long totalPolls,
        long openPolls,
        long scheduledPolls,
        long totalContestants,
        long totalVoters,
        long activeVoters,
        long totalBallotsCast,
        List<PollResponse> recentPolls
    ) {}
}
