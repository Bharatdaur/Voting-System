# Phase 1: Data Flow Diagrams (DFD), Use Case, Flowchart & Sequence Diagrams

## 1. DFD Level 0 (Context Diagram)

```mermaid
flowchart LR
    ADMIN["ADMIN"]
    VOTER["VOTER"]
    SYS(("0.0\nSecurity-First\nOnline Voting System"))

    ADMIN -->|"Login + TOTP, Poll & Contestant Mgmt,\nVoter Status Updates, Audit/Result Requests"| SYS
    SYS -->|"Poll Summaries, Aggregate Results,\nTurnout Stats, Audit Logs, CSV/PDF Reports"| ADMIN

    VOTER -->|"Registration, Login, Profile Updates,\nPoll Selection & Ballot Choice"| SYS
    SYS -->|"Active/Upcoming Polls, Contestant Profiles,\nVote Confirmation, Participation History"| VOTER
```

---

## 2. DFD Level 1 (Decomposed Processes & Data Stores)

```mermaid
flowchart TD
    ADMIN["ADMIN"]
    VOTER["VOTER"]

    P1(("1.0\nAuth & Session\nManagement"))
    P2(("2.0\nPoll & Contestant\nManagement"))
    P3(("3.0\nVoter Account\nManagement"))
    P4(("4.0\nTransactional\nVote Casting"))
    P5(("5.0\nResult Aggregation\n& Reporting"))

    D1[("D1: USERS")]
    D2[("D2: REFRESH_TOKENS")]
    D3[("D3: POLLS & POLL_CONTESTANTS")]
    D4[("D4: CONTESTANTS")]
    D5[("D5: VOTER_POLL_PARTICIPATION")]
    D6[("D6: BALLOTS")]
    D7[("D7: AUDIT_LOGS")]

    ADMIN -->|Credentials / MFA| P1
    VOTER -->|Registration / Login| P1
    P1 <--> D1
    P1 <--> D2
    P1 -->|Auth Events| D7

    ADMIN -->|Create/Lifecycle Polls & Assign Contestants| P2
    P2 <--> D3
    P2 <--> D4
    P2 -->|Poll/Contestant Events| D7

    ADMIN -->|Activate/Deactivate Voters| P3
    VOTER -->|Update Own Profile| P3
    P3 <--> D1
    P3 -->|Status Events| D7

    VOTER -->|Cast Vote in Poll| P4
    D3 -->|Poll Window & Contestant Check| P4
    D1 -->|Active Voter Check| P4
    P4 -->|Insert Unique Participation| D5
    P4 -->|Insert Anonymous Ballot| D6
    P4 -->|Confirmation / 409 Conflict| VOTER

    ADMIN -->|Request Results & Exports| P5
    D3 --> P5
    D4 --> P5
    D5 -->|Turnout Count Only| P5
    D6 -->|COUNT / GROUP BY| P5
    P5 -->|Export Event| D7
    P5 -->|Ranked Results & Stats| ADMIN
```

---

## 3. Use Case Diagram

```mermaid
flowchart LR
    subgraph Actors
        A["ADMIN"]
        V["VOTER"]
    end

    subgraph System["Online Voting System Boundary"]
        UC1(["Register Account"])
        UC2(["Login / Logout / Refresh JWT"])
        UC3(["Change / Reset Password"])
        UC4(["Manage Admin TOTP MFA"])
        UC5(["Create & Manage Polls Lifecycle"])
        UC6(["Manage Contestants & Assignments"])
        UC7(["View / Activate / Deactivate Voters"])
        UC8(["View Active & Upcoming Polls"])
        UC9(["Cast Vote (1 per Poll)"])
        UC10(["View Own Participation History"])
        UC11(["View Aggregate Results & Ties"])
        UC12(["Export CSV / PDF & View Audit Logs"])
    end

    A --- UC2
    A --- UC3
    A --- UC4
    A --- UC5
    A --- UC6
    A --- UC7
    A --- UC11
    A --- UC12

    V --- UC1
    V --- UC2
    V --- UC3
    V --- UC8
    V --- UC9
    V --- UC10
```

---

## 4. Upgraded Voting Flowchart

