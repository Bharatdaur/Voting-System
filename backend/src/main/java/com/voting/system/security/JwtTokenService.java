package com.voting.system.security;

import com.voting.system.config.SecurityProperties;
import com.voting.system.entity.Role;
import com.voting.system.entity.UserEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

/**
 * Issues and strictly validates RS256 short-lived JWT access tokens.
 */
@Service
public class JwtTokenService {

    private final SecurityProperties properties;
    private final JwtEncoder jwtEncoder;
    private final JwtDecoder jwtDecoder;

    public JwtTokenService(SecurityProperties properties, RsaKeyProvider keyProvider) {
        this.properties = properties;
        this.jwtEncoder = new NimbusJwtEncoder(keyProvider.jwkSource());

        NimbusJwtDecoder decoder = NimbusJwtDecoder
            .withPublicKey(keyProvider.getPublicKey())
            .signatureAlgorithm(SignatureAlgorithm.RS256)
            .build();
        decoder.setJwtValidator(buildValidator(properties));
        this.jwtDecoder = decoder;
    }

    public String generateAccessToken(UserEntity user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(properties.getJwt().getAccessExpirationSeconds());

        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer(properties.getJwt().getIssuer())
            .audience(List.of(properties.getJwt().getAudience()))
            .subject(user.getId().toString())
            .issuedAt(now)
            .notBefore(now)
            .expiresAt(expiresAt)
            .id(UUID.randomUUID().toString())
            .claim("role", user.getRole().name())
            .claim("token_version", user.getTokenVersion())
            .build();

        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
            .keyId(properties.getJwt().getKeyId())
            .build();

        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public Jwt decodeAndValidate(String token) {
        return jwtDecoder.decode(token);
    }

    private static OAuth2TokenValidator<Jwt> buildValidator(SecurityProperties properties) {
        OAuth2TokenValidator<Jwt> defaultWithIssuer = JwtValidators.createDefaultWithIssuer(properties.getJwt().getIssuer());

        OAuth2TokenValidator<Jwt> audienceValidator = jwt -> {
            List<String> aud = jwt.getAudience();
            if (aud != null && aud.contains(properties.getJwt().getAudience())) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", "Required audience missing", null)
            );
        };

        OAuth2TokenValidator<Jwt> requiredClaimsValidator = jwt -> {
            String jti = jwt.getId();
            String sub = jwt.getSubject();
            String role = jwt.getClaimAsString("role");
            Number tokenVersion = jwt.getClaim("token_version");

            if (jti == null || jti.isBlank() || sub == null || sub.isBlank() || tokenVersion == null) {
                return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "Missing required JWT security claims", null)
                );
            }
            try {
                UUID.fromString(sub);
                Role.valueOf(role);
            } catch (Exception ex) {
                return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "Invalid subject or role claim", null)
                );
            }
            return OAuth2TokenValidatorResult.success();
        };

        return new DelegatingOAuth2TokenValidator<>(defaultWithIssuer, audienceValidator, requiredClaimsValidator);
    }
}
