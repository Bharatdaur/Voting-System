-- ============================================================================
-- Database Integrity & Constraint Verification Script
-- Run manually in Supabase SQL Editor or psql to verify Phase 2 constraints.
-- ============================================================================

-- 1. List all tables and RLS status
SELECT tablename, rowsecurity
FROM pg_tables
WHERE schemaname = 'public'
ORDER BY tablename;

-- 2. Verify UNIQUE constraints (especially uq_voter_poll_participation & uq_poll_contestant)
SELECT tc.table_name, tc.constraint_name, tc.constraint_type
FROM information_schema.table_constraints tc
WHERE tc.table_schema = 'public'
  AND tc.constraint_type IN ('PRIMARY KEY', 'UNIQUE', 'FOREIGN KEY', 'CHECK')
ORDER BY tc.table_name, tc.constraint_type, tc.constraint_name;

-- 3. Verify BALLOTS table does NOT contain any voter_id column
SELECT column_name
FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'ballots';

-- 4. Verify privileges of voting_app_user (should NOT have UPDATE/DELETE on ballots, vpp, audit_logs)
SELECT table_name, privilege_type
FROM information_schema.role_table_grants
WHERE grantee = 'voting_app_user'
ORDER BY table_name, privilege_type;
