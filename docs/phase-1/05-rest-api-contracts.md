# Phase 1: REST API Contracts

**Base Path:** `/api`  
**Content-Type:** `application/json` (except CSV/PDF report downloads)  
**Authentication:** `HttpOnly` `access_token` cookie (RS256 JWT)  
**CSRF:** Required (`X-XSRF-TOKEN` header matching `XSRF-TOKEN` cookie) on all state-changing requests (`POST`, `PUT`, `PATCH`, `DELETE`), including login/refresh/logout/register.

---

## 1. Authentication Endpoints (`/api/auth`)

| Method | URL | Auth / Role | Request Body | Response Body (`2xx`) | Validation & Error Codes |
|---|---|---|---|---|---|
| `GET` | `/api/auth/csrf` | Public | — | `200 OK` `{ "token": "..." }` (sets `XSRF-TOKEN` cookie) | Initializes CSRF cookie for SPA |
| `POST` | `/api/auth/register` | Public | `{ fullName, email, enrollmentNumber, password }` | `201 Created` `{ id, fullName, email, role: "VOTER", isActive }` | Password ≥ 8 chars (upper, lower, digit, special); unique email & enrollment; `400` validation, `409` duplicate email/enrollment |
| `POST` | `/api/auth/login` | Public | `{ email, password, totpCode? }` | `200 OK` `{ id, fullName, email, role, mfaEnabled }` + sets `access_token` & `refresh_token` cookies | Rate-limited; `401` invalid credentials (generic message), `403` inactive/locked account, `428`/`401` MFA required (`MFA_REQUIRED`) |
| `POST` | `/api/auth/refresh` | Cookie `refresh_token` | — | `200 OK` `{ authenticated: true }` + rotated cookies | `401` missing/expired/revoked; on reuse revokes token family |
| `POST` | `/api/auth/logout` | Authenticated | — | `204 No Content` + clears auth cookies | Revokes current refresh token family |
| `GET` | `/api/auth/me` | `ADMIN` or `VOTER` | — | `200 OK` `{ id, fullName, email, enrollmentNumber, role, isActive, mfaEnabled, createdAt }` | `401` unauthenticated |
| `POST` | `/api/auth/change-password` | `ADMIN` or `VOTER` | `{ currentPassword, newPassword }` | `200 OK` `{ message }` | Increments `token_version`, revokes all refresh tokens; `400` weak/wrong password |
| `POST` | `/api/auth/forgot-password` | Public | `{ email }` | `200 OK` `{ message: "If the email exists, reset instructions were processed." }` | Generic response (no enumeration); stores SHA-256 hashed 15-min token |
| `POST` | `/api/auth/reset-password` | Public | `{ token, newPassword }` | `200 OK` `{ message }` | Single-use hashed token validation; `400` expired/invalid |
| `POST` | `/api/auth/mfa/setup` | `ADMIN` | — | `200 OK` `{ secret, otpauthUri }` | Generates TOTP secret for Admin |
| `POST` | `/api/auth/mfa/verify-enable` | `ADMIN` | `{ totpCode }` | `200 OK` `{ mfaEnabled: true }` | Verifies code before enabling MFA; `400` invalid code |
| `POST` | `/api/auth/mfa/disable` | `ADMIN` | `{ password, totpCode }` | `200 OK` `{ mfaEnabled: false }` | Requires password + valid TOTP |

---

## 2. Admin Endpoints (`/api/admin`) — Requires `ROLE_ADMIN`

