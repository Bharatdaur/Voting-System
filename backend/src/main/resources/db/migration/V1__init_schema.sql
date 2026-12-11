-- ============================================================================
-- V1__init_schema.sql
-- Security-First Online Voting System - Core 3NF PostgreSQL Schema
-- Compatible with PostgreSQL 15+ and Supabase PostgreSQL
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ----------------------------------------------------------------------------
-- 1. USERS (Strictly two roles: ADMIN, VOTER)
-- ----------------------------------------------------------------------------
CREATE TABLE users (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name               VARCHAR(120) NOT NULL,
    email                   VARCHAR(255) NOT NULL,
    password_hash           VARCHAR(255) NOT NULL,
    enrollment_number       VARCHAR(40),
    role                    VARCHAR(10)  NOT NULL,
    is_active               BOOLEAN      NOT NULL DEFAULT TRUE,
    email_verified          BOOLEAN      NOT NULL DEFAULT FALSE,
    token_version           INTEGER      NOT NULL DEFAULT 1,
    mfa_enabled             BOOLEAN      NOT NULL DEFAULT FALSE,
    mfa_secret_encrypted    VARCHAR(512),
    failed_login_attempts   INTEGER      NOT NULL DEFAULT 0,
    locked_until            TIMESTAMPTZ,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT uq_users_enrollment_number UNIQUE (enrollment_number),
    CONSTRAINT chk_users_role CHECK (role IN ('ADMIN', 'VOTER')),
    CONSTRAINT chk_users_voter_enrollment CHECK (
        role = 'ADMIN' OR (enrollment_number IS NOT NULL AND length(btrim(enrollment_number)) >= 3)
    ),
    CONSTRAINT chk_users_token_version CHECK (token_version >= 1),
    CONSTRAINT chk_users_failed_attempts CHECK (failed_login_attempts >= 0),
    CONSTRAINT chk_users_password_hash_nonempty CHECK (length(btrim(password_hash)) >= 20)
);

CREATE UNIQUE INDEX uq_users_email_lower ON users (LOWER(email));
CREATE UNIQUE INDEX uq_users_enrollment_upper
    ON users (UPPER(enrollment_number))
    WHERE enrollment_number IS NOT NULL;
CREATE INDEX idx_users_role_active ON users (role, is_active);

-- ----------------------------------------------------------------------------
-- 2. POLLS (Multiple Independent Competitions)
-- ----------------------------------------------------------------------------
CREATE TABLE polls (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title       VARCHAR(150) NOT NULL,
    description TEXT,
    category    VARCHAR(80)  NOT NULL,
    start_time  TIMESTAMPTZ  NOT NULL,
    end_time    TIMESTAMPTZ  NOT NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    created_by  UUID         NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_polls_created_by FOREIGN KEY (created_by)
        REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT chk_polls_status CHECK (status IN ('DRAFT', 'SCHEDULED', 'OPEN', 'CLOSED', 'ARCHIVED')),
    CONSTRAINT chk_polls_time_window CHECK (end_time > start_time)
);

CREATE INDEX idx_polls_status_window ON polls (status, start_time, end_time);
CREATE INDEX idx_polls_created_by ON polls (created_by);

-- ----------------------------------------------------------------------------
-- 3. CONTESTANTS (Master Contestant Profiles)
-- ----------------------------------------------------------------------------
CREATE TABLE contestants (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name   VARCHAR(120) NOT NULL,
    department  VARCHAR(80)  NOT NULL,
    study_year  INTEGER      NOT NULL,
    description TEXT,
    photo_url   VARCHAR(500),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_contestants_study_year CHECK (study_year BETWEEN 1 AND 6)
);

CREATE INDEX idx_contestants_department ON contestants (department);

-- ----------------------------------------------------------------------------
-- 4. POLL_CONTESTANTS (Many-to-Many: Polls <-> Contestants)
-- ----------------------------------------------------------------------------
CREATE TABLE poll_contestants (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    poll_id       UUID NOT NULL,
    contestant_id UUID NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_pc_poll FOREIGN KEY (poll_id)
        REFERENCES polls(id) ON DELETE CASCADE,
    CONSTRAINT fk_pc_contestant FOREIGN KEY (contestant_id)
        REFERENCES contestants(id) ON DELETE RESTRICT,
    CONSTRAINT uq_poll_contestant UNIQUE (poll_id, contestant_id)
);

