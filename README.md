# Smart Health Companion (SHC)

**Final Year Engineering Project**
* **Institution:** G. Pulla Reddy Engineering College (Autonomous), Kurnool
* **Department:** Department of Computer Science & Engineering | B.Tech VII Semester
* **Batch:** CSE-C13 | AY 2026–27
* **Project Guide:** Sri K. Bala Chowdappa, Assistant Professor
* **Team Members:**
  * Kadirisani Sai Charanya (239X1A0533)
  * Shaik Shanawaz (239X1A05P2)
  * Boddu Akhil Sai Gowd (239X1A05Q7)

> **Medical Safety Notice:** Smart Health Companion is an academic, informational application. It is **not** a certified medical device, does not diagnose patients, and its medication safety rules are a limited educational subset rather than a comprehensive drug-interaction database. Always consult a qualified prescriber or pharmacist.

---

## 1. Project Overview & Architecture

```
                     [ React 18 + Vite Frontend ]
             (Port 3000 — Light/Dark Theme, Responsive UI)
                                 |
          REST APIs / Stateless JWT Bearer + X-Timezone Header
                                 v
                  [ Spring Boot 3.3.4 / Java 17 Backend ]
                            (Port 8080)
     +---------------------------+---------------------------+
     |                           |                           |
[JPA / Hibernate]       [Domain Services]          [RAG & Document Pipeline]
     |                   - MedicationSafetyService  - DocumentProcessingService
     v                   - AdherenceService         - EmbeddingService (lexical|ollama|openai)
[MySQL / MariaDB]        - CaregiverAlertService    - LlmService (none|ollama|openai)
  (All private rows        (Audit-logged simulator) - Strict owner-scoped chunk retrieval
   strictly owner-scoped)                           - Citation tag verification
```

---

## 2. Feature Status Table

| Feature | Status | Details & Limitations |
|---|---|---|
| Registration, Login, BCrypt(12), Stateless JWT | **Verified** | Requires `APP_JWT_SECRET` (≥32 bytes) at startup. Passwords hashed with BCrypt strength 12. Min 8-char password. |
| Cross-User Ownership Isolation (IDOR Protection) | **Verified** | All medications, dose logs, appointments, records, documents, RAG chunks, chat sessions, vitals, profile, and caregiver endpoints are owner-scoped. Proven via `SecurityAndIsolationIntegrationTest`. |
| Medication Management (Add/Edit/Delete) | **Verified** | Server-side validation, expiry format checking, edit & delete confirmation UI. |
| In-App Reminders & 7-Day Adherence | **Verified (In-App Only)** | Timezone-aware (`X-Timezone` / `app.timezone`), excludes `As needed` (PRN) from scheduled denominator, DB unique constraint prevents duplicate dose logs, 7-day history chart. **Does not** send OS push/SMS/email reminders. |
| Rule-Based Medication Safety Checker | **Verified (Advisory Subset)** | Separated into `MedicationSafetyService` with rule IDs, sources, and next-step recommendations. Covers penicillin/sulfa/NSAID allergy subset, 4 DDI pairs, 5 condition precautions, duplicates/conflicting dosages, expiry/invalid dates, missing fields. **Not** a complete RxNorm/DrugBank database. |
| Medical Document Upload & Extractive Summarization | **Verified** | Supports text-based `.pdf`, `.docx` (safe zip/XXE limits), `.txt`, `.md`. Rejects encrypted/corrupt/binary/unsupported/oversized files and detects image-only PDFs needing OCR. Summarizes actual findings, units, dates, abnormal flags, and recommendations. |
| Full-Content Medical Record Search | **Verified** | Searches `title`, `summary`, `documentType`, and `rawContent` strictly scoped to the authenticated user, with matched snippet + intent classification. |
| RAG Medical Information Assistant | **Verified (Configurable)** | Supports local **Ollama** or **OpenAI-compatible** embeddings & LLMs. Defaults to honest offline fallbacks (`lexical_fallback` + `extractive_fallback`) when external models are not configured — never fabricates LLM prose or claims to be hallucination-free. |
| Appointments & Vitals Tracking | **Verified** | Full create/list/delete scoped to user with notes and unit hints. |
| Caregiver Alerts | **Simulated (Default)** | Consent checkbox enforced, deduplication cooldown enforced, audit log persisted (`caregiver_alert_logs`). Default `console-simulator` logs locally and reports `SIMULATED` — **no real SMS or email is sent**. |
| OCR for Scanned PDFs | **Planned** | Scanned/image-only PDFs are detected and rejected cleanly with a clear message. |
| Real Caregiver Email/SMS Provider | **Planned** | Abstraction (`CaregiverNotificationProvider`) is ready for an SMTP/Twilio adapter. |

