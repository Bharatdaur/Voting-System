# Phase 2: PostgreSQL & Supabase Setup Guide

## 1. Overview
Phase 2 establishes the normalized 3NF PostgreSQL database schema with:
- Flyway migrations (`V1__init_schema.sql`, `V2__immutability_and_privacy_guards.sql`)
- Least-privilege runtime DB role (`voting_app_user`) separate from migration owner (`postgres`)
- Supabase Data API (`anon`, `authenticated`) lockdown + Row-Level Security (RLS)
- Immutability triggers blocking `UPDATE`/`DELETE` on `ballots`, `voter_poll_participation`, and `audit_logs`
- Development seed script (`database/seed/dev_seed.sql`)

## 2. Supabase Configuration Steps
1. Create a new project in the **Supabase Dashboard** (region close to your backend, SSL enforced).
2. In **Project Settings → Database**, copy the **Session Pooler** or **Direct** JDBC connection string (`sslmode=require`).
3. Run Flyway migrations (from `backend/` using the migration owner credentials) OR execute `V1__init_schema.sql` and `V2__immutability_and_privacy_guards.sql` in the **Supabase SQL Editor**.
4. Execute `database/supabase/01_roles_and_privileges.sql` (after replacing `CHANGE_ME_STRONG_APP_USER_PASSWORD` with a strong secret).
5. Execute `database/supabase/02_rls_policies.sql` to enable RLS across all 9 tables and restrict PostgREST access.
6. Verify constraints, columns, and privileges with `database/supabase/03_verify_schema.sql`.
7. *(Dev only)* Run `database/seed/dev_seed.sql` to populate sample competitions, contestants, and hashed accounts.

## 3. Verification Checklist
- [x] `users` restricts `role` to `('ADMIN', 'VOTER')`.
- [x] Case-insensitive unique email (`uq_users_email_lower`) and uppercase unique enrollment (`uq_users_enrollment_upper`).
- [x] `voter_poll_participation` enforces `UNIQUE (poll_id, voter_id)`.
- [x] `ballots` contains **no `voter_id` column** and enforces composite FK `(poll_id, contestant_id) -> poll_contestants(poll_id, contestant_id)`.
- [x] `ballots`, `voter_poll_participation`, and `audit_logs` reject `UPDATE`/`DELETE` via triggers and role privileges.
- [x] `anon` and `authenticated` PostgREST roles have zero access to application tables.
