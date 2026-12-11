package com.voting.system.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security")
public class SecurityProperties {

    private Jwt jwt = new Jwt();
    private Cookies cookies = new Cookies();
    private Cors cors = new Cors();
    private Mfa mfa = new Mfa();
    private RateLimit rateLimit = new RateLimit();

    public Jwt getJwt() {
        return jwt;
    }

    public void setJwt(Jwt jwt) {
        this.jwt = jwt;
    }

    public Cookies getCookies() {
        return cookies;
    }

    public void setCookies(Cookies cookies) {
        this.cookies = cookies;
    }

    public Cors getCors() {
        return cors;
    }

    public void setCors(Cors cors) {
        this.cors = cors;
    }

    public Mfa getMfa() {
        return mfa;
    }

    public void setMfa(Mfa mfa) {
        this.mfa = mfa;
    }

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public void setRateLimit(RateLimit rateLimit) {
        this.rateLimit = rateLimit;
    }

    public static class Jwt {
        private String issuer = "online-voting-system-api";
        private String audience = "online-voting-system-client";
        private long accessExpirationSeconds = 480;
        private long refreshExpirationSeconds = 604800;
        private String keyId = "ovs-key-2026-v1";
        private String privateKeyPem = "";
        private String publicKeyPem = "";

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public String getAudience() {
            return audience;
        }

        public void setAudience(String audience) {
            this.audience = audience;
        }

        public long getAccessExpirationSeconds() {
            return accessExpirationSeconds;
        }

        public void setAccessExpirationSeconds(long accessExpirationSeconds) {
            this.accessExpirationSeconds = accessExpirationSeconds;
        }

        public long getRefreshExpirationSeconds() {
            return refreshExpirationSeconds;
        }

        public void setRefreshExpirationSeconds(long refreshExpirationSeconds) {
            this.refreshExpirationSeconds = refreshExpirationSeconds;
        }

        public String getKeyId() {
            return keyId;
        }

        public void setKeyId(String keyId) {
            this.keyId = keyId;
        }

        public String getPrivateKeyPem() {
            return privateKeyPem;
        }

        public void setPrivateKeyPem(String privateKeyPem) {
            this.privateKeyPem = privateKeyPem;
        }

        public String getPublicKeyPem() {
            return publicKeyPem;
        }

        public void setPublicKeyPem(String publicKeyPem) {
            this.publicKeyPem = publicKeyPem;
        }
    }

    public static class Cookies {
        private boolean secure = true;
        private String sameSite = "Lax";

        public boolean isSecure() {
            return secure;
        }

        public void setSecure(boolean secure) {
            this.secure = secure;
        }

        public String getSameSite() {
            return sameSite;
        }

        public void setSameSite(String sameSite) {
            this.sameSite = sameSite;
        }
    }

    public static class Cors {
        private List<String> allowedOrigins = List.of("http://localhost:5173");

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }
    }

    public static class Mfa {
        private String issuerName = "Acropolis Online Voting";
        private String encryptionKeyBase64 = "";

        public String getIssuerName() {
            return issuerName;
        }

        public void setIssuerName(String issuerName) {
            this.issuerName = issuerName;
        }

        public String getEncryptionKeyBase64() {
            return encryptionKeyBase64;
        }

        public void setEncryptionKeyBase64(String encryptionKeyBase64) {
            this.encryptionKeyBase64 = encryptionKeyBase64;
        }
    }

    public static class RateLimit {
        private int loginMaxAttempts = 5;
        private int loginWindowSeconds = 300;
        private int lockoutMinutes = 15;
        private int apiRequestsPerMinute = 120;

        public int getLoginMaxAttempts() {
            return loginMaxAttempts;
        }

        public void setLoginMaxAttempts(int loginMaxAttempts) {
            this.loginMaxAttempts = loginMaxAttempts;
        }

        public int getLoginWindowSeconds() {
            return loginWindowSeconds;
        }

        public void setLoginWindowSeconds(int loginWindowSeconds) {
            this.loginWindowSeconds = loginWindowSeconds;
        }

        public int getLockoutMinutes() {
            return lockoutMinutes;
        }

        public void setLockoutMinutes(int lockoutMinutes) {
            this.lockoutMinutes = lockoutMinutes;
        }

        public int getApiRequestsPerMinute() {
            return apiRequestsPerMinute;
        }

        public void setApiRequestsPerMinute(int apiRequestsPerMinute) {
            this.apiRequestsPerMinute = apiRequestsPerMinute;
        }
    }
}
