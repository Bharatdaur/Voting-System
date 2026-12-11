package com.voting.system.controller;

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
import com.voting.system.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/csrf")
    public ResponseEntity<Map<String, String>> csrf(CsrfToken csrfToken) {
        return ResponseEntity.ok(Map.of("token", csrfToken.getToken()));
    }

    @PostMapping("/register")
    public ResponseEntity<UserProfileResponse> register(
        @Valid @RequestBody RegisterRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request, httpRequest));
    }

    @PostMapping("/login")
    public ResponseEntity<UserProfileResponse> login(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        return ResponseEntity.ok(authService.login(request, httpRequest, httpResponse));
    }

    @PostMapping("/refresh")
    public ResponseEntity<UserProfileResponse> refresh(
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        return ResponseEntity.ok(authService.refresh(httpRequest, httpResponse));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        authService.logout(httpRequest, httpResponse);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> me() {
        return ResponseEntity.ok(authService.getCurrentProfile());
    }

    @PostMapping("/change-password")
    public ResponseEntity<MessageResponse> changePassword(
        @Valid @RequestBody ChangePasswordRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        return ResponseEntity.ok(authService.changePassword(request, httpRequest, httpResponse));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<MessageResponse> forgotPassword(
        @Valid @RequestBody ForgotPasswordRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.forgotPassword(request, httpRequest));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<MessageResponse> resetPassword(
        @Valid @RequestBody ResetPasswordRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.resetPassword(request, httpRequest));
    }

    @PostMapping("/mfa/setup")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<MfaSetupResponse> setupMfa() {
        return ResponseEntity.ok(authService.setupAdminMfa());
    }

    @PostMapping("/mfa/verify-enable")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<MessageResponse> verifyEnableMfa(
        @Valid @RequestBody MfaVerifyRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.verifyAndEnableAdminMfa(request, httpRequest));
    }

    @PostMapping("/mfa/disable")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<MessageResponse> disableMfa(
        @Valid @RequestBody MfaDisableRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.disableAdminMfa(request, httpRequest));
    }
}
