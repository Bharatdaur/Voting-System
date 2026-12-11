package com.voting.system.security;

import com.voting.system.entity.Role;
import java.util.UUID;

public record AuthenticatedUser(
    UUID userId,
    String email,
    Role role,
    int tokenVersion
) {}
