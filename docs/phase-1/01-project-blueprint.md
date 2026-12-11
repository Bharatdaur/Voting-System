# Phase 1: Project Blueprint & Reference Analysis

## 1. Reference Document Analysis (Presentation & Synopsis)

This project upgrades the B.Tech. CSE DBMS Minor Project **"Online Voting System for a Selection Competition"** (Acropolis Institute of Technology & Research, Indore — Team: Ayush Gour `0827CS241051`, Bharat Daur `0827CS241054`, Guide: Prof. Kavita Namdev) from a single-competition PHP/MySQL academic prototype into a **security-first, privacy-preserving full-stack web application**.

### 1.1 Problem Statement (From Reference PDFs)
College selection competitions (e.g., *Mr. & Ms. Fresher*, *Best Singer*, *Dance Competition*, *Talent Hunt*) traditionally rely on paper ballots, show of hands/applause, or informal messaging-group polls. These approaches suffer from:
- Slow, error-prone manual counting.
- Inability to enforce one-vote-per-voter reliably.
- No verified registered-voter list tied to institutional enrollment numbers.
- No permanent, auditable digital database record.

### 1.2 Original Functional Requirements (`FR1`–`FR9`) & Upgraded Equivalents

| Original ID | Original Requirement (PHP/MySQL) | Security-First Upgraded Requirement (Spring Boot + PostgreSQL + React) |
|---|---|---|
| **FR1** | Admin login (username, plaintext password in `ADMIN`) | Unified `USERS` table (`ADMIN`/`VOTER` only), BCrypt/Argon2id hashing, RS256 short-lived JWT in `HttpOnly` cookie, refresh-token rotation, CSRF protection, rate limiting, Admin TOTP MFA |
| **FR2** | Add contestant (name, dept, study year) | Admin adds contestants (`CONTESTANTS` master pool) and assigns them to specific polls (`POLL_CONTESTANTS`) |
| **FR3** | Update / delete contestant before voting | Update/remove contestants with safe referential checks (cannot silently corrupt active/closed poll ballots) |
| **FR4** | Voter registration (name, unique enrollment no., email) | Self-registration with password strength validation, unique `email` & `enrollment_number`, BCrypt hash, account activation/status controls |
| **FR5** | View contestants | Voters view contestants assigned to `OPEN` / `SCHEDULED` polls; Admins manage all contestants |
| **FR6** | Cast vote (one contestant) | Transactional vote casting into `VOTER_POLL_PARTICIPATION` + anonymous `BALLOTS` within poll's `[start_time, end_time]` window when `status = 'OPEN'` |
| **FR7** | Prevent duplicate voting (`UNIQUE(voter_id)`) | `UNIQUE (poll_id, voter_id)` in `VOTER_POLL_PARTICIPATION` enforces **1 vote per voter per poll** even under concurrent requests (`HTTP 409 CONFLICT`) |
| **FR8** | Count votes (`COUNT`, `GROUP BY`) | SQL `COUNT()` + `GROUP BY` + `ORDER BY` over `BALLOTS` joined with `POLL_CONTESTANTS` / `CONTESTANTS` |
| **FR9** | Display results (descending, ties) | Interactive Recharts visualizations, ranking & tie detection, participation %, and Admin CSV/PDF report exports |

### 1.3 Upgrade Mapping: Original Limitations → Modern Architecture

| Original Prototype Limitation (Slide 17 / Sec. 19–20) | Architectural Upgrade |
|---|---|
| One selection competition at a time | Multi-poll support (`POLLS`) with `DRAFT → SCHEDULED → OPEN → CLOSED → ARCHIVED` lifecycle |
| Plaintext passwords, no hashing, no OTP/MFA | BCrypt password hashing, asymmetric RS256 JWT + Refresh Token Rotation, Admin TOTP MFA, expiring hashed password-reset tokens |
| `VOTE` table linked `voter_id` directly to `contestant_id` (zero ballot secrecy) | Split into `VOTER_POLL_PARTICIPATION` (identity + duplicate prevention) and `BALLOTS` (anonymous contestant selection) in a single ACID transaction |
| Single local XAMPP server | Layered Spring Boot 3 REST API + React SPA + Supabase PostgreSQL with TLS, Flyway, and least-privilege DB roles |
| No auditability or operational controls | Append-only `AUDIT_LOGS` (zero secrets/ballot links), voter activation/deactivation, rate limiting |

---

## 2. Role Architecture (Strictly Two Application Roles)

No additional roles (`SUPER_ADMIN`, `MODERATOR`, `JUDGE`, `ORGANIZER`) exist anywhere in database constraints, JWT claims, Spring Security authorities, or React routes.

1. **`ADMIN`**
   - Manages polls (`DRAFT`, `SCHEDULED`, `OPEN`, `CLOSED`, `ARCHIVED`), time windows, and contestant assignments.
   - Manages contestants (`CONTESTANTS`) and registered voters (search, view participation status, activate/deactivate).
   - Views aggregate poll results, rankings, ties, participation statistics, audit logs, and exports CSV/PDF reports.
   - Configures own profile, password, and TOTP MFA.
   - **Privacy boundary:** No endpoint, query, or report allows an Admin to see which contestant an individual voter selected.

