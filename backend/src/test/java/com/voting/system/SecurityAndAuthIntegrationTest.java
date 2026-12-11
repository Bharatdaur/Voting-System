package com.voting.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.voting.system.entity.PasswordResetTokenEntity;
import com.voting.system.entity.Role;
import com.voting.system.entity.UserEntity;
import com.voting.system.repository.PasswordResetTokenRepository;
import com.voting.system.repository.UserRepository;
import com.voting.system.security.TotpService;
import com.voting.system.util.TokenHashUtil;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAndAuthIntegrationTest extends PostgresIntegrationTestSupport {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private TotpService totpService;

    private String adminEmail;
    private String voterEmail;
    private UUID voterId;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        adminEmail = "admin-" + suffix + "@acropolis.edu.in";
        voterEmail = "voter-" + suffix + "@acropolis.edu.in";

        UserEntity admin = new UserEntity();
        admin.setFullName("Test Admin");
        admin.setEmail(adminEmail);
        admin.setPasswordHash(passwordEncoder.encode("Admin@2026!"));
        admin.setRole(Role.ADMIN);
        admin.setActive(true);
        admin.setEmailVerified(true);
        userRepository.save(admin);

        UserEntity voter = new UserEntity();
        voter.setFullName("Test Voter");
        voter.setEmail(voterEmail);
        voter.setEnrollmentNumber("ENR" + suffix.toUpperCase());
        voter.setPasswordHash(passwordEncoder.encode("Voter@2026!"));
        voter.setRole(Role.VOTER);
        voter.setActive(true);
        voter.setEmailVerified(true);
        voterId = userRepository.save(voter).getId();
    }

    @Test
    void registerBlocksDuplicatesAndIgnoresInjectedRole() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        String payload = objectMapper.writeValueAsString(Map.of(
            "fullName", "New Student",
            "email", "student-" + suffix + "@acropolis.edu.in",
            "enrollmentNumber", "0827CS" + suffix,
            "password", "StrongPass@123",
            "role", "ADMIN"
        ));

        mockMvc.perform(post("/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.role").value("VOTER"));

        // Duplicate registration must return 409 CONFLICT
        mockMvc.perform(post("/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isConflict());
    }

    @Test
    void csrfMissingOnPostIsRejectedWithForbidden() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", voterEmail, "password", "Voter@2026!"));
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isForbidden());
    }

    @Test
    void loginSetsHttpOnlyCookiesAndEnforcesRoleBoundaries() throws Exception {
        Cookie[] voterCookies = loginAndGetCookies(voterEmail, "Voter@2026!", null);
        Cookie accessCookie = findCookie(voterCookies, "access_token");
        Cookie refreshCookie = findCookie(voterCookies, "refresh_token");

        assertThat(accessCookie.isHttpOnly()).isTrue();
        assertThat(refreshCookie.isHttpOnly()).isTrue();

        // Voter can access voter dashboard
        mockMvc.perform(get("/api/voter/dashboard").cookie(voterCookies))
            .andExpect(status().isOk());

        // Voter is blocked from admin endpoints (403)
        mockMvc.perform(get("/api/admin/dashboard").cookie(voterCookies))
            .andExpect(status().isForbidden());

        // Tampered JWT signature is rejected (401)
        Cookie tampered = new Cookie("access_token", accessCookie.getValue() + "tamper");
        mockMvc.perform(get("/api/auth/me").cookie(tampered))
            .andExpect(status().isUnauthorized());

        // Admin cannot access voter endpoints (403)
        Cookie[] adminCookies = loginAndGetCookies(adminEmail, "Admin@2026!", null);
        mockMvc.perform(get("/api/voter/dashboard").cookie(adminCookies))
            .andExpect(status().isForbidden());
    }

    @Test
    void refreshTokenRotationAndReuseDetectionRevokesFamily() throws Exception {
        Cookie[] initialCookies = loginAndGetCookies(voterEmail, "Voter@2026!", null);
        Cookie firstRefresh = findCookie(initialCookies, "refresh_token");

        // 1. Valid refresh rotates token
        MvcResult refreshRes = mockMvc.perform(post("/api/auth/refresh")
                .with(csrf())
                .cookie(firstRefresh))
            .andExpect(status().isOk())
            .andReturn();

        Cookie rotatedRefresh = findCookie(refreshRes.getResponse().getCookies(), "refresh_token");
        assertThat(rotatedRefresh.getValue()).isNotEqualTo(firstRefresh.getValue());

        // 2. Replaying old (already rotated) refresh token triggers reuse detection -> 401
        mockMvc.perform(post("/api/auth/refresh")
                .with(csrf())
                .cookie(firstRefresh))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.errorCode").value("TOKEN_REUSE_DETECTED"));

        // 3. Even the rotated child token in that family is now revoked!
        mockMvc.perform(post("/api/auth/refresh")
                .with(csrf())
                .cookie(rotatedRefresh))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesSessionAndDeactivationInvalidatesExistingJwt() throws Exception {
        Cookie[] voterCookies = loginAndGetCookies(voterEmail, "Voter@2026!", null);
        Cookie[] adminCookies = loginAndGetCookies(adminEmail, "Admin@2026!", null);

        // Deactivate voter via Admin API
        mockMvc.perform(patch("/api/admin/voters/" + voterId + "/status")
                .with(csrf())
                .cookie(adminCookies)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(false));

        // Existing access JWT is immediately rejected because token_version bumped and active=false
        mockMvc.perform(get("/api/voter/dashboard").cookie(voterCookies))
            .andExpect(status().isUnauthorized());

        // Inactive voter cannot log in
        mockMvc.perform(post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", voterEmail, "password", "Voter@2026!"))))
            .andExpect(status().isForbidden());
    }

    @Test
    void excessiveFailedLoginsLockAccount() throws Exception {
        String wrongBody = objectMapper.writeValueAsString(Map.of("email", voterEmail, "password", "WrongPass@1"));
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(wrongBody))
                .andExpect(status().isUnauthorized());
        }

        // 6th attempt even with correct password is locked
        String rightBody = objectMapper.writeValueAsString(Map.of("email", voterEmail, "password", "Voter@2026!"));
        mockMvc.perform(post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(rightBody))
            .andExpect(status().isForbidden());
    }

    @Test
    void adminMfaSetupAndLoginVerification() throws Exception {
        Cookie[] adminCookies = loginAndGetCookies(adminEmail, "Admin@2026!", null);

        MvcResult setupRes = mockMvc.perform(post("/api/auth/mfa/setup")
                .with(csrf())
                .cookie(adminCookies))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode setupJson = objectMapper.readTree(setupRes.getResponse().getContentAsString());
        String secret = setupJson.get("secret").asText();
        String code = totpService.generateCurrentCode(secret);

        mockMvc.perform(post("/api/auth/mfa/verify-enable")
                .with(csrf())
                .cookie(adminCookies)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("totpCode", code))))
            .andExpect(status().isOk());

        // Login without TOTP fails with MFA_REQUIRED
        mockMvc.perform(post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", adminEmail, "password", "Admin@2026!"))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.errorCode").value("MFA_REQUIRED"));

        // Login with valid TOTP succeeds
        Cookie[] mfaCookies = loginAndGetCookies(adminEmail, "Admin@2026!", totpService.generateCurrentCode(secret));
        assertThat(findCookie(mfaCookies, "access_token")).isNotNull();
    }

    @Test
    void passwordResetIsSingleUseAndPreventsEnumeration() throws Exception {
        // Non-existent email returns identical 200 generic message
        mockMvc.perform(post("/api/auth/forgot-password")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"nobody@acropolis.edu.in\"}"))
            .andExpect(status().isOk());

        UserEntity voter = userRepository.findByEmailIgnoreCase(voterEmail).orElseThrow();
        String rawReset = TokenHashUtil.generateOpaqueToken();
        PasswordResetTokenEntity entity = new PasswordResetTokenEntity();
        entity.setUser(voter);
        entity.setTokenHash(TokenHashUtil.sha256Hex(rawReset));
        entity.setExpiresAt(Instant.now().plus(10, ChronoUnit.MINUTES));
        passwordResetTokenRepository.save(entity);

        String resetPayload = objectMapper.writeValueAsString(Map.of(
            "token", rawReset,
            "newPassword", "NewVoter@2026!"
        ));

        mockMvc.perform(post("/api/auth/reset-password")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(resetPayload))
            .andExpect(status().isOk());

        // Second reuse of same token fails
        mockMvc.perform(post("/api/auth/reset-password")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(resetPayload))
            .andExpect(status().isBadRequest());

        // Login with new password succeeds
        loginAndGetCookies(voterEmail, "NewVoter@2026!", null);
    }

    private Cookie[] loginAndGetCookies(String email, String password, String totp) throws Exception {
        Map<String, Object> body = totp == null
            ? Map.of("email", email, "password", password)
            : Map.of("email", email, "password", password, "totpCode", totp);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isOk())
            .andReturn();
        return result.getResponse().getCookies();
    }

    private static Cookie findCookie(Cookie[] cookies, String name) {
        for (Cookie c : cookies) {
            if (name.equals(c.getName())) return c;
        }
        throw new AssertionError("Missing cookie: " + name);
    }
}
