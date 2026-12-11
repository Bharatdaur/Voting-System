-- ============================================================================
-- Supabase Row-Level Security (RLS) Defense-in-Depth Policies
-- Note:
--   1. PostgREST roles (anon, authenticated) have zero policies -> denied by default.
--   2. Direct JDBC connections from Spring Boot authenticate as `voting_app_user`
--      (NOT postgres superuser, NOT BYPASSRLS) with explicit policy scope.
--   3. Remember: Spring Boot enforces fine-grained role & ownership checks,
--      while RLS blocks direct PostgREST exposure and unauthorized DB access.
-- ============================================================================

ALTER TABLE users ENABLE ROW LEVEL SECURITY;
ALTER TABLE polls ENABLE ROW LEVEL SECURITY;
ALTER TABLE contestants ENABLE ROW LEVEL SECURITY;
ALTER TABLE poll_contestants ENABLE ROW LEVEL SECURITY;
ALTER TABLE voter_poll_participation ENABLE ROW LEVEL SECURITY;
ALTER TABLE ballots ENABLE ROW LEVEL SECURITY;
ALTER TABLE refresh_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE password_reset_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_logs ENABLE ROW LEVEL SECURITY;

-- Force RLS even for table owners if needed (leave Flyway owner able to migrate, enforce on runtime role)
-- Explicit policies exclusively for `voting_app_user` (Supabase `anon` & `authenticated` remain completely blocked):

CREATE POLICY app_users_policy ON users
    FOR ALL TO voting_app_user USING (true) WITH CHECK (true);

CREATE POLICY app_polls_policy ON polls
    FOR ALL TO voting_app_user USING (true) WITH CHECK (true);

CREATE POLICY app_contestants_policy ON contestants
    FOR ALL TO voting_app_user USING (true) WITH CHECK (true);

CREATE POLICY app_poll_contestants_policy ON poll_contestants
    FOR ALL TO voting_app_user USING (true) WITH CHECK (true);

CREATE POLICY app_vpp_select_insert ON voter_poll_participation
    FOR SELECT TO voting_app_user USING (true);
CREATE POLICY app_vpp_insert ON voter_poll_participation
    FOR INSERT TO voting_app_user WITH CHECK (true);

CREATE POLICY app_ballots_select ON ballots
    FOR SELECT TO voting_app_user USING (true);
CREATE POLICY app_ballots_insert ON ballots
    FOR INSERT TO voting_app_user WITH CHECK (true);

CREATE POLICY app_refresh_tokens_policy ON refresh_tokens
    FOR ALL TO voting_app_user USING (true) WITH CHECK (true);

CREATE POLICY app_password_reset_policy ON password_reset_tokens
    FOR ALL TO voting_app_user USING (true) WITH CHECK (true);

CREATE POLICY app_audit_logs_select ON audit_logs
    FOR SELECT TO voting_app_user USING (true);
CREATE POLICY app_audit_logs_insert ON audit_logs
    FOR INSERT TO voting_app_user WITH CHECK (true);
