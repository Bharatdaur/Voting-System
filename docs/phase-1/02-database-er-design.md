# Phase 1: Privacy-Focused PostgreSQL Database Design & ER Diagram

## 1. Normalization & Design Principles

- **Third Normal Form (3NF):** Every non-key attribute depends solely on the primary key of its table (the key, the whole key, and nothing but the key). No transitive dependencies exist.
- **UUID Primary Keys:** All entities use `UUID` primary keys (`gen_random_uuid()`) to eliminate predictable sequential ID enumeration (mitigating IDOR probing).
- **Ballot Secrecy by Schema Design:** Unlike the original 4-table prototype where `VOTE(vote_id, voter_id, contestant_id)` exposed every voter's choice, the upgraded schema **physically separates participation from selection**:
  - `VOTER_POLL_PARTICIPATION` records *who* voted in *which poll* (`UNIQUE(poll_id, voter_id)`).
  - `BALLOTS` records *which contestant* received a vote in *which poll* — with **no `voter_id` column** and **no foreign key to `USERS`**.
- **Composite Foreign Key Integrity:** `BALLOTS(poll_id, contestant_id)` references `POLL_CONTESTANTS(poll_id, contestant_id)`, guaranteeing at the PostgreSQL engine level that a ballot can never be cast for a contestant not assigned to that poll.
- **Timestamp Privacy:** `BALLOTS.submitted_at` is stored for internal integrity (or truncated/omitted in administrative exports) and **never joined or correlated with `VOTER_POLL_PARTICIPATION.submitted_at`** in any API response or report.

---

## 2. Entity-Relationship (ER) Diagram

```mermaid
erDiagram
    USERS ||--o{ POLLS : "creates (ADMIN)"
    USERS ||--o{ VOTER_POLL_PARTICIPATION : "participates in"
    USERS ||--o{ REFRESH_TOKENS : "owns"
    USERS ||--o{ PASSWORD_RESET_TOKENS : "requests"
    USERS ||--o{ AUDIT_LOGS : "triggers (nullable)"

    POLLS ||--o{ POLL_CONTESTANTS : "has assigned"
    CONTESTANTS ||--o{ POLL_CONTESTANTS : "competes in"

    POLLS ||--o{ VOTER_POLL_PARTICIPATION : "tracks turnout for"
    POLL_CONTESTANTS ||--o{ BALLOTS : "receives anonymous"

    USERS {
        uuid id PK
        varchar full_name
        varchar email UK
        varchar password_hash
        varchar enrollment_number UK
        varchar role "CHECK (ADMIN, VOTER)"
        boolean is_active
        boolean email_verified
        integer token_version
        boolean mfa_enabled
        varchar mfa_secret_encrypted
        integer failed_login_attempts
        timestamptz locked_until
        timestamptz created_at
        timestamptz updated_at
    }

    POLLS {
        uuid id PK
        varchar title
        text description
        varchar category
        timestamptz start_time
        timestamptz end_time
        varchar status "DRAFT|SCHEDULED|OPEN|CLOSED|ARCHIVED"
        uuid created_by FK
        timestamptz created_at
        timestamptz updated_at
    }

    CONTESTANTS {
        uuid id PK
        varchar full_name
        varchar department
        integer study_year "CHECK (1..6)"
        text description
        varchar photo_url
        timestamptz created_at
        timestamptz updated_at
    }

    POLL_CONTESTANTS {
        uuid id PK
        uuid poll_id FK
        uuid contestant_id FK
        timestamptz created_at
    }

    VOTER_POLL_PARTICIPATION {
        uuid id PK
        uuid poll_id FK
        uuid voter_id FK
        varchar participation_status "SUBMITTED"
        timestamptz submitted_at
    }

    BALLOTS {
        uuid id PK
        uuid poll_id FK
        uuid contestant_id FK
        timestamptz submitted_at
    }

    REFRESH_TOKENS {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK
        uuid token_family_id
        timestamptz expires_at
        timestamptz revoked_at
        timestamptz created_at
        timestamptz last_used_at
    }

    PASSWORD_RESET_TOKENS {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK
        timestamptz expires_at
        timestamptz used_at
        timestamptz created_at
    }

    AUDIT_LOGS {
        uuid id PK
        uuid actor_id FK
        varchar actor_role
        varchar action
        varchar target_type
        varchar target_id
        varchar ip_address
        text details
        timestamptz created_at
    }
```

