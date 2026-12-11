-- ============================================================================
-- V2__immutability_and_privacy_guards.sql
-- Database-level immutability guards for ballots, participation, and audit logs
-- ============================================================================

CREATE OR REPLACE FUNCTION prevent_vote_or_audit_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'Direct UPDATE or DELETE on % is prohibited by ballot integrity policy.', TG_TABLE_NAME
        USING ERRCODE = '42501';
END;
$$ LANGUAGE plpgsql;

-- Ballots cannot be modified or deleted once cast
CREATE TRIGGER trg_ballots_immutable
    BEFORE UPDATE OR DELETE ON ballots
    FOR EACH ROW EXECUTE FUNCTION prevent_vote_or_audit_mutation();

-- Participation records cannot be altered or erased to bypass one-vote-per-poll
CREATE TRIGGER trg_participation_immutable
    BEFORE UPDATE OR DELETE ON voter_poll_participation
    FOR EACH ROW EXECUTE FUNCTION prevent_vote_or_audit_mutation();

-- Audit logs are strictly append-only
CREATE TRIGGER trg_audit_logs_immutable
    BEFORE UPDATE OR DELETE ON audit_logs
    FOR EACH ROW EXECUTE FUNCTION prevent_vote_or_audit_mutation();
