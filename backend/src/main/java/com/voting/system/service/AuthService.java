package com.voting.system.service;

import com.voting.system.audit.AuditService;
import com.voting.system.config.SecurityProperties;
import com.voting.system.dto.auth.ChangePasswordRequest;
import com.voting.system.dto.auth.ForgotPasswordRequest;
import com.voting.system.dto.auth.LoginRequest;
import com.voting.system.dto.auth.MessageResponse;
import com.voting.system.dto.auth.MfaDisableRequest;
import com.voting.system.dto.auth.MfaSetupResponse;
import com.voting.system.dto.auth.MfaVerifyRequest;
import com.voting.system.dto.auth.RegisterRequest;
import com.voting.system.dto.auth.ResetPasswordRequest;
import com.voting.system.dto.auth.UserProfileResponse;
import com.voting.system.entity.PasswordResetTokenEntity;
import com.voting.system.entity.RefreshTokenEntity;
import com.voting.system.entity.Role;
import com.voting.system.entity.UserEntity;
import com.voting.system.exception.BadRequestException;
import com.voting.system.exception.ConflictException;
import com.voting.system.exception.ForbiddenException;
import com.voting.system.exception.TooManyRequestsException;
import com.voting.system.exception.UnauthorizedException;
import com.voting.system.mapper.DtoMapper;
import com.voting.system.repository.PasswordResetTokenRepository;
import com.voting.system.repository.RefreshTokenRepository;
import com.voting.system.repository.UserRepository;
import com.voting.system.security.AuthenticatedUser;
import com.voting.system.security.CookieService;
import com.voting.system.security.JwtTokenService;
import com.voting.system.security.RateLimitService;
import com.voting.system.security.SecurityContextHelper;
import com.voting.system.security.TotpService;
import com.voting.system.util.AesGcmCryptoUtil;
import com.voting.system.util.ClientIpUtil;
import com.voting.system.util.TokenHashUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    // Pre-computed dummy BCrypt hash to mitigate user-enumeration timing differences
    private static final String DUMMY_BCRYPT_HASH =
        "$2a$12$R9h/cIPz0gi.URNNX3kh2OPST9/PgBkqquzi.Ss7KIUgO2t0jWMUW";

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final CookieService cookieService;
    private final RateLimitService rateLimitService;
    private final TotpService totpService;
    private final AesGcmCryptoUtil aesGcmCryptoUtil;
    private final AuditService auditService;
    private final SecurityProperties properties;
    private final DtoMapper dtoMapper;

    public AuthService(
        UserRepository userRepository,
        RefreshTokenRepository refreshTokenRepository,
        PasswordResetTokenRepository passwordResetTokenRepository,
        PasswordEncoder passwordEncoder,
        JwtTokenService jwtTokenService,
        CookieService cookieService,
        RateLimitService rateLimitService,
        TotpService totpService,
        AesGcmCryptoUtil aesGcmCryptoUtil,
        AuditService auditService,
        SecurityProperties properties,
        DtoMapper dtoMapper
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.cookieService = cookieService;
        this.rateLimitService = rateLimitService;
        this.totpService = totpService;
        this.aesGcmCryptoUtil = aesGcmCryptoUtil;
        this.auditService = auditService;
        this.properties = properties;
        this.dtoMapper = dtoMapper;
    }

    @Transactional
    public UserProfileResponse register(RegisterRequest request, HttpServletRequest httpRequest) {
        String normalizedEmail = request.email().trim().toLowerCase();
        String normalizedEnrollment = request.enrollmentNumber().trim().toUpperCase();

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("DUPLICATE_EMAIL", "An account with this email already exists.");
        }
        if (userRepository.existsByEnrollmentNumberIgnoreCase(normalizedEnrollment)) {
            throw new ConflictException("DUPLICATE_ENROLLMENT", "An account with this enrollment number already exists.");
        }

        UserEntity user = new UserEntity();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setEnrollmentNumber(normalizedEnrollment);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        // Role is strictly enforced server-side; voters can never self-assign ADMIN
        user.setRole(Role.VOTER);
        user.setActive(true);
        user.setEmailVerified(false);
        user.setTokenVersion(1);

        UserEntity saved = userRepository.save(user);

        auditService.logEvent(
            saved.getId(),
            Role.VOTER,
            "VOTER_REGISTERED",
            "USER",
            saved.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest),
            "New voter registered with enrollment " + saved.getEnrollmentNumber()
        );

        return dtoMapper.toUserProfile(saved);
    }

    @Transactional(noRollbackFor = {UnauthorizedException.class, ForbiddenException.class, TooManyRequestsException.class})
    public UserProfileResponse login(
        LoginRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        String ip = ClientIpUtil.resolveClientIp(httpRequest);
        String email = request.email().trim().toLowerCase();
        String rateKey = ip + ":" + email;

        if (!rateLimitService.allowLoginAttempt(rateKey)) {
            auditService.logSecurityEventIndependent(null, null, "LOGIN_RATE_LIMITED", "AUTH", email, ip, "Exceeded login attempt threshold");
            throw new TooManyRequestsException("Too many login attempts. Please wait a few minutes and try again.");
        }

        Optional<UserEntity> userOpt = userRepository.findByEmailIgnoreCase(email);
        if (userOpt.isEmpty()) {
            passwordEncoder.matches(request.password(), DUMMY_BCRYPT_HASH);
            auditService.logSecurityEventIndependent(null, null, "LOGIN_FAILED", "AUTH", null, ip, "Invalid login attempt");
            throw new UnauthorizedException("Invalid email or password.");
        }

        UserEntity user = userOpt.get();
        Instant now = Instant.now();

        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            auditService.logSecurityEventIndependent(user.getId(), user.getRole(), "LOGIN_LOCKED", "USER", user.getId().toString(), ip, "Attempted login on locked account");
            throw new ForbiddenException("Account temporarily locked due to multiple failed attempts. Please try again later.");
        }

        if (!user.isActive()) {
            auditService.logSecurityEventIndependent(user.getId(), user.getRole(), "LOGIN_INACTIVE", "USER", user.getId().toString(), ip, "Attempted login on deactivated account");
            throw new ForbiddenException("Account is deactivated. Please contact the administrator.");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);
            if (attempts >= properties.getRateLimit().getLoginMaxAttempts()) {
                user.setLockedUntil(now.plus(properties.getRateLimit().getLockoutMinutes(), ChronoUnit.MINUTES));
                auditService.logSecurityEventIndependent(user.getId(), user.getRole(), "ACCOUNT_LOCKED", "USER", user.getId().toString(), ip, "Account locked after failed login attempts");
            } else {
                auditService.logSecurityEventIndependent(user.getId(), user.getRole(), "LOGIN_FAILED", "USER", user.getId().toString(), ip, "Incorrect password");
            }
            userRepository.save(user);
            throw new UnauthorizedException("Invalid email or password.");
        }

        // Enforce Admin TOTP MFA when enabled
        if (user.getRole() == Role.ADMIN && user.isMfaEnabled()) {
            if (request.totpCode() == null || request.totpCode().isBlank()) {
                throw new UnauthorizedException("MFA_REQUIRED", "Multi-factor authentication code is required.");
            }
            String secret = aesGcmCryptoUtil.decrypt(user.getMfaSecretEncrypted());
            if (!totpService.verifyCode(secret, request.totpCode())) {
                auditService.logSecurityEventIndependent(user.getId(), user.getRole(), "ADMIN_MFA_FAILED", "USER", user.getId().toString(), ip, "Invalid TOTP code");
                throw new UnauthorizedException("INVALID_MFA_CODE", "Invalid authentication or MFA code.");
            }
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        issueSessionCookies(user, UUID.randomUUID(), httpResponse);

        auditService.logEvent(
            user.getId(),
            user.getRole(),
            user.getRole() == Role.ADMIN ? "ADMIN_LOGIN_SUCCESS" : "VOTER_LOGIN_SUCCESS",
            "USER",
            user.getId().toString(),
            ip,
            "Authenticated successfully"
        );

        return dtoMapper.toUserProfile(user);
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public UserProfileResponse refresh(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String ip = ClientIpUtil.resolveClientIp(httpRequest);
        String rawRefreshToken = cookieService.extractCookie(httpRequest, CookieService.REFRESH_TOKEN_COOKIE)
            .orElseThrow(() -> {
                cookieService.clearAuthCookies(httpResponse);
                return new UnauthorizedException("Refresh session is missing.");
            });

        String tokenHash = TokenHashUtil.sha256Hex(rawRefreshToken);
        RefreshTokenEntity existing = refreshTokenRepository.findByTokenHash(tokenHash)
            .orElseThrow(() -> {
                cookieService.clearAuthCookies(httpResponse);
                return new UnauthorizedException("Invalid refresh session.");
            });

        Instant now = Instant.now();
        UserEntity user = existing.getUser();

        // Reuse detection: if already revoked, revoke entire token family immediately!
        if (existing.getRevokedAt() != null) {
            refreshTokenRepository.revokeFamily(existing.getTokenFamilyId(), now);
            user.setTokenVersion(user.getTokenVersion() + 1);
            userRepository.save(user);
            cookieService.clearAuthCookies(httpResponse);
            auditService.logSecurityEventIndependent(
                user.getId(),
                user.getRole(),
                "REFRESH_TOKEN_REUSE_DETECTED",
                "REFRESH_FAMILY",
                existing.getTokenFamilyId().toString(),
                ip,
                "Revoked entire token family and invalidated active tokens due to reuse detection"
            );
            throw new UnauthorizedException("TOKEN_REUSE_DETECTED", "Session terminated due to suspicious token reuse.");
        }

        if (existing.getExpiresAt().isBefore(now) || !user.isActive()) {
            existing.setRevokedAt(now);
            refreshTokenRepository.save(existing);
            cookieService.clearAuthCookies(httpResponse);
            throw new UnauthorizedException("Refresh session expired or account inactive.");
        }

        // Rotate: revoke used token and issue fresh token in the same family
        existing.setRevokedAt(now);
        existing.setLastUsedAt(now);
        refreshTokenRepository.save(existing);

        issueSessionCookies(user, existing.getTokenFamilyId(), httpResponse);
        return dtoMapper.toUserProfile(user);
    }

    @Transactional
    public void logout(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String ip = ClientIpUtil.resolveClientIp(httpRequest);
        Optional<String> rawRefresh = cookieService.extractCookie(httpRequest, CookieService.REFRESH_TOKEN_COOKIE);
        if (rawRefresh.isPresent()) {
            String hash = TokenHashUtil.sha256Hex(rawRefresh.get());
            refreshTokenRepository.findByTokenHash(hash).ifPresent(rt ->
                refreshTokenRepository.revokeFamily(rt.getTokenFamilyId(), Instant.now())
            );
        }

        try {
            AuthenticatedUser current = SecurityContextHelper.requireCurrentUser();
            auditService.logEvent(current.userId(), current.role(), "USER_LOGOUT", "USER", current.userId().toString(), ip, "Logged out");
        } catch (UnauthorizedException ignored) {
            // Logout remains idempotent even if access cookie already expired
        }

        cookieService.clearAuthCookies(httpResponse);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentProfile() {
        AuthenticatedUser current = SecurityContextHelper.requireCurrentUser();
        UserEntity user = userRepository.findById(current.userId())
            .orElseThrow(() -> new UnauthorizedException("User account not found."));
        return dtoMapper.toUserProfile(user);
    }

    @Transactional
    public MessageResponse changePassword(
        ChangePasswordRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        AuthenticatedUser current = SecurityContextHelper.requireCurrentUser();
        UserEntity user = userRepository.findById(current.userId())
            .orElseThrow(() -> new UnauthorizedException("User account not found."));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("INVALID_CURRENT_PASSWORD", "Current password is incorrect.");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("SAME_PASSWORD", "New password must be different from your current password.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);
        refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
        cookieService.clearAuthCookies(httpResponse);

        auditService.logEvent(
            user.getId(),
            user.getRole(),
            "PASSWORD_CHANGED",
            "USER",
            user.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest),
            "Password changed and all active sessions revoked"
        );

        return new MessageResponse("Password updated successfully. Please sign in again.");
    }

    @Transactional
    public MessageResponse forgotPassword(ForgotPasswordRequest request, HttpServletRequest httpRequest) {
        String email = request.email().trim().toLowerCase();
        String ip = ClientIpUtil.resolveClientIp(httpRequest);

        userRepository.findByEmailIgnoreCase(email).ifPresent(user -> {
            if (user.isActive()) {
                String rawToken = TokenHashUtil.generateOpaqueToken();
                PasswordResetTokenEntity resetEntity = new PasswordResetTokenEntity();
                resetEntity.setUser(user);
                resetEntity.setTokenHash(TokenHashUtil.sha256Hex(rawToken));
                resetEntity.setExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));
                passwordResetTokenRepository.save(resetEntity);

                auditService.logEvent(
                    user.getId(),
                    user.getRole(),
                    "PASSWORD_RESET_REQUESTED",
                    "USER",
                    user.getId().toString(),
                    ip,
                    "Expiring single-use password reset token generated"
                );
                // Never log rawToken in production logs; integrate transactional email provider for delivery
                log.debug("Password reset token generated for userId={}", user.getId());
            }
        });

        // Always return uniform response to prevent account enumeration
        return new MessageResponse("If an account with that email exists, password reset instructions have been processed.");
    }

    @Transactional
    public MessageResponse resetPassword(ResetPasswordRequest request, HttpServletRequest httpRequest) {
        String tokenHash = TokenHashUtil.sha256Hex(request.token().trim());
        PasswordResetTokenEntity resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
            .orElseThrow(() -> new BadRequestException("INVALID_RESET_TOKEN", "Invalid or expired password reset token."));

        Instant now = Instant.now();
        if (resetToken.getUsedAt() != null || resetToken.getExpiresAt().isBefore(now)) {
            throw new BadRequestException("EXPIRED_RESET_TOKEN", "Invalid or expired password reset token.");
        }

        UserEntity user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        resetToken.setUsedAt(now);
        passwordResetTokenRepository.save(resetToken);
        refreshTokenRepository.revokeAllForUser(user.getId(), now);

        auditService.logEvent(
            user.getId(),
            user.getRole(),
            "PASSWORD_RESET_COMPLETED",
            "USER",
            user.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest),
            "Password reset completed and active sessions revoked"
        );

        return new MessageResponse("Password has been reset successfully. You may now log in.");
    }

    @Transactional
    public MfaSetupResponse setupAdminMfa() {
        AuthenticatedUser current = SecurityContextHelper.requireCurrentUser();
        UserEntity user = userRepository.findById(current.userId())
            .orElseThrow(() -> new UnauthorizedException("User not found."));
        if (user.getRole() != Role.ADMIN) {
            throw new ForbiddenException("MFA setup is reserved for administrator accounts.");
        }

        String secret = totpService.generateBase32Secret();
        user.setMfaSecretEncrypted(aesGcmCryptoUtil.encrypt(secret));
        user.setMfaEnabled(false);
        userRepository.save(user);

        String otpauthUri = totpService.buildOtpAuthUri(properties.getMfa().getIssuerName(), user.getEmail(), secret);
        return new MfaSetupResponse(secret, otpauthUri);
    }

    @Transactional
    public MessageResponse verifyAndEnableAdminMfa(MfaVerifyRequest request, HttpServletRequest httpRequest) {
        AuthenticatedUser current = SecurityContextHelper.requireCurrentUser();
        UserEntity user = userRepository.findById(current.userId())
            .orElseThrow(() -> new UnauthorizedException("User not found."));

        if (user.getMfaSecretEncrypted() == null) {
            throw new BadRequestException("MFA_NOT_INITIALIZED", "Please initialize MFA setup first.");
        }

        String secret = aesGcmCryptoUtil.decrypt(user.getMfaSecretEncrypted());
        if (!totpService.verifyCode(secret, request.totpCode())) {
            throw new BadRequestException("INVALID_TOTP", "Invalid verification code.");
        }

        user.setMfaEnabled(true);
        userRepository.save(user);

        auditService.logEvent(
            user.getId(),
            Role.ADMIN,
            "ADMIN_MFA_ENABLED",
            "USER",
            user.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest),
            "Admin enabled TOTP multi-factor authentication"
        );
        return new MessageResponse("Multi-factor authentication enabled.");
    }

    @Transactional
    public MessageResponse disableAdminMfa(MfaDisableRequest request, HttpServletRequest httpRequest) {
        AuthenticatedUser current = SecurityContextHelper.requireCurrentUser();
        UserEntity user = userRepository.findById(current.userId())
            .orElseThrow(() -> new UnauthorizedException("User not found."));

        if (!user.isMfaEnabled() || user.getMfaSecretEncrypted() == null) {
            throw new BadRequestException("MFA_NOT_ENABLED", "MFA is not currently enabled.");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid password.");
        }
        String secret = aesGcmCryptoUtil.decrypt(user.getMfaSecretEncrypted());
        if (!totpService.verifyCode(secret, request.totpCode())) {
            throw new BadRequestException("INVALID_TOTP", "Invalid TOTP code.");
        }

        user.setMfaEnabled(false);
        user.setMfaSecretEncrypted(null);
        userRepository.save(user);

        auditService.logEvent(
            user.getId(),
            Role.ADMIN,
            "ADMIN_MFA_DISABLED",
            "USER",
            user.getId().toString(),
            ClientIpUtil.resolveClientIp(httpRequest),
            "Admin disabled TOTP multi-factor authentication"
        );
        return new MessageResponse("Multi-factor authentication disabled.");
    }

    private void issueSessionCookies(UserEntity user, UUID familyId, HttpServletResponse response) {
        String accessToken = jwtTokenService.generateAccessToken(user);
        String rawRefreshToken = TokenHashUtil.generateOpaqueToken();

        RefreshTokenEntity refreshEntity = new RefreshTokenEntity();
        refreshEntity.setUser(user);
        refreshEntity.setTokenHash(TokenHashUtil.sha256Hex(rawRefreshToken));
        refreshEntity.setTokenFamilyId(familyId);
        refreshEntity.setExpiresAt(Instant.now().plusSeconds(properties.getJwt().getRefreshExpirationSeconds()));
        refreshTokenRepository.save(refreshEntity);

        cookieService.setAuthCookies(response, accessToken, rawRefreshToken);
    }
}
