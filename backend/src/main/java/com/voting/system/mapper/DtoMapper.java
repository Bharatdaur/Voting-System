package com.voting.system.mapper;

import com.voting.system.dto.admin.AdminDtos.AuditLogResponse;
import com.voting.system.dto.admin.AdminDtos.ContestantResponse;
import com.voting.system.dto.admin.AdminDtos.PollResponse;
import com.voting.system.dto.admin.AdminDtos.VoterSummaryResponse;
import com.voting.system.dto.auth.UserProfileResponse;
import com.voting.system.entity.AuditLogEntity;
import com.voting.system.entity.ContestantEntity;
import com.voting.system.entity.PollEntity;
import com.voting.system.entity.UserEntity;
import org.springframework.stereotype.Component;

@Component
public class DtoMapper {

    public UserProfileResponse toUserProfile(UserEntity user) {
        return new UserProfileResponse(
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getEnrollmentNumber(),
            user.getRole(),
            user.isActive(),
            user.isEmailVerified(),
            user.isMfaEnabled(),
            user.getCreatedAt()
        );
    }

    public PollResponse toPollResponse(PollEntity poll, long contestantCount, long participationCount) {
        return new PollResponse(
            poll.getId(),
            poll.getTitle(),
            poll.getDescription(),
            poll.getCategory(),
            poll.getStartTime(),
            poll.getEndTime(),
            poll.getStatus(),
            poll.getCreatedBy().getId(),
            poll.getCreatedBy().getFullName(),
            contestantCount,
            participationCount,
            poll.getCreatedAt(),
            poll.getUpdatedAt()
        );
    }

    public ContestantResponse toContestantResponse(ContestantEntity contestant) {
        return new ContestantResponse(
            contestant.getId(),
            contestant.getFullName(),
            contestant.getDepartment(),
            contestant.getStudyYear(),
            contestant.getDescription(),
            contestant.getPhotoUrl(),
            contestant.getCreatedAt()
        );
    }

    public VoterSummaryResponse toVoterSummary(UserEntity voter, long pollsParticipatedCount) {
        return new VoterSummaryResponse(
            voter.getId(),
            voter.getFullName(),
            voter.getEmail(),
            voter.getEnrollmentNumber(),
            voter.isActive(),
            voter.isEmailVerified(),
            pollsParticipatedCount,
            voter.getCreatedAt()
        );
    }

    public AuditLogResponse toAuditLogResponse(AuditLogEntity entity) {
        return new AuditLogResponse(
            entity.getId(),
            entity.getActorId(),
            entity.getActorRole() != null ? entity.getActorRole().name() : null,
            entity.getAction(),
            entity.getTargetType(),
            entity.getTargetId(),
            entity.getIpAddress(),
            entity.getDetails(),
            entity.getCreatedAt()
        );
    }
}
