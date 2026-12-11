# Security-First Online Voting System for a Selection Competition

A production-quality, privacy-preserving B.Tech. CSE (DBMS) full-stack application upgrading the original single-competition PHP/MySQL academic prototype (*Acropolis Institute of Technology & Research, Indore*) to **Java 21 + Spring Boot 3.4 + Spring Security + Flyway + Supabase PostgreSQL + React.js**.

---

## Key Capabilities & Security Guarantees

- **Strictly Two Application Roles:** `ADMIN` and `VOTER` (enforced via PostgreSQL `CHECK` constraints, RS256 JWT claims, Spring Security `@PreAuthorize`, and React route guards).
- **Multi-Poll Management:** Supports multiple concurrent competitions (*Mr. & Ms. Fresher*, *Best Singer*, *Dance Competition*, *Talent Hunt*) with strict lifecycle transitions: `DRAFT → SCHEDULED → OPEN → CLOSED → ARCHIVED`.
- **Ballot Secrecy by Schema Design:**
  - `VOTER_POLL_PARTICIPATION` tracks *who* voted per poll with `UNIQUE (poll_id, voter_id)` to prevent duplicate & concurrent race-condition voting (`HTTP 409 CONFLICT`).
  - `BALLOTS` stores anonymous contestant selections with **no `voter_id` column** and a composite foreign key `(poll_id, contestant_id) REFERENCES poll_contestants(poll_id, contestant_id)`.
  - Both records are committed atomically inside a single `@Transactional` boundary.
- **RS256 JWT in `HttpOnly` Cookies:** Short-lived RS256 access tokens (8 min) and rotating opaque refresh tokens (SHA-256 hashed in PostgreSQL) stored exclusively in `HttpOnly` cookies — **zero tokens in `localStorage` or `sessionStorage`**.
- **Refresh-Token Reuse Detection:** Replaying a previously rotated/revoked refresh token automatically revokes the entire `token_family_id`, increments `token_version`, and logs a security alert in `AUDIT_LOGS`.
- **Defense in Depth:** BCrypt (cost 12) password hashing, SPA CSRF protection (`XSRF-TOKEN` + `X-XSRF-TOKEN`), strict CORS allowlist, Caffeine rate limiting + progressive login lockout, optional Admin TOTP MFA (AES-256-GCM encrypted secrets), immutable `ballots`/`audit_logs` DB triggers, CSV formula-injection neutralization, and PDF/CSV aggregate exports.

---

## Repository Structure

```text
Project/
├── docs/
│   ├── phase-1/                 # Blueprint, ER Diagram, DFD L0/L1, Flowcharts, Security & API Specs
│   ├── phase-2/                 # Supabase & PostgreSQL Role/RLS Setup Guide
│   └── phase-10/                # Deployment & Postman Verification Guides
├── database/
│   ├── supabase/                # Least-privilege roles, RLS policies, schema verification SQL
│   └── seed/                    # Optional development seed SQL (pgcrypto BCrypt hashes)
├── backend/                     # Java 21 + Spring Boot 3.4 Maven REST API + Flyway + Integration Tests
└── frontend/                    # React 18 + Vite + React Router + Axios + Recharts SPA
```

---

## Local Development Setup

### Prerequisites
- **Java 21 LTS** (`java -version`)
- **Apache Maven 3.9+** (`mvn -version`)
- **Node.js 20+** and **npm** (`node -v`)
- **PostgreSQL 15+** (either a **Supabase PostgreSQL** project or local PostgreSQL instance)

### 1. Configure Environment Variables
Copy `.env.example` to `.env` (never commit `.env`):
```bash
cp .env.example .env
```
Set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `FLYWAY_URL`, `FLYWAY_USER`, and `FLYWAY_PASSWORD` pointing to your Supabase PostgreSQL database (`?sslmode=require`).

### 2. Initialize Supabase Database Security (Recommended)
Run the scripts in `database/supabase/` in the Supabase SQL Editor after Flyway runs `V1__init_schema.sql` and `V2__immutability_and_privacy_guards.sql`:
1. `01_roles_and_privileges.sql` — Creates `voting_app_user` (DML-only, no `UPDATE`/`DELETE` on `ballots`, `voter_poll_participation`, `audit_logs`) and revokes `anon`/`authenticated` Data API table access.
2. `02_rls_policies.sql` — Enables Row-Level Security across all 9 tables.
3. `03_verify_schema.sql` — Verifies constraints, missing `voter_id` in `ballots`, and role grants.

### 3. Run the Backend
```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```
In `dev` profile, `DevDataSeeder` seeds initial accounts if the database is empty:
- **Admin:** `admin@acropolis.edu.in` / `Admin@2026!`
- **Voters:** `karan.mehta@acropolis.edu.in` and `sana.khan@acropolis.edu.in` / `Voter@2026!`

### 4. Run the Frontend
```bash
cd frontend
npm install
npm run dev
```
Open `http://localhost:5173`. Vite proxies `/api/*` to `http://localhost:8080`, preserving same-origin cookies and CSRF handling during local development.

---

## Automated Verification & Integration Tests

Run the real-PostgreSQL test suite (backed by `io.zonky.test:embedded-postgres`, executing Flyway `V1` + `V2` migrations):
```bash
cd backend
mvn test
```

---

## Honest Security Scope & Known Limitations
No application can claim 100% immunity from all attacks. Documented residual boundaries:
1. **Self-Registration Identity Proofing:** Voters self-register with email + enrollment number; institutional verification relies on email uniqueness checks and Admin voter review/deactivation unless institutional SSO or pre-loaded enrollment whitelists are enabled.
2. **Single-Instance Rate Limiting:** Caffeine in-memory counters protect single-node deployments; horizontally scaled clusters require Redis-backed rate limiting.
3. **Academic Scope:** Suitable for campus selection competitions; legally binding government elections require cryptographic mixnets/ZKP and hardware security modules (HSMs).
4. **Free-Tier Hosting Limits:** Free plans on Render, Vercel, and Supabase impose sleep/idle timeouts, connection limits, and storage caps; uninterrupted 24/7 SLA is not guaranteed on free tiers.
