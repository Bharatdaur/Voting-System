# Phase 10: Postman & API Verification Guide

## 1. Prerequisites for Postman
Because authentication uses **`HttpOnly` cookies + CSRF (`XSRF-TOKEN`)**, enable Postman's built-in **Cookie Jar** (enabled by default).

### Step A: Initialize CSRF Token
1. `GET http://localhost:8080/api/auth/csrf`
2. Copy the `token` field from the JSON response (`{ "token": "..." }`).
3. In subsequent `POST`, `PUT`, `PATCH`, `DELETE` requests, add header:
   - `X-XSRF-TOKEN: <token>`

### Step B: Admin Login & Multi-Poll Creation
1. `POST http://localhost:8080/api/auth/login`
   ```json
   { "email": "admin@acropolis.edu.in", "password": "Admin@2026!" }
   ```
   *(Postman automatically saves `access_token` and `refresh_token` `HttpOnly` cookies.)*
2. `POST http://localhost:8080/api/admin/contestants` → Create 2+ contestants.
3. `POST http://localhost:8080/api/admin/polls` → Create a poll (`DRAFT`).
4. `POST http://localhost:8080/api/admin/polls/{pollId}/contestants` → Assign contestants.
5. `PATCH http://localhost:8080/api/admin/polls/{pollId}/open` → Transition to `OPEN`.

### Step C: Voter Registration, Voting & Duplicate Prevention
1. `POST http://localhost:8080/api/auth/register`
   ```json
   {
     "fullName": "Ayush Gour",
     "email": "ayush.gour@acropolis.edu.in",
     "enrollmentNumber": "0827CS241051",
     "password": "Voter@2026!"
   }
   ```
2. `POST http://localhost:8080/api/auth/login` with voter credentials.
3. `POST http://localhost:8080/api/voter/polls/{pollId}/vote`
   ```json
   { "contestantId": "<CONTESTANT_UUID>" }
   ```
   - First request → `201 Created`
   - Second request (same voter, same poll) → `409 Conflict` (`"You have already voted in this poll."`)
4. Try `GET http://localhost:8080/api/admin/dashboard` as voter → `403 Forbidden`.

### Step D: Results & Report Export (Admin)
1. Re-login as Admin.
2. `GET http://localhost:8080/api/admin/polls/{pollId}/results` → Verify `COUNT`/`GROUP BY` rankings and ties.
3. `GET http://localhost:8080/api/admin/polls/{pollId}/results/export?format=csv` or `format=pdf`.
4. `GET http://localhost:8080/api/admin/audit-logs` → Confirm security events without passwords, tokens, or ballot choices.
