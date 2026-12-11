# Phase 9 & 10: Verified Testing Report

## 1. Backend Integration & Security Test Execution
- **Command:** `mvn -f "d:\DBMS project\Project\backend\pom.xml" test`
- **Database Engine:** Real PostgreSQL (`io.zonky.test:embedded-postgres:2.1.0`, Windows x86_64 binaries) with Flyway `V1__init_schema.sql` and `V2__immutability_and_privacy_guards.sql` executed and validated by Hibernate (`ddl-auto: validate`).
- **Observed Result:** `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`).

### Verified Test Cases

#### `SecurityAndAuthIntegrationTest` (8/8 passed)
1. `registerBlocksDuplicatesAndIgnoresInjectedRole`: Confirms voter registration returns `201 Created`, ignores injected `"role": "ADMIN"` (creates `VOTER`), and blocks duplicate registration with `409 Conflict`.
2. `csrfMissingOnPostIsRejectedWithForbidden`: Confirms state-changing `POST /api/auth/login` without a valid CSRF token returns `403 Forbidden`.
3. `loginSetsHttpOnlyCookiesAndEnforcesRoleBoundaries`: Confirms `access_token` and `refresh_token` cookies are `HttpOnly`, voters can access `/api/voter/dashboard` (`200`), voters are denied `/api/admin/dashboard` (`403`), tampered JWT signatures are rejected (`401`), and admins are denied `/api/voter/dashboard` (`403`).
4. `refreshTokenRotationAndReuseDetectionRevokesFamily`: Confirms `/api/auth/refresh` rotates the refresh token, and replaying the previously rotated refresh token triggers `401 TOKEN_REUSE_DETECTED`, revoking the entire `token_family_id` (invalidating even the rotated child token).
5. `logoutRevokesSessionAndDeactivationInvalidatesExistingJwt`: Confirms Admin deactivation of a voter bumps `token_version`, immediately invalidates the voter's existing `access_token` (`401`), and blocks subsequent logins (`403`).
6. `excessiveFailedLoginsLockAccount`: Confirms 5 failed login attempts lock the account and reject the 6th attempt even with the correct password (`403`).
7. `adminMfaSetupAndLoginVerification`: Confirms Admin TOTP MFA setup, verification/enablement, `401 MFA_REQUIRED` when code is omitted, and `200 OK` when a valid RFC 6238 TOTP code is supplied.
8. `passwordResetIsSingleUseAndPreventsEnumeration`: Confirms `forgot-password` returns a uniform `200 OK` for unknown emails, hashed reset tokens work once and fail on replay (`400`), and the new password succeeds on login.

#### `VotingIntegrityAndPrivacyIntegrationTest` (2/2 passed)
1. `concurrentVotingAllowsExactlyOneVoteAndPreservesBallotAnonymity`:
   - Rejects a contestant not assigned to the poll (`400 INVALID_CONTESTANT`).
   - Fires **5 concurrent threads** via `ExecutorService` + `CountDownLatch` for the same voter and poll: **exactly 1 returns `201 Created`** and **4 return `409 Conflict`** via PostgreSQL `uq_voter_poll_participation`; 1 participation row and 1 ballot row exist.
   - Verifies closed polls reject new votes (`409`), tie detection (`hasTieForFirst = true`, 2 winners), CSV/PDF export generation without voter PII, absence of `voter_id` on `ballots`, and PostgreSQL trigger rejection of `UPDATE ballots`.
2. `voterCanVoteInMultipleIndependentPollsButNotOutsideWindow`:
   - Confirms a voter can vote across multiple independent polls, while an expired voting window returns `409 OUTSIDE_VOTING_WINDOW`.

## 2. Frontend Production Build Verification
- **Command:** `npm --prefix "d:\DBMS project\Project\frontend" run build`
- **Observed Result:** `vite v6.4.6` transformed 2091 modules and built `dist/index.html`, `dist/assets/index-BPmBPhoH.css`, and `dist/assets/index-jgKDxS7h.js` cleanly with exit code `0`.

## 3. Manual / Live Deployment Checks Still Pending User Credentials
- Live **Supabase PostgreSQL** connection, `01_roles_and_privileges.sql`, and `02_rls_policies.sql` execution await your Supabase project URL and credentials in `.env`.
- Live browser end-to-end walkthrough and Render/Vercel deployment are documented in [DEPLOYMENT_GUIDE.md](file:///d:/DBMS%20project/Project/docs/phase-10/DEPLOYMENT_GUIDE.md) and [POSTMAN_TESTING_GUIDE.md](file:///d:/DBMS%20project/Project/docs/phase-10/POSTMAN_TESTING_GUIDE.md).
