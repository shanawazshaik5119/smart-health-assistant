# AI Based Smart Health Companion (SHC)

**Final Year Engineering Project**
* **Institution:** G. Pulla Reddy Engineering College (Autonomous), Kurnool
* **Department:** Department of Computer Science & Engineering | B.Tech VII Semester
* **Batch:** CSE-C13 | AY 2026–27
* **Project Guide:** Sri K. Bala Chowdappa, Assistant Professor
* **Team Members:**
  * Kadirisani Sai Charanya (239X1A0533)
  * Shaik Shanawaz (239X1A05P2)
  * Boddu Akhil Sai Gowd (239X1A05Q7)

---

## 1. Project Overview

**Smart Health Companion (SHC)** is a full-stack, AI-powered healthcare information and medication-management system designed to help individuals organize medical records, understand clinical documents, manage complex medication routines, receive reminders, and prevent adverse drug events.

The system combines **React.js** for the frontend, **Spring Boot 3** for the backend REST APIs, **MySQL** for relational persistence, and **Retrieval-Augmented Generation (RAG)** backed by a **384-dimensional Vector Database** for grounded, hallucination-free medical explanations.

---

## 2. System Architecture

```
                                 [ React.js Frontend (Vite) ]
                          (Port 3000 — Light & Dark Theme Support)
                                             |
                         REST APIs / JWT Bearer Authentication
                                             v
                           [ Spring Boot 3.3.4 Backend ]
                                     (Port 8080)
                +----------------------------+----------------------------+
                |                            |                            |
       (JPA / Hibernate)            (Safety Rules Engine)        (Vector Search RAG)
                v                            v                            v
      [ MySQL 8+ Database ]      [ Medication Safety Checker ] [ 384-d Medical Vectors ]
   - users (BCrypt credentials)   - Penicillin/Amoxicillin       - Clinical guidelines
   - patient_profiles             - Warfarin + Aspirin           - Cosine similarity
   - medications                  - Ibuprofen + Hypertension     - Source citations
   - dose_logs (adherence)        - Drug expiry alerts
   - appointments & vitals        - Duplicate detection
   - medical_records & summaries
   - caregiver_contacts
```

---

## 3. Core Modules & Implemented Features

1. **Authentication & User Profile:**
   - Secure registration and login with BCrypt password encryption and stateless JWT token issuance.
   - Profile management: age, gender, blood group, height, weight, drug allergies, chronic conditions.

2. **Medication Management:**
   - Add medicines with name, dosage, frequency (Once/Twice/Three times daily, As needed), time, food instructions, and expiry dates.
   - Automatic expiry tracking with advance warning notifications.

3. **Smart Reminders & Adherence Tracking:**
   - Daily medication checklist with one-click "Mark Taken" / "Undo".
   - Real-time calculation of today's compliance percentage and historical 7-day adherence visualizer.

4. **Rule-Based Medication Safety Engine:**
   - Detects severe allergy conflicts (e.g. flagging *Amoxicillin* when the patient has a recorded *Penicillin* allergy).
   - Flags dangerous drug-drug interactions (e.g. *Warfarin* + *Aspirin* dual anticoagulant risk).
   - Identifies disease contraindications (e.g. *Ibuprofen* causing fluid retention in patients with *Hypertension*).
   - Identifies duplicate drug entries.

5. **AI Medical Chatbot (RAG + Vector Database):**
   - Natural language question answering for medicine uses, side effects, and precautions.
   - Vector space cosine similarity search retrieving top medical context with verifiable source citations and match scores.

6. **Medical Document Summarization & Record Search:**
   - Upload clinical documents, lab reports, and doctor notes.
   - Automated NLP summarization condensing reports into clear review notes.
   - Natural language search with intent classification (`SEARCH_LAB_RESULT`, `SEARCH_PRESCRIPTION`, `SEARCH_VISIT_NOTE`, `GENERAL_SEARCH`).

7. **Doctor Appointment Management:**
   - Schedule upcoming appointments with doctor name, date, time, and clinical notes.

8. **Health Monitoring (Vitals):**
   - Log and track vital metrics: Blood Pressure, Blood Glucose, Weight, and Heart Rate.

9. **Caregiver Support & Emergency Notifications:**
   - Store primary guardian / caregiver contact details.
   - Simulated alert dispatcher for repeated missed doses or severe safety warnings.

---

## 4. Technology Stack

| Layer | Component | Details |
|---|---|---|
| **Frontend** | React 18, Vite | React Router DOM 6, Axios, Lucide Icons, Dark/Light Themes |
| **Backend** | Spring Boot 3.3.4, Java 17 | Spring Security 6, Spring Data JPA, Hibernate 6, JJWT |
| **Database** | MySQL / MariaDB Server 13.0 | Relational database (`docusphere_db`) on port 3306 |
| **AI / RAG** | Vector Space Model | 384-dimensional normalized vector embeddings & Cosine similarity |
| **NLP** | Document Summarization & Intent Classifier | Clinical document summarizer and query intent parser |

---

## 5. Live URLs & Credentials

* **Frontend Application:** [http://localhost:3000](http://localhost:3000)
* **Backend Health Check:** [http://localhost:8080/api/health](http://localhost:8080/api/health)
* **Database Host:** `127.0.0.1:3306` (Database: `docusphere_db`)

### 🔑 Test User Credentials
* **Username:** `student_lead`
* **Password:** `SecretPassword123!`
*(You can also click "Register here" on the login screen to register any new patient account)*

---

## 6. One-Click Startup (Windows)

Double-click `start_all.bat` in the project root directory. It automatically starts:
1. MySQL Server (`mysqld.exe`) on port 3306
2. Spring Boot Backend on port 8080
3. React Frontend on port 3000