| Method | URL | Request Body / Params | Response Body (`2xx`) | Validation & Error Codes |
|---|---|---|---|---|
| `GET` | `/api/admin/dashboard` | — | `200 OK` `{ totalPolls, openPolls, totalContestants, totalVoters, activeVoters, totalBallotsCast, recentPolls[] }` | `401`, `403` |
| `GET` | `/api/admin/voters` | `?search=&active=` | `200 OK` `[{ id, fullName, email, enrollmentNumber, isActive, pollsParticipatedCount, createdAt }]` | Never exposes password hashes or ballot choices |
| `PATCH` | `/api/admin/voters/{id}/status` | `{ isActive: boolean }` | `200 OK` `{ id, isActive }` | Cannot deactivate self/admin via voter endpoint; increments `token_version` & revokes tokens when deactivated; `404` |
| `POST` | `/api/admin/polls` | `{ title, description, category, startTime, endTime }` | `201 Created` `PollResponseDto` (`status: "DRAFT"`) | `endTime > startTime`; `400` invalid dates |
| `GET` | `/api/admin/polls` | `?status=` | `200 OK` `[PollResponseDto]` | `401`, `403` |
| `GET` | `/api/admin/polls/{id}` | — | `200 OK` `PollDetailResponseDto` (with assigned contestants) | `404` if missing |
| `PUT` | `/api/admin/polls/{id}` | `{ title, description, category, startTime, endTime }` | `200 OK` `PollResponseDto` | Allowed in `DRAFT`/`SCHEDULED` (time extension rules enforced); `409` if `CLOSED`/`ARCHIVED` |
| `PATCH` | `/api/admin/polls/{id}/schedule` | — | `200 OK` `PollResponseDto` (`SCHEDULED`) | Valid transition from `DRAFT` when ≥ 2 contestants assigned |
| `PATCH` | `/api/admin/polls/{id}/open` | — | `200 OK` `PollResponseDto` (`OPEN`) | Allowed from `DRAFT`/`SCHEDULED` with ≥ 2 contestants; `409` invalid transition |
| `PATCH` | `/api/admin/polls/{id}/close` | — | `200 OK` `PollResponseDto` (`CLOSED`) | Allowed from `OPEN`; `409` invalid transition |
| `PATCH` | `/api/admin/polls/{id}/archive` | — | `200 OK` `PollResponseDto` (`ARCHIVED`) | Allowed from `CLOSED`; `409` invalid transition |
| `POST` | `/api/admin/contestants` | `{ fullName, department, studyYear, description, photoUrl }` | `201 Created` `ContestantResponseDto` | `studyYear` 1..6; `photoUrl` optional http/https URL |
| `GET` | `/api/admin/contestants` | `?search=` | `200 OK` `[ContestantResponseDto]` | — |
| `PUT` | `/api/admin/contestants/{id}` | `{ fullName, department, studyYear, description, photoUrl }` | `200 OK` `ContestantResponseDto` | `404` if missing |
| `DELETE` | `/api/admin/contestants/{id}` | — | `204 No Content` | `409` if contestant has ballots or is in an `OPEN`/`CLOSED`/`ARCHIVED` poll |
| `POST` | `/api/admin/polls/{id}/contestants` | `{ contestantIds: [uuid] }` | `200 OK` `[ContestantResponseDto]` | Rejects duplicates cleanly; `409` if poll `CLOSED`/`ARCHIVED` |
| `DELETE` | `/api/admin/polls/{id}/contestants/{contestantId}` | — | `204 No Content` | `409` if poll is `OPEN`/`CLOSED`/`ARCHIVED` or ballots exist |
| `GET` | `/api/admin/polls/{id}/results` | — | `200 OK` `{ pollId, title, status, totalEligibleVoters, totalTurnout, turnoutPercentage, totalVotesCounted, hasTie, winners[], rankings[{ contestantId, fullName, department, studyYear, voteCount, votePercentage, rank, isTie }] }` | Derived strictly from `BALLOTS` + `COUNT`/`GROUP BY`; zero voter identities |
| `GET` | `/api/admin/polls/{id}/results/export` | `?format=csv\|pdf` | `200 OK` (`text/csv` or `application/pdf`) | Logged in `AUDIT_LOGS`; zero voter-ballot links or ballot timestamps |
| `GET` | `/api/admin/polls/{id}/participation` | — | `200 OK` `{ pollId, totalParticipated, participants[{ voterId, fullName, enrollmentNumber, participationStatus, submittedAt }] }` | Shows *who participated*, **never** *who they voted for* |
| `GET` | `/api/admin/audit-logs` | `?action=&page=&size=` | `200 OK` `Page<AuditLogResponseDto>` | Never exposes passwords, JWTs, refresh tokens, or selections |

---

## 3. Voter Endpoints (`/api/voter`) — Requires `ROLE_VOTER`

| Method | URL | Request Body / Params | Response Body (`2xx`) | Validation & Error Codes |
|---|---|---|---|---|
| `GET` | `/api/voter/dashboard` | — | `200 OK` `{ voterName, enrollmentNumber, openPollsCount, upcomingPollsCount, votesCastCount, activePolls[] }` | Derived from authenticated `sub` |
| `PATCH` | `/api/voter/profile` | `{ fullName }` | `200 OK` `UserProfileDto` | Only permitted fields (cannot change role, `isActive`, or `enrollmentNumber` via mass assignment) |
| `GET` | `/api/voter/polls` | `?status=OPEN\|SCHEDULED` | `200 OK` `[VoterPollSummaryDto]` (includes `hasVoted` boolean for current voter) | Only `OPEN`, `SCHEDULED`, and `CLOSED` (read-only summary) — never `DRAFT` |
| `GET` | `/api/voter/polls/{id}` | — | `200 OK` `VoterPollDetailDto` (includes `hasVoted`, poll window, contestant count) | `404` if missing or `DRAFT` |
| `GET` | `/api/voter/polls/{id}/contestants` | — | `200 OK` `[ContestantPublicDto]` | `404` if poll `DRAFT` |
| `POST` | `/api/voter/polls/{id}/vote` | `{ contestantId }` | `201 Created` `{ pollId, pollTitle, status: "SUBMITTED", confirmationMessage, submittedAt }` | Enforces `OPEN`, valid time window, active voter, contestant membership, `UNIQUE(poll_id, voter_id)` → `409 CONFLICT` if already voted |
| `GET` | `/api/voter/voting-history` | — | `200 OK` `[{ pollId, pollTitle, category, pollStatus, participationStatus, submittedAt }]` | Shows polls the voter participated in (never exposes or returns the contestant choice after submission, preserving receipt-freeness) |
| `GET` | `/api/voter/polls/{id}/results` | — | `200 OK` `PollResultsDto` (only when poll `status == CLOSED` or `ARCHIVED`) | `403`/`409` while poll is `OPEN`/`SCHEDULED`/`DRAFT` to prevent bandwagon bias |
