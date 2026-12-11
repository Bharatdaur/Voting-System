# Phase 1: Defense-in-Depth Security Architecture

## 1. Security Threat Model & Layer Controls

| Threat / Attack Vector | Security Layer | Implemented Control |
|---|---|---|
| **Credential Theft / Brute Force** | Password & Login Protection | BCrypt (strength 12) password hashing; password policy enforcement; per-IP + per-account rate limiting and progressive lockout (`failed_login_attempts`, `locked_until`); constant/uniform messages on login and forgot-password to prevent account enumeration. |
| **Token Theft via XSS** | Token Transport & Storage | Zero tokens in `localStorage` or `sessionStorage`. Both `access_token` (5–10 min) and `refresh_token` (7 days) are stored in `HttpOnly`, `Secure` (prod), `SameSite` cookies. |
| **JWT Forgery / Algorithm Confusion** | JWT Validation | Asymmetric **RS256** signing (private key backend-only, key ID `kid` support for key rotation). Explicit algorithm enforcement rejecting `none` / `HS256`. Validates `iss`, `aud`, `exp`, `nbf`, `jti`, `sub`, `role`, and live `token_version` + `is_active` check. |
| **Refresh Token Theft & Replay** | Session Integrity | Cryptographically random 256-bit refresh tokens; only SHA-256 hash stored in `REFRESH_TOKENS`. Strict **single-use rotation**: reusing any already-revoked token revokes the entire `token_family_id` and records a high-severity `AUDIT_LOGS` event. |
| **Cross-Site Request Forgery (CSRF)** | Cookie-Auth Protection | Spring Security `CookieCsrfTokenRepository` (non-HttpOnly `XSRF-TOKEN` cookie paired with `X-XSRF-TOKEN` request header on state-changing requests) + `SameSite` cookie attributes + strict CORS origin allowlist (`allowCredentials = true` only for explicit trusted origins). |
| **Privilege Escalation / IDOR** | Authorization | Stateless `SecurityFilterChain` + `@EnableMethodSecurity` (`@PreAuthorize("hasRole('ADMIN')")` / `hasRole('VOTER')`). Server derives `userId` exclusively from verified JWT `sub`, never from request body/query parameters. UUIDs prevent sequential ID guessing. |
| **Concurrent Duplicate Voting** | Business + DB Integrity | `@Transactional` + PostgreSQL `UNIQUE(poll_id, voter_id)` on `VOTER_POLL_PARTICIPATION`. Race conditions result in atomic rollback and `HTTP 409 CONFLICT`. |
| **Vote-to-Voter Correlation (Ballot Secrecy)** | Data Privacy | `BALLOTS` has no `voter_id` column. Logs and audit events never print `(voter_id, contestant_id)` together. Admin APIs expose participation list *separately* from aggregate `BALLOTS` counts without exposing exact ballot timestamps. |
| **Admin Account Compromise** | Privileged Access Control | Optional/configurable **TOTP Multi-Factor Authentication (MFA)** for `ADMIN` accounts (RFC 6238 6-digit codes, encrypted secret stored in `USERS`), without adding a third role. |
| **SQL Injection & Mass Assignment** | Input & Persistence Layer | Parameterized JPA/JPQL and native queries only; Bean Validation (`@Valid`) on dedicated request DTOs (never binding JPA entities directly to controllers). |
| **Clickjacking / MIME Sniffing / XSS** | HTTP Security Headers | `Content-Security-Policy`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY` (`frame-ancestors 'none'`), `Strict-Transport-Security` (HSTS), `Referrer-Policy: strict-origin-when-cross-origin`. |
| **Direct Database / Supabase Key Leak** | Database Security | Single authority is Spring Boot; React never touches Supabase client/keys (`service_role` never used in frontend). Separate `flyway_migrator` (DDL) and `voting_app_user` (DML-only least-privilege) PostgreSQL roles over SSL/TLS (`sslmode=require`), plus restrictive Supabase RLS policies blocking PostgREST `anon`/`authenticated` Data API access. |

---

## 2. JWT Claim Specification

### 2.1 Access Token (RS256, TTL: 5–10 minutes)
```json
{
  "sub": "550e8400-e29b-41d4-a716-446655440000",
  "iss": "online-voting-system-api",
  "aud": "online-voting-system-client",
  "iat": 1765296000,
  "nbf": 1765296000,
  "exp": 1765296480,
  "jti": "c9bf9e57-1685-4c89-bafb-ff5af830be8a",
  "role": "VOTER",
  "token_version": 1
}
```
*Forbidden claims:* password, password hash, enrollment number, email, personal profile fields, contestant selections, DB credentials.

### 2.2 Cookie Configuration Strategy
| Cookie | Path | HttpOnly | SameSite | Secure | Purpose |
|---|---|---|---|---|---|
| `access_token` | `/api` | `true` | `Lax` (same-site) / `None` (cross-site prod HTTPS) | `true` in prod (`false` only on `localhost` dev HTTP) | Short-lived RS256 access JWT |
| `refresh_token` | `/api/auth` | `true` | `Lax` / `None` (HTTPS) | `true` in prod | Opaque 256-bit refresh token (narrow path limits exposure) |
| `XSRF-TOKEN` | `/` | `false` (must be read by Axios/Fetch) | `Lax` / `None` (HTTPS) | `true` in prod | Synchronizer CSRF token sent back as `X-XSRF-TOKEN` |

---

## 3. Documented Security Scope & Honest Residual Limitations

No software system is 100% immune to all attacks. The following residual risks and operational boundaries are documented for transparency:
1. **Self-Registration Identity Binding:** Unless pre-approved enrollment whitelists or institutional SSO/college email verification is enabled, a voter self-registering with an unclaimed enrollment number is only checked for uniqueness and email verification, not physical ID cards. (Mitigated by Admin voter review & activation/deactivation controls.)
2. **Coercion / Receipt-Freeness:** While the application prevents Admins from mapping a voter to a ballot via normal APIs, a determined database superuser inspecting live WAL logs at the exact instant of transaction commit could attempt timing correlation. (Mitigated by restricting DB superuser access, omitting exact ballot timestamps from reports, and never logging voter + contestant together.)
3. **In-Memory Rate Limiting (Single Instance):** Bucket4j / Caffeine in-memory rate limiting protects single-instance deployments; horizontally scaled multi-instance deployments would require Redis-backed distributed rate limiting.
4. **Academic Scope:** Designed for campus selection competitions; not certified for legally binding governmental elections (which require cryptographic zero-knowledge proofs / mixnets / hardware HSMs).
