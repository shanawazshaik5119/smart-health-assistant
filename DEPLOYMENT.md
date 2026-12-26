# Cloud Deployment Guide — Smart Health Companion (SHC)

This guide publishes the **React frontend**, **Spring Boot 17 backend**, and **cloud database** (storing all user logins, profiles, medications, dose logs, appointments, records, documents, RAG chunks, and caregiver alert logs).

> **Privacy Reminder:** Use **synthetic/demo accounts only** on free/student hosting plans. Never upload real patient medical records without proper security, encryption, backups, and regulatory compliance.

---

## Option 1: One-Click All-in-One on Render (Recommended — Free Tier)

Uses [render.yaml](render.yaml) to create:
1. **`shc-db`** — Managed PostgreSQL cloud database
2. **`shc-backend`** — Spring Boot backend via `backend/Dockerfile` (`SPRING_PROFILES_ACTIVE=postgres`, auto-generated strong `APP_JWT_SECRET`)
3. **`shc-frontend`** — React/Vite static website

### Steps
1. Merge the `audit/security-rag-improvements` branch into `main` on GitHub (or select that branch when deploying).
2. Sign in to [https://dashboard.render.com](https://dashboard.render.com) with your GitHub account.
3. Click **New + → Blueprint**.
4. Select `shanawazshaik5119/smart-health-assistant` (branch `audit/security-rag-improvements` or `main` after merging).
5. Click **Apply**. Render automatically creates the cloud database, generates a secure `APP_JWT_SECRET`, runs `schema-postgres.sql` on startup, and deploys both backend and frontend.
6. After the first deploy finishes, copy the actual URLs shown in Render:
   * On **`shc-backend` → Environment**, set `APP_CORS_ALLOWED_ORIGINS` to your exact frontend URL (e.g. `https://shc-frontend-xxxx.onrender.com`).
   * On **`shc-frontend` → Environment**, set `VITE_API_URL` to your exact backend URL + `/api` (e.g. `https://shc-backend-xxxx.onrender.com/api`), then click **Manual Deploy → Clear build cache & deploy** so Vite bakes in the URL.
7. Verify `https://<your-backend>/api/health` returns `{"status":"UP",...}` and open your frontend URL to register a user!

> *Free-tier note:* Render free web services sleep after inactivity (first request takes ~30–60s to wake up), and free Render Postgres databases expire after 30 days unless upgraded or backed up (consider **Supabase** or **Neon** below for a longer-lived free database).

---

## Option 2: Vercel (Frontend) + Render (Backend) + Supabase (Cloud Postgres)

1. **Supabase Cloud DB:** Create a project at [https://supabase.com](https://supabase.com). Open **SQL Editor** and run `backend/src/main/resources/schema-postgres.sql`. Copy your connection pooler / direct JDBC host, port, db name (`postgres`), user, and password from **Project Settings → Database**.
2. **Render Backend:** Create a **Web Service** from `backend/` using Docker (`./Dockerfile`), set:
   * `SPRING_PROFILES_ACTIVE=postgres`
   * `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `DB_SSLMODE=require`
   * `APP_JWT_SECRET` (generate 48 random bytes)
   * `APP_CORS_ALLOWED_ORIGINS=https://<your-vercel-app>.vercel.app`
3. **Vercel Frontend:** Import the repo on [https://vercel.com](https://vercel.com), set **Root Directory** to `frontend` (`vercel.json` is already included for SPA routes), add env var `VITE_API_URL=https://<your-render-backend>.onrender.com/api`, and deploy.

---

## Option 3: Railway (All-in-One with Native MySQL)

1. Create a project at [https://railway.app](https://railway.app).
2. Add **MySQL** service, then run `backend/src/main/resources/schema.sql`.
3. Add the **Backend** service from GitHub (`Root Directory: backend`, uses `Dockerfile`), and set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `APP_JWT_SECRET`, and `APP_CORS_ALLOWED_ORIGINS`.
4. Add the **Frontend** service (or deploy `frontend/` to Vercel) with `VITE_API_URL=https://<backend-domain>/api`.

---

## Post-Deploy Smoke Test Checklist
1. `GET https://<backend>/api/health` → `200 OK` with `"status": "UP"`.
2. Open frontend `/register`, create a synthetic account (`demo_user`).
3. Refresh the page and sign out/sign back in → confirms login persists in the cloud database.
4. Add a medication, mark a dose taken, reload page → confirms data persists in the cloud database.
5. Check **Ask AI** and **Caregiver Alerts** → confirm honest fallback/simulation badges display.