---

## 3. Relationship & Constraint Explanations

| # | Relationship | Cardinality | Database Enforcement | Business & Security Purpose |
|---|---|---|---|---|
| 1 | `USERS (ADMIN) → POLLS` | `1 : N` | `polls.created_by REFERENCES users(id) ON DELETE RESTRICT` | Tracks which Admin created each poll; prevents orphan polls. |
| 2 | `POLLS ↔ CONTESTANTS` via `POLL_CONTESTANTS` | `M : N` | `UNIQUE(poll_id, contestant_id)` | Allows a contestant (e.g., an artist or student) to participate in multiple polls, while blocking duplicate assignment to the same poll. |
| 3 | `USERS (VOTER) → VOTER_POLL_PARTICIPATION ← POLLS` | `M : N` (restricted to `1` per pair) | `UNIQUE(poll_id, voter_id)` | **Core duplicate-vote lock.** Concurrent inserts for the same `(poll_id, voter_id)` trigger PostgreSQL SQLSTATE `23505` (`unique_violation`), rolled back and mapped to `HTTP 409 CONFLICT`. |
| 4 | `POLL_CONTESTANTS → BALLOTS` | `1 : N` (composite FK) | `FOREIGN KEY (poll_id, contestant_id) REFERENCES poll_contestants(poll_id, contestant_id) ON DELETE RESTRICT` | Guarantees every ballot references a contestant that actually belongs to that poll, and blocks deleting a contestant/assignment once ballots exist. |
| 5 | `USERS → REFRESH_TOKENS` | `1 : N` | `user_id REFERENCES users(id) ON DELETE CASCADE` | Enables multi-device sessions while allowing family-wide revocation on token reuse and full revocation on logout/password reset/deactivation. |
| 6 | `USERS → PASSWORD_RESET_TOKENS` | `1 : N` | `user_id REFERENCES users(id) ON DELETE CASCADE`, `token_hash UNIQUE` | Stores SHA-256 hash of single-use expiring reset tokens. |
| 7 | `USERS → AUDIT_LOGS` | `1 : N` (nullable actor) | `actor_id REFERENCES users(id) ON DELETE SET NULL` | Preserves immutable audit history even if an account were removed, and captures unauthenticated security events (failed logins, rate-limit triggers). |

---

## 4. Transactional Voting & Counting Mechanics

### 4.1 Atomic Two-Step Vote Transaction (`@Transactional`)
1. Authenticate caller from `HttpOnly` access JWT (`role = VOTER`, `is_active = true`, `token_version` matches DB).
2. Lock/read `POLLS` row (or verify `status = 'OPEN'` and `NOW() BETWEEN start_time AND end_time`).
3. Verify `(poll_id, voter_id)` does not exist; execute `INSERT INTO voter_poll_participation (poll_id, voter_id, participation_status, submitted_at) ...`
   - If two concurrent requests race past step 3, PostgreSQL `UNIQUE(poll_id, voter_id)` rejects the second with `23505`, aborting the transaction (`HTTP 409 CONFLICT`).
4. Execute `INSERT INTO ballots (poll_id, contestant_id, submitted_at) ...`
   - Composite FK `(poll_id, contestant_id)` rejects any contestant not assigned to `poll_id` (`HTTP 400 / 422`).
5. Commit both inserts atomically. Never log `(voter_id, contestant_id)` together.

### 4.2 SQL Result Aggregation Query
```sql
SELECT
    c.id AS contestant_id,
    c.full_name,
    c.department,
    c.study_year,
    COUNT(b.id) AS total_votes,
    DENSE_RANK() OVER (ORDER BY COUNT(b.id) DESC) AS rank_position
FROM poll_contestants pc
JOIN contestants c ON c.id = pc.contestant_id
LEFT JOIN ballots b
    ON b.poll_id = pc.poll_id
   AND b.contestant_id = pc.contestant_id
WHERE pc.poll_id = :pollId
GROUP BY c.id, c.full_name, c.department, c.study_year
ORDER BY total_votes DESC, c.full_name ASC;
```
- Uses `LEFT JOIN` so contestants with `0` votes still appear in the results table.
- `DENSE_RANK()` / service-layer tie computation identifies winners and ties accurately (matching Table 9 of the Synopsis).
