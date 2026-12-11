package com.voting.system.dto.auth;

public record MfaSetupResponse(
    String secret,
    String otpauthUri
) {}
