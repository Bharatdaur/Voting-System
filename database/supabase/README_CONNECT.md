# Connecting to Supabase Project `kitzjmcddoshhkvarjhq`

**Project URL:** `https://kitzjmcddoshhkvarjhq.supabase.co`  
**Session Pooler Endpoint:** `aws-1-ap-northeast-1.pooler.supabase.com:5432`  
*(React never connects to Supabase directly and never receives Supabase `anon` or `service_role` keys.)*

## Step 1: Add Your Database Password to `.env`
Open `d:\DBMS project\Project\.env` (already created and git-ignored) and replace `REPLACE_WITH_YOUR_SUPABASE_DB_PASSWORD` in `DB_PASSWORD` and `FLYWAY_PASSWORD` with your Supabase database password.

## Step 2: Run Spring Boot to Apply Flyway Migrations (`V1` & `V2`)
From `d:\DBMS project\Project\backend`:
```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```
This connects to `aws-1-ap-northeast-1.pooler.supabase.com:5432/postgres?sslmode=require`, runs `V1__init_schema.sql` and `V2__immutability_and_privacy_guards.sql`, validates Hibernate schema mappings, and seeds initial dev accounts (`admin@acropolis.edu.in` / `Admin@2026!`, `karan.mehta@acropolis.edu.in` / `Voter@2026!`).

## Step 3: Apply Least-Privilege Roles & RLS in Supabase SQL Editor
In Supabase Dashboard → **SQL Editor**, execute in order:
1. `database/supabase/01_roles_and_privileges.sql` *(replace `CHANGE_ME_STRONG_APP_PASSWORD` with a new strong password for `voting_app_user`)*
2. `database/supabase/02_rls_policies.sql`
3. `database/supabase/03_verify_schema.sql`

## Step 4: Switch Runtime to Least-Privilege `voting_app_user`
Update `d:\DBMS project\Project\.env`:
```properties
DB_USERNAME=voting_app_user.kitzjmcddoshhkvarjhq
DB_PASSWORD=<your-new-voting_app_user-password>
FLYWAY_ENABLED=false
```
Restart the Spring Boot backend so normal runtime traffic never uses the `postgres` role.
