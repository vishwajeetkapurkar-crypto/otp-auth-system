# Email OTP Authentication System (React + Spring Boot + MySQL)

Authentication module where users sign up with **Email + Password + Confirm Password**, verify their email via a 6-digit OTP, and sign in directly with **Email + Password**. After authentication, users are redirected to `/home` — a clean placeholder page ready for the rest of the application team to build on.

---

## Flow

- **Sign Up (`/signup`):** Enter email, set password & confirm password → 6-digit OTP emailed → verify OTP → account created in MySQL → redirected to `/home`.
- **Sign In (`/login`):** Enter email & password → JWT issued immediately (no OTP step on sign in) → redirected to `/home`.
- **App Handoff (`/home`):** Protected placeholder page ([HomePage.tsx](frontend/src/pages/HomePage.tsx)) where another teammate can mount the main app.

---

## Security Highlights

- **No unverified junk rows:** Pending sign-ups live in `otp_challenges` with a **BCrypt(12)** password hash and an **HMAC-SHA256** OTP hash bound to `email + otp`. Users are inserted into `users` only after successful OTP verification.
- **Single-use & race-safe verification:** Uses `@Lock(LockModeType.PESSIMISTIC_WRITE)` inside `@Transactional(noRollbackFor = AuthException.class)` so concurrent requests cannot replay an OTP and failed attempts always persist.
- **Abuse controls:** 6-digit `SecureRandom` OTP, 5-minute expiry, max 5 attempts per code, 60s resend cooldown, max 3 resends per challenge, hourly rate limits per email and IP, and hourly scheduled cleanup.
- **After-commit async dispatch:** OTP emails are sent only *after* the DB transaction commits.
- **Auto-loaded `.env`:** Spring Boot loads the gitignored root `.env` file via `spring.config.import` (no hardcoded secrets).

---

## Project Structure

```text
otp-auth-system/
├── docker-compose.yml        # Local MySQL 8.4 container
├── .env.example              # Environment variable template
├── .gitignore                # Excludes .env, node_modules, target, dist, IDEs
├── backend/                  # Spring Boot 3.5 + JPA + Flyway + Security + JJWT
└── frontend/                 # React 19 + Vite + TypeScript
```

---

## Quick Start

### 1. Create `.env`
Copy `.env.example` to `.env` (do **not** wrap values in quotes) and fill in your MySQL password and Gmail App Password:
```powershell
Copy-Item .env.example .env
```

### 2. Start MySQL
Either use an existing local MySQL 8+ instance with database `otp_auth`, or run Docker:
```powershell
docker compose up -d
```
Flyway automatically applies `V1__init.sql` on backend startup.

### 3. Start the Backend
From `backend/`:
```powershell
mvn spring-boot:run
```
*(API runs on `http://localhost:8080`. Set `EMAIL_PROVIDER=console` in `.env` to log OTPs locally, or `EMAIL_PROVIDER=smtp` to send real Gmail emails.)*

### 4. Start the Frontend
From `frontend/`:
```powershell
npm install
npm run dev
```
Open `http://localhost:5173`. Vite proxies `/api/*` requests to `http://localhost:8080`.

---

## REST API Endpoints

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/health` | Public | Health check |
| `POST` | `/api/auth/signup/request-otp` | Public | Validates email, password & confirmPassword; stores hashed OTP; sends email |
| `POST` | `/api/auth/signup/resend-otp` | Public | Rotates & resends OTP after cooldown (max 3 resends) |
| `POST` | `/api/auth/signup/verify-otp` | Public | Verifies OTP atomically, creates verified user, returns JWT |
| `POST` | `/api/auth/login` | Public | Signs in directly with verified email + password, returns JWT |
| `GET` | `/api/auth/me` | Bearer JWT | Returns authenticated user profile |

---

## Testing

```powershell
# Backend (unit + integration tests using H2 in MySQL mode)
cd backend
mvn clean test

# Frontend typecheck & production build
cd frontend
npm run build
```