---

## 3. Prerequisites & Software Versions

* **Java:** 17+
* **Maven:** 3.9+
* **Node.js:** 18+ (tested with Node 24) & npm
* **Database:** MySQL 8+ or MariaDB 10.11+ / 13.x (tests use isolated in-memory H2)
* **Optional:** [Ollama](https://ollama.com/) for local semantic embeddings (`nomic-embed-text`) and local LLM synthesis (`llama3.2`)

---

## 4. Environment Variables

Copy `.env.example` to `.env` (never commit `.env`!) or export variables in your shell. Key variables:

| Variable | Required | Default | Purpose |
|---|---|---|---|
| `APP_JWT_SECRET` | **Yes** | *(empty — refuses to start)* | Signing key for HS256 JWTs (≥32 bytes Base64 or ASCII). |
| `APP_JWT_EXPIRATION_MS` | No | `86400000` | Token TTL in ms (24 hours). |
| `APP_TIMEZONE` | No | `UTC` | Default timezone for reminders & adherence (UI sends `X-Timezone`). |
| `APP_CORS_ALLOWED_ORIGINS` | No | `http://localhost:3000,http://localhost:5173,http://127.0.0.1:5173` | Comma-separated allowed browser origins. |
| `DB_URL` | No | `jdbc:mysql://127.0.0.1:3306/docusphere_db?...` | JDBC connection URL. |
| `DB_USERNAME` / `DB_PASSWORD` | No | `root` / *(empty)* | Database credentials. Use a dedicated least-privilege DB user outside local dev. |
| `JPA_SHOW_SQL` | No | `false` | Keep `false` outside debugging to avoid SQL leakage in logs. |
| `MAX_UPLOAD_SIZE` / `MAX_UPLOAD_BYTES` | No | `10MB` / `10485760` | Upload size cap. |
| `RAG_EMBEDDING_PROVIDER` | No | `lexical` | `lexical` (offline fallback), `ollama`, or `openai`. |
| `RAG_EMBEDDING_BASE_URL` / `MODEL` / `API_KEY` | No | `http://localhost:11434` / `nomic-embed-text` / *(empty)* | Embedding provider config. |
| `RAG_LLM_PROVIDER` | No | `none` | `none` (extractive fallback), `ollama`, or `openai`. |
| `RAG_LLM_BASE_URL` / `MODEL` / `API_KEY` | No | `http://localhost:11434` / `llama3.2` / *(empty)* | LLM provider config. |
| `RAG_MIN_SCORE` | No | `0.18` | Minimum retrieval relevance threshold. |
| `CAREGIVER_NOTIFICATION_PROVIDER` | No | `console` | `console` (simulated) or `disabled`. |
| `CAREGIVER_ALERT_COOLDOWN_MINUTES` | No | `30` | Duplicate alert suppression window. |

Frontend optional variable (`frontend/.env.example`):
* `VITE_API_URL` (default `/api` — proxied to `http://localhost:8080` by Vite dev server).

---

## 5. Database Setup

Start MySQL or MariaDB, then run `backend/src/main/resources/schema.sql` to create the schema, tables, foreign keys, unique constraints, and indexes (including `documents`, `document_chunks`, `caregiver_alert_logs`, and `uk_dose_log_med_date_idx` on `dose_logs`).

```sql
SOURCE backend/src/main/resources/schema.sql;
```

Automated tests never touch MySQL/MariaDB; they run against an isolated in-memory H2 database (`application-test.properties`).

---

## 6. Startup Instructions (Clean Machine)

### Generate a JWT Secret (Required)
* **PowerShell:**
  ```powershell
  $env:APP_JWT_SECRET = [Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Minimum 0 -Maximum 256 }))
  ```
* **Linux / macOS:**
  ```bash
  export APP_JWT_SECRET=$(openssl rand -base64 48)
  ```

### Backend (Port 8080)
```bash
cd backend
mvn spring-boot:run
```

### Frontend (Port 3000)
```bash
cd frontend
npm ci
npm run dev
```

* Frontend: `http://localhost:3000`
* Backend health check: `http://localhost:8080/api/health`
* On Windows, you can also run `start_all.bat` after setting `APP_JWT_SECRET`.

### Running Without External AI Services (Default)
The application works completely offline with zero paid API keys. When `RAG_EMBEDDING_PROVIDER=lexical` and `RAG_LLM_PROVIDER=none`, the RAG assistant displays honest badges (`lexical_fallback` / `extractive_fallback`) and returns retrieved source excerpts directly rather than fabricated answers.

### Enabling Local Ollama (Optional Semantic Embeddings + LLM)
```bash
ollama pull nomic-embed-text
ollama pull llama3.2
export RAG_EMBEDDING_PROVIDER=ollama
export RAG_EMBEDDING_MODEL=nomic-embed-text
export RAG_LLM_PROVIDER=ollama
export RAG_LLM_MODEL=llama3.2
```

---

## 7. Honest Description of the RAG Pipeline

The original project claimed "384-dimensional semantic embeddings" and "hallucination-free RAG," while actually using `Math.abs(token.hashCode()) % 384` and concatenating the top chunk without calling any LLM.

The repaired pipeline:
1. Extracts text safely from `.pdf` (page-by-page), `.docx`, `.txt`, and `.md` with magic-byte, size, encrypted-PDF, and scanned-PDF checks.
2. Normalizes text while preserving medical terms, units, dates, and reference ranges, then splits into overlapping sentence/paragraph-aware chunks with page numbers.
3. Generates embeddings via **Ollama**, an **OpenAI-compatible endpoint**, or an explicitly labeled **offline lexical fallback** (stemmed tokens + bigrams + safe non-negative signed hashing + exact-token overlap guard to prevent hash-collision false positives).
4. Strictly scopes all retrieval to the authenticated user's uploaded documents (plus built-in educational entries for `/api/ai/ask`).
5. Constructs a bounded context window and either calls the configured LLM (with inline `[Source N]` verification that strips unverified source tags) or returns an honest **extractive evidence fallback**.
6. Returns `insufficientEvidence: true` when no passage meets the relevance threshold.

**Limitations:** No RAG system is hallucination-free. When running in `lexical_fallback` mode, synonym matching (e.g., "renal" vs "kidney") is weaker than neural semantic embeddings.

---

## 8. REST API Summary

| Method & Path | Auth | Purpose |
|---|---|---|
| `GET /api/health` | Public | Backend health & active RAG provider mode |
| `POST /api/auth/register` | Public | Register account (min 8-char password), returns JWT (`201`) |
| `POST /api/auth/login` | Public | Login with username or email, returns JWT |
| `GET /api/auth/me` | JWT | Current user profile (never exposes password) |
| `GET/POST /api/profile` | JWT | Get / update patient profile (age/height/weight/URL validated) |
| `GET/POST /api/medications` | JWT | List / create medication |
| `PUT/DELETE /api/medications/{id}` | JWT | Update / delete owned medication |
| `POST /api/medications/{id}/toggle-dose` | JWT | Toggle taken/undone dose log (`X-Timezone` aware) |
| `GET /api/reminders/today` | JWT | Today's schedule, missed doses, separate PRN list |
| `GET /api/reminders/history?days=7` | JWT | 7-day (up to 31-day) adherence breakdown |
| `GET /api/safety/alerts` | JWT | List of advisory safety alerts |
| `GET /api/safety/report` | JWT | Alerts + disclaimer + knowledge-source metadata |
| `POST /api/ai/ask` | JWT | Medical Q&A across educational corpus + user's documents |
| `POST /api/documents/upload` | JWT | Upload & index private PDF/DOCX/TXT/MD |
| `GET /api/documents` | JWT | List authenticated user's documents |
| `DELETE /api/documents/{id}` | JWT | Delete owned document and its vector chunks |
| `GET /api/rag/status` | JWT | Active embedding & LLM provider status |
| `POST /api/rag/query` | JWT | Query user's documents (optional `documentId`, `sessionId`, `topK`) |
| `GET /api/rag/sessions` | JWT | List user's chat sessions |
| `GET/DELETE /api/rag/sessions/{id}[/messages]` | JWT | Read messages (valid JSON citations) / delete owned session |
| `GET/POST/DELETE /api/appointments[/{id}]` | JWT | Manage owned appointments |
| `GET/POST/DELETE /api/records[/{id}]` | JWT | Manage records with extractive summary |
| `POST /api/records/upload` | JWT | Upload PDF/DOCX/TXT/MD, summarize, optionally index for RAG |
| `GET /api/records/search?q=...` | JWT | Full-content search + snippet + intent classification |
| `GET/POST/DELETE /api/vitals[/{id}]` | JWT | Manage owned vital signs |
| `GET/POST /api/caregiver` | JWT | Manage caregiver contact & consent flag |
| `POST /api/caregiver/test-alert` | JWT | Trigger simulated caregiver alert (consent + dedup enforced) |
| `GET /api/caregiver/alerts` | JWT | Persisted caregiver alert delivery audit log |

---

## 9. Testing, RAG Evaluation & Build Verification

### Backend Tests (Isolated H2 Database)
```bash
cd backend
mvn test
```
Verified test run (2026-12-26): **27 tests run, 0 failures, 0 errors, 0 skipped.**
* `MedicationSafetyServiceTest`: 11 passed
* `DocumentProcessingServiceTest`: 6 passed
* `SecurityAndIsolationIntegrationTest`: 4 passed
* `AdherenceServiceTest`: 3 passed
* `RagEvaluationTest`: 2 passed
* `CaregiverAlertServiceTest`: 1 passed

### Synthetic RAG Evaluation (`backend/src/test/resources/rag_eval_dataset.json`)
Measured offline in `lexical_fallback` mode over 6 synthetic medical entries, 8 in-scope queries, and 3 out-of-scope queries:
* **Hit@1:** `1.000` (8/8)
* **Hit@3:** `1.000` (8/8)
* **MRR:** `1.000`
* **Citation Validity:** `1.000`
* **Out-of-Scope Refusal Rate:** `1.000` (3/3)
* **Avg Latency:** `4.73 ms`

*Evaluation Limitation:* This is a very small synthetic dataset designed to verify retrieval ranking, citation integrity, and refusal behavior — it does **not** establish clinical or medical-grade accuracy.

### Frontend Build
```bash
cd frontend
npm ci
npm run build
```

---

## 10. Security & Privacy Notes

> **Important Git History Warning:** Earlier commits in this repository contained a hardcoded JWT signing secret in `application.properties` and hardcoded sample credentials (`student_lead` / `SecretPassword123!`) in `README.md` and `LoginPage.jsx`. Those values have been removed from the current branch, **but removing them from HEAD does not erase Git history.** Do not reuse that JWT secret or password anywhere; generate a fresh `APP_JWT_SECRET` for every environment and rotate credentials if they were ever used outside a local demo.

Additional security limitations:
* JWTs are stored in `localStorage` on the frontend for compatibility with the SPA architecture; `HttpOnly` cookies would further reduce XSS exposure in a hardened production deployment.
* Real production deployments should run behind HTTPS with a least-privilege database account and a managed secrets store.
* Rate limiting on `/api/auth/**` and `/api/rag/**` is recommended before exposing the server to the public internet.

---

## 11. Troubleshooting

* **Backend exits with `APP_JWT_SECRET must be configured`:** Set `APP_JWT_SECRET` (at least 32 bytes) in your environment before running `mvn spring-boot:run`.
* **MySQL connection refused:** Confirm MySQL/MariaDB is listening on `127.0.0.1:3306` and verify `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`.
* **Frontend gets `401` after restart:** The JWT signing key changed or the token expired; sign in again.
* **Uploaded PDF rejected mentioning OCR:** The PDF contains scanned images without extractable text. Use a text-based PDF or paste the text directly in the Records tab.

---

## 12. Final-Year Project Demo Workflow

1. Set `APP_JWT_SECRET`, start MySQL, backend (`8080`), and frontend (`3000`).
2. Register two separate patient accounts (e.g., `demo_alice` and `demo_bob`) to demonstrate strict data isolation.
3. As Alice, set allergies (`Penicillin`) and conditions (`Hypertension`) in **Profile**.
4. Add `Amoxicillin`, `Warfarin`, `Aspirin`, `Ibuprofen`, and an `As needed` pain reliever in **Medications**; inspect **Safety Alerts** (rules, severity, basis, next steps, disclaimer).
5. Open **Reminders** to mark doses taken/undone, observe `As needed` separation, missed-dose badges, and the 7-day adherence chart.
6. Upload a synthetic text-based lab report in **Records** (with "index privately for Ask AI" checked), view the extracted summary, and search for a value inside the report body.
7. Ask a medication question and an unrelated out-of-scope question in **Ask AI** to show citations, mode badges, and honest insufficient-evidence refusal.
8. Save a caregiver contact with consent enabled in **Caregiver Alerts**, trigger a simulated alert, and inspect the `SIMULATED` audit log row.
9. Switch to Bob's account and confirm Alice's records, medications, and documents are completely invisible.
