package com.voting.system.security;

import com.voting.system.entity.Role;
import com.voting.system.entity.UserEntity;
import com.voting.system.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates requests using the HttpOnly access_token cookie,
 * verifying RS256 signature, claims, active account status, and live token_version.
 */
@Component
public class JwtCookieAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtCookieAuthenticationFilter.class);

    private final CookieService cookieService;
    private final JwtTokenService jwtTokenService;
    private final UserRepository userRepository;

    public JwtCookieAuthenticationFilter(
        CookieService cookieService,
        JwtTokenService jwtTokenService,
        UserRepository userRepository
    ) {
        this.cookieService = cookieService;
        this.jwtTokenService = jwtTokenService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        Optional<String> tokenOpt = cookieService.extractCookie(request, CookieService.ACCESS_TOKEN_COOKIE);
        if (tokenOpt.isPresent() && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                Jwt jwt = jwtTokenService.decodeAndValidate(tokenOpt.get());
                UUID userId = UUID.fromString(jwt.getSubject());
                Role jwtRole = Role.valueOf(jwt.getClaimAsString("role"));
                int jwtTokenVersion = ((Number) jwt.getClaim("token_version")).intValue();

                Optional<UserEntity> userOpt = userRepository.findById(userId);
                if (userOpt.isPresent()) {
                    UserEntity user = userOpt.get();
                    if (user.isActive()
                        && user.getRole() == jwtRole
                        && user.getTokenVersion() == jwtTokenVersion) {

                        AuthenticatedUser principal = new AuthenticatedUser(
                            user.getId(),
                            user.getEmail(),
                            user.getRole(),
                            user.getTokenVersion()
                        );
                        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            principal,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
                        );
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                }
            } catch (JwtException | IllegalArgumentException ex) {
                log.debug("Rejected invalid/expired JWT cookie on {}: {}", request.getRequestURI(), ex.getMessage());
                SecurityContextHolder.clearContext();
            }
        }

        filterChain.doFilter(request, response);
    }
}
