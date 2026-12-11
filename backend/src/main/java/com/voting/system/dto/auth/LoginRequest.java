package com.voting.system.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginRequest(
    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    String email,

    @NotBlank(message = "Password is required")
    @Size(max = 128)
    String password,

    @Pattern(regexp = "^(\\d{6})?$", message = "TOTP code must be 6 digits")
    String totpCode
) {}
