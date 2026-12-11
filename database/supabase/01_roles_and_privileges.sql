-- ============================================================================
-- Supabase PostgreSQL Least-Privilege Roles & Schema Hardening
-- Run as Supabase postgres / migration admin in Supabase SQL Editor.
-- Replace placeholder passwords with strong random secrets stored in Secret Manager.
-- ============================================================================

-- 1. Create dedicated non-superuser role for Spring Boot runtime (DML only)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'voting_app_user') THEN
        CREATE ROLE voting_app_user LOGIN PASSWORD 'CHANGE_ME_STRONG_APP_PASSWORD'
            NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT;
    END IF;
END
$$;

-- 2. Revoke public schema access from PUBLIC and Supabase Data API roles (anon / authenticated)
REVOKE ALL ON SCHEMA public FROM PUBLIC;
REVOKE ALL ON ALL TABLES IN SCHEMA public FROM PUBLIC;
REVOKE ALL ON ALL SEQUENCES IN SCHEMA public FROM PUBLIC;

-- Lock down Supabase PostgREST Data API roles so browser clients cannot query tables
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'anon') THEN
        REVOKE USAGE ON SCHEMA public FROM anon;
        REVOKE ALL ON ALL TABLES IN SCHEMA public FROM anon;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'authenticated') THEN
        REVOKE USAGE ON SCHEMA public FROM authenticated;
        REVOKE ALL ON ALL TABLES IN SCHEMA public FROM authenticated;
    END IF;
END
$$;

-- 3. Grant strictly required table privileges to voting_app_user
GRANT USAGE ON SCHEMA public TO voting_app_user;

-- Standard CRUD tables
GRANT SELECT, INSERT, UPDATE, DELETE ON users, polls, contestants, poll_contestants,
    refresh_tokens, password_reset_tokens TO voting_app_user;

-- Append-only tables (NO UPDATE or DELETE privileges at PostgreSQL RBAC level!)
GRANT SELECT, INSERT ON voter_poll_participation, ballots, audit_logs TO voting_app_user;

-- Prevent future accidental grants to PUBLIC/anon
ALTER DEFAULT PRIVILEGES IN SCHEMA public REVOKE ALL ON TABLES FROM PUBLIC;
