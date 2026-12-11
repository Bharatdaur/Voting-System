package com.voting.system.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import com.voting.system.config.SecurityProperties;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Manages the backend-only RSA private signing key and public verification key.
 * Supports key rotation via keyId (kid) and PEM environment injection.
 */
@Component
public class RsaKeyProvider {

    private static final Logger log = LoggerFactory.getLogger(RsaKeyProvider.class);

    private final RSAPublicKey publicKey;
    private final RSAPrivateKey privateKey;
    private final String keyId;

    public RsaKeyProvider(SecurityProperties properties, Environment env) {
        String privPem = properties.getJwt().getPrivateKeyPem();
        String pubPem = properties.getJwt().getPublicKeyPem();
        this.keyId = properties.getJwt().getKeyId();

        if (privPem != null && !privPem.isBlank() && pubPem != null && !pubPem.isBlank()) {
            this.privateKey = parsePrivateKey(privPem);
            this.publicKey = parsePublicKey(pubPem);
            log.info("Loaded configured RSA keypair for JWT signing (kid={}).", keyId);
        } else {
            if (Arrays.asList(env.getActiveProfiles()).contains("prod")) {
                throw new IllegalStateException("JWT_PRIVATE_KEY_PEM and JWT_PUBLIC_KEY_PEM must be set in prod profile.");
            }
            try {
                KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
                gen.initialize(2048);
                KeyPair pair = gen.generateKeyPair();
                this.publicKey = (RSAPublicKey) pair.getPublic();
                this.privateKey = (RSAPrivateKey) pair.getPrivate();
                log.warn("Generated ephemeral RSA-2048 keypair for non-prod JWT signing (kid={}).", keyId);
            } catch (Exception ex) {
                throw new IllegalStateException("Failed to generate RSA keypair", ex);
            }
        }
    }

    public RSAPublicKey getPublicKey() {
        return publicKey;
    }

    public RSAPrivateKey getPrivateKey() {
        return privateKey;
    }

    public String getKeyId() {
        return keyId;
    }

    public JWKSource<SecurityContext> jwkSource() {
        RSAKey rsaKey = new RSAKey.Builder(publicKey)
            .privateKey(privateKey)
            .keyID(keyId)
            .build();
        return new ImmutableJWKSet<>(new JWKSet(rsaKey));
    }

    private static RSAPrivateKey parsePrivateKey(String pem) {
        try {
            String normalized = pem.replace("\\n", "\n")
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");
            byte[] decoded = Base64.getDecoder().decode(normalized);
            return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(decoded));
        } catch (Exception ex) {
            throw new IllegalStateException("Invalid RSA private key PEM", ex);
        }
    }

    private static RSAPublicKey parsePublicKey(String pem) {
        try {
            String normalized = pem.replace("\\n", "\n")
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s+", "");
            byte[] decoded = Base64.getDecoder().decode(normalized);
            return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(decoded));
        } catch (Exception ex) {
            throw new IllegalStateException("Invalid RSA public key PEM", ex);
        }
    }
}