```mermaid
flowchart TD
    Start([Voter Submits Vote Request]) --> Auth{"Valid HttpOnly JWT &\nCSRF Token Verified?"}
    Auth -- No --> E401([Return 401 / 403])
    Auth -- Yes --> Role{"Role == VOTER &\nis_active == true?"}
    Role -- No --> E403([Return 403 Forbidden])
    Role -- Yes --> PollCheck{"Poll Exists, Status == OPEN\n& NOW between start/end?"}
    PollCheck -- No --> E400([Return 400/409 Poll Closed or Inactive])
    PollCheck -- Yes --> ContCheck{"Contestant Assigned\nto This Poll?"}
    ContCheck -- No --> E400B([Return 400 Invalid Contestant for Poll])
    ContCheck -- Yes --> TxStart["Begin ACID @Transactional"]
    TxStart --> InsertPart["INSERT INTO voter_poll_participation\n(poll_id, voter_id, 'SUBMITTED')"]
    InsertPart --> UniqueOK{"UNIQUE(poll_id, voter_id)\nSucceeded?"}
    UniqueOK -- No / 23505 --> Rollback["Rollback Transaction"] --> E409([Return 409 CONFLICT:\nAlready voted in this poll])
    UniqueOK -- Yes --> InsertBallot["INSERT INTO ballots\n(poll_id, contestant_id)"]
    InsertBallot --> Commit["Commit Both Inserts Atomically"] --> Success([Return 201 Created:\nVote Confirmation Receipt])
```

---

## 5. Sequence Diagrams

### 5.1 Authentication & Refresh Token Rotation Sequence

```mermaid
sequenceDiagram
    actor U as User (Admin/Voter)
    participant R as React SPA
    participant S as Spring Boot AuthController
    participant DB as PostgreSQL

    U->>R: Submit email + password (+ TOTP if Admin MFA enabled)
    R->>S: POST /api/auth/login (with X-XSRF-TOKEN)
    S->>DB: Lookup user, verify lock status & BCrypt hash (+ TOTP)
    DB-->>S: Valid user (token_version = N)
    S->>DB: Store SHA-256(refresh_token) with family_id
    S-->>R: 200 OK + Set-Cookie: access_token (HttpOnly, 5-10m), refresh_token (HttpOnly, /api/auth/refresh)

    Note over R,S: When access_token expires (401)
    R->>S: POST /api/auth/refresh (sends HttpOnly refresh_token + CSRF)
    S->>DB: Lookup SHA-256(refresh_token)
    alt Token valid & not revoked
        S->>DB: Mark old token revoked_at=NOW(), insert rotated child token in same family_id
        S-->>R: 200 OK + rotated access_token & refresh_token cookies
    else Token already revoked (REUSE DETECTED)
        S->>DB: Revoke ENTIRE token_family_id & log security alert in AUDIT_LOGS
        S-->>R: 401 Unauthorized (clear cookies, force re-login)
    end
```

### 5.2 Atomic Vote Submission & Result Calculation Sequence

```mermaid
sequenceDiagram
    actor V as Voter
    actor A as Admin
    participant API as Spring Boot Backend
    participant DB as PostgreSQL (Supabase)

    V->>API: POST /api/voter/polls/{pollId}/vote {contestantId}
    API->>API: Validate RS256 JWT Cookie, Role=VOTER, CSRF
    API->>DB: BEGIN TRANSACTION
    API->>DB: Verify poll OPEN & within [start_time, end_time]
    API->>DB: INSERT INTO voter_poll_participation (poll_id, voter_id)
    alt Duplicate vote or concurrent race
        DB-->>API: SQLSTATE 23505 (UNIQUE violation)
        API->>DB: ROLLBACK
        API-->>V: 409 Conflict ("You have already voted in this poll")
    else First vote in this poll
        API->>DB: INSERT INTO ballots (poll_id, contestant_id)
        API->>DB: COMMIT
        API-->>V: 201 Created (confirmation receipt, no voter-to-choice leak)
    end

    A->>API: GET /api/admin/polls/{pollId}/results
    API->>DB: SELECT contestant, COUNT(b.id) FROM poll_contestants LEFT JOIN ballots GROUP BY ... ORDER BY DESC
    DB-->>API: Aggregate counts + turnout count from participation table
    API-->>A: 200 OK (Ranked results, ties, participation %, zero voter-choice mapping)
```