2. **`VOTER`**
   - Registers, logs in, updates allowed profile fields, changes/resets password, and logs out.
   - Views `OPEN` and `SCHEDULED` polls and their assigned contestants.
   - Casts **at most one vote per poll** during the valid voting window (`HTTP 409` on duplicate).
   - Views voting confirmation (without exposing ballot secret externally beyond confirmation) and own participation history (`poll_id`, timestamp, status — without storing/exposing secret mappings).
   - **Privacy & isolation boundary:** Cannot access admin endpoints, other voters' records, or modify/delete submitted votes.

---

## 3. High-Level System Architecture

```
+-------------------------------------------------------------------+
|                        USER BROWSER (React SPA)                   |
|  - Public Pages (Landing, About, Register, Login, Reset Password) |
|  - Admin Dashboard (Polls, Contestants, Voters, Results, Audits)  |
|  - Voter Dashboard (Active/Upcoming Polls, Vote, History)         |
|  * Zero secrets, zero Supabase keys, zero tokens in localStorage  |
|  * Holds HttpOnly Secure Cookies (access_token, refresh_token)    |
|  * Reads XSRF-TOKEN cookie -> sends X-XSRF-TOKEN header           |
+---------------------------------+---------------------------------+
                                  | HTTPS (Strict CORS + CSRF + TLS)
                                  v
+-------------------------------------------------------------------+
|               TRUSTED APPLICATION LAYER (Spring Boot 3)           |
|  - SecurityFilterChain: Cookie JWT Filter, CSRF, CORS, Headers    |
|  - Rate Limiter Filter (Auth & Vote endpoints)                    |
|  - @RestControllerAdvice Global Exception Handler                 |
|  - Controllers -> Services (@Transactional) -> JPA Repositories   |
|  - Flyway Migrations (Migration Owner Role)                       |
+---------------------------------+---------------------------------+
                                  | JDBC over SSL/TLS (sslmode=require)
                                  | Least-Privilege Runtime DB Role
                                  v
+-------------------------------------------------------------------+
|                DATABASE LAYER (Supabase PostgreSQL)               |
|  - Tables: users, polls, contestants, poll_contestants,           |
|    voter_poll_participation, ballots, refresh_tokens,             |
|    password_reset_tokens, audit_logs                              |
|  - Constraints: PK, FK, Composite FK, UNIQUE, CHECK               |
|  - Defense-in-depth: Restricted Data API & RLS policies           |
+-------------------------------------------------------------------+
```

---

## 4. Target Project Repository Structure

```text
Project/
├── docs/
│   └── phase-1/
│       ├── 01-project-blueprint.md
│       ├── 02-database-er-design.md
│       ├── 03-dfd-and-flows.md
│       ├── 04-security-architecture.md
│       └── 05-rest-api-contracts.md
├── database/
│   ├── migrations/              # Reference SQL & Supabase role/RLS setup scripts
│   └── seed/                    # Development seed SQL
├── backend/                     # Maven Spring Boot 3 (Java 21) application
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/voting/system/
│       │   │   ├── config/
│       │   │   ├── controller/
│       │   │   ├── dto/
│       │   │   ├── entity/
│       │   │   ├── repository/
│       │   │   ├── service/
│       │   │   ├── security/
│       │   │   ├── exception/
│       │   │   ├── mapper/
│       │   │   ├── util/
│       │   │   └── audit/
│       │   └── resources/
│       │       ├── application.yml
│       │       └── db/migration/
│       └── test/
└── frontend/                    # React.js SPA (Vite + React Router + Axios + Recharts)
    ├── package.json
    └── src/
        ├── api/
        ├── context/
        ├── components/
        ├── layouts/
        ├── pages/
        ├── routes/
        └── styles/
```

---

## 5. Ten-Phase Implementation Roadmap

| Phase | Focus | Key Deliverable & Checkpoint |
|---|---|---|
| **Phase 1** | Reference Analysis & Planning | Architecture, ER, DFDs, Security Design, API Contracts |
| **Phase 2** | PostgreSQL & Supabase Schema | SQL DDL, constraints, composite FKs, RLS, roles, seed data |
| **Phase 3** | Spring Boot Foundation | Maven project, Flyway, JPA entities, DTOs, repositories, CRUD |
| **Phase 4** | Security Implementation | RS256 JWT cookies, refresh rotation, CSRF, CORS, rate limit, MFA, audits |
| **Phase 5** | Admin Functionality | Poll lifecycle, contestant pool/assignment, voter management, CSV/PDF export |
| **Phase 6** | Voter Functionality | Registration, poll browsing, transactional vote casting (`409` on repeat), history |
| **Phase 7** | Results & Privacy Verification | `COUNT/GROUP BY` ranking, ties, participation %, privacy assertions |
| **Phase 8** | Frontend & Backend Integration | React pages wired to real APIs, cookie auth, auto-refresh, CSRF |
| **Phase 9** | Security Testing & Bug Fixing | JUnit, MockMvc, PostgreSQL concurrency/constraint tests, OWASP checks |
| **Phase 10** | Final Documentation & Deployment | Deployment guides (Vercel + Render + Supabase), full viva docs |
