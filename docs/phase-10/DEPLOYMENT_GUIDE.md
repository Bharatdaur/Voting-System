# Phase 10: Render & Supabase Deployment Guide

## 1. Can You Deploy Frontend & Backend Together on Render?

Yes — on Render, frontend and backend are **separate services** (a **Docker Web Service** for Spring Boot and a **Static Site** for React/Vite), **but you can deploy both in one action** using the included [render.yaml](file:///d:/DBMS%20project/Project/render.yaml) **Render Blueprint**.

```text
[Browser] --HTTPS--> [Render Static Site (campusvote-web)]
                             |
                             v  HTTPS (Credentials + CSRF)
                     [Render Docker Web Service (campusvote-api)]
                             |
                             v  JDBC SSL (sslmode=require)
                     [Supabase PostgreSQL (kitzjmcddoshhkvarjhq)]
```

> **Free-Tier Hosting Disclaimer:** Render Free Web Services automatically spin down after 15 minutes of inactivity (causing a ~30–60s cold start on the next request) and have monthly usage caps. Supabase free-tier databases may pause after 7 days of inactivity. Free tiers do not guarantee uninterrupted 24/7 availability.

---

## 2. Step 1 — Prepare Supabase PostgreSQL for Production

Since your Supabase database (`kitzjmcddoshhkvarjhq`) already has the Flyway schema (`V1` & `V2`):
1. Open Supabase **SQL Editor** and run:
   - `database/supabase/01_roles_and_privileges.sql` *(replace `CHANGE_ME_STRONG_APP_PASSWORD` with a strong password for `voting_app_user`)*
   - `database/supabase/02_rls_policies.sql`
   - `database/supabase/03_verify_schema.sql`
2. *(Important for `prod` profile)* `DevDataSeeder` only runs in `dev`. Make sure your production Admin account exists in `users` (either created earlier in dev or inserted via SQL using `crypt('YourStrongAdminPass!', gen_salt('bf', 12))`).
3. Enable Supabase automated backups in Dashboard → Database → Backups.

---

## 3. Step 2 — Generate Production RSA & AES Keys

Run these commands locally (OpenSSL / Git Bash) to generate required production keys:
```bash
# 1. Generate RS256 RSA-2048 keypair
openssl genpkey -algorithm RSA -out private_key.pem -pkeyopt rsa_keygen_bits:2048
openssl rsa -pubout -in private_key.pem -out public_key.pem

# 2. Generate 32-byte Base64 AES key for Admin MFA secret encryption
openssl rand -base64 32
```
*(Delete `private_key.pem` and `public_key.pem` from your local folder after pasting their contents into Render environment variables—never commit keys to GitHub.)*

---

## 4. Step 3 — Push Code to GitHub

```bash
git init
git add .
git commit -m "Security-first Online Voting System"
git branch -M main
git remote add origin https://github.com/<your-username>/<your-repo>.git
git push -u origin main
```
*(Verify `.env` is NOT tracked because `.gitignore` excludes `.env`.)*

---

## 5. Step 4 — Deploy Both Services at Once via Render Blueprint (`render.yaml`)

1. Sign in to [Render Dashboard](https://dashboard.render.com) → click **New +** → **Blueprint**.
2. Connect your GitHub repository. Render automatically detects `render.yaml` (`campusvote-api` + `campusvote-web`).
3. Fill in the prompted environment variables:

### `campusvote-api` (Backend Docker Web Service)
- `DB_URL`: `jdbc:postgresql://aws-1-ap-northeast-1.pooler.supabase.com:5432/postgres?sslmode=require`
- `DB_USERNAME`: `voting_app_user.kitzjmcddoshhkvarjhq` *(least-privilege role)*
- `DB_PASSWORD`: `<your-voting_app_user-password>`
- `JWT_PRIVATE_KEY_PEM`: contents of `private_key.pem`
- `JWT_PUBLIC_KEY_PEM`: contents of `public_key.pem`
- `MFA_ENCRYPTION_KEY_BASE64`: output of `openssl rand -base64 32`
- `CORS_ALLOWED_ORIGINS`: `https://<your-campusvote-web-url>.onrender.com` *(update after Render assigns the static site URL)*

### `campusvote-web` (Frontend Static Site)
- `VITE_API_BASE_URL`: `https://<your-campusvote-api-url>.onrender.com`

4. Click **Apply** to deploy both services together.
5. Once both URLs are assigned, double-check that:
   - `campusvote-api` → `CORS_ALLOWED_ORIGINS` matches the exact `https://...onrender.com` URL of `campusvote-web` (no trailing slash).
   - `campusvote-web` → `VITE_API_BASE_URL` matches the exact `https://...onrender.com` URL of `campusvote-api` (trigger a manual redeploy of `campusvote-web` if you add `VITE_API_BASE_URL` after the first build, since Vite embeds `VITE_*` variables at build time).

---

## 6. Alternative: Manual Service Creation (Without Blueprint)
If you prefer creating services one by one instead of Blueprint:
1. **Backend:** Render Dashboard → **New +** → **Web Service** → select repo → **Root Directory:** `backend` → **Environment:** `Docker` → **Health Check Path:** `/api/health` → add the `campusvote-api` env vars above.
2. **Frontend:** Render Dashboard → **New +** → **Static Site** → select repo → **Root Directory:** `frontend` → **Build Command:** `npm ci && npm run build` → **Publish Directory:** `dist` → add **Rewrite Rule** `/* → /index.html` → add `VITE_API_BASE_URL`.