CREATE INDEX idx_pc_contestant_id ON poll_contestants (contestant_id);

-- ----------------------------------------------------------------------------
-- 5. VOTER_POLL_PARTICIPATION (Duplicate-Vote Prevention, Identity Only)
-- ----------------------------------------------------------------------------
CREATE TABLE voter_poll_participation (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    poll_id              UUID NOT NULL,
    voter_id             UUID NOT NULL,
    participation_status VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED',
    submitted_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_vpp_poll FOREIGN KEY (poll_id)
        REFERENCES polls(id) ON DELETE RESTRICT,
    CONSTRAINT fk_vpp_voter FOREIGN KEY (voter_id)
        REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT uq_voter_poll_participation UNIQUE (poll_id, voter_id),
    CONSTRAINT chk_vpp_status CHECK (participation_status IN ('SUBMITTED'))
);

CREATE INDEX idx_vpp_voter_id ON voter_poll_participation (voter_id);
CREATE INDEX idx_vpp_poll_id ON voter_poll_participation (poll_id);

-- ----------------------------------------------------------------------------
-- 6. BALLOTS (Anonymous Contestant Selections — NO voter_id Column)
-- ----------------------------------------------------------------------------
CREATE TABLE ballots (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    poll_id       UUID NOT NULL,
    contestant_id UUID NOT NULL,
    submitted_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_ballots_poll FOREIGN KEY (poll_id)
        REFERENCES polls(id) ON DELETE RESTRICT,
    CONSTRAINT fk_ballots_poll_contestant FOREIGN KEY (poll_id, contestant_id)
        REFERENCES poll_contestants(poll_id, contestant_id) ON DELETE RESTRICT
);

CREATE INDEX idx_ballots_poll_contestant ON ballots (poll_id, contestant_id);

-- ----------------------------------------------------------------------------
-- 7. REFRESH_TOKENS (Hashed Refresh Tokens with Family Reuse Detection)
-- ----------------------------------------------------------------------------
CREATE TABLE refresh_tokens (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID         NOT NULL,
    token_hash      VARCHAR(128) NOT NULL,
    token_family_id UUID         NOT NULL,
    expires_at      TIMESTAMPTZ  NOT NULL,
    revoked_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    last_used_at    TIMESTAMPTZ,

    CONSTRAINT fk_rt_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_rt_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_rt_user_id ON refresh_tokens (user_id);
CREATE INDEX idx_rt_family_id ON refresh_tokens (token_family_id);
CREATE INDEX idx_rt_expires_at ON refresh_tokens (expires_at);

-- ----------------------------------------------------------------------------
-- 8. PASSWORD_RESET_TOKENS (Hashed, Single-Use, Expiring)
-- ----------------------------------------------------------------------------
CREATE TABLE password_reset_tokens (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL,
    token_hash VARCHAR(128) NOT NULL,
    expires_at TIMESTAMPTZ  NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_prt_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_prt_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_prt_user_id ON password_reset_tokens (user_id);

-- ----------------------------------------------------------------------------
-- 9. AUDIT_LOGS (Administrative & Security Events — Never Secrets or Ballots)
-- ----------------------------------------------------------------------------
CREATE TABLE audit_logs (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id    UUID,
    actor_role  VARCHAR(10),
    action      VARCHAR(80) NOT NULL,
    target_type VARCHAR(60),
    target_id   VARCHAR(80),
    ip_address  VARCHAR(64),
    details     TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id)
        REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT chk_audit_actor_role CHECK (actor_role IS NULL OR actor_role IN ('ADMIN', 'VOTER'))
);

CREATE INDEX idx_audit_created_at ON audit_logs (created_at DESC);
CREATE INDEX idx_audit_action ON audit_logs (action);
CREATE INDEX idx_audit_actor_id ON audit_logs (actor_id);

-- ----------------------------------------------------------------------------
-- 10. Automatic updated_at Trigger
-- ----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION set_updated_at_timestamp()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at_timestamp();

CREATE TRIGGER trg_polls_updated_at
    BEFORE UPDATE ON polls
    FOR EACH ROW EXECUTE FUNCTION set_updated_at_timestamp();

CREATE TRIGGER trg_contestants_updated_at
    BEFORE UPDATE ON contestants
    FOR EACH ROW EXECUTE FUNCTION set_updated_at_timestamp();
