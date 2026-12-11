package com.voting.system.dto.auth;

import com.voting.system.entity.Role;
import java.time.Instant;
import java.util.UUID;

public record UserProfileResponse(
    UUID id,
    String fullName,
    String email,
    String enrollmentNumber,
    Role role,
    boolean active,
    boolean emailVerified,
    boolean mfaEnabled,
    Instant createdAt
) {}
