# MediConnect final verification checklist

This is the release checklist for the current source snapshot. A source review is not the same as a successful end-to-end test.

## 1. Environment

- Java 21 (the Maven project targets Java 17 bytecode; Java 21 can run it)
- Maven 3.8+
- Node.js 18+ and npm
- MySQL 8+

## 2. Backend configuration

Open PowerShell in the project root and set credentials in that same terminal session. Do not put real values in source files or commit them.

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/health_records_db?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true"
$env:DB_USERNAME = "mediconnect_user"
$env:DB_PASSWORD = Read-Host "MySQL password"
$env:CHATBOT_API_KEY = Read-Host "Gemini API key"

$rng = New-Object System.Security.Cryptography.RNGCryptoServiceProvider
$bytes = New-Object byte[] 32
$rng.GetBytes($bytes)
$rng.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)

$env:CORS_ALLOWED_ORIGINS = "http://localhost:5173"
$env:JPA_SHOW_SQL = "false"
```

Keep the generated JWT secret stable while the application is running. If you close PowerShell and generate a new secret, previously issued JWTs will no longer validate; users must sign in again. For a persistent local setup, store secrets in a secure local environment manager or IDE run configuration, not in Git.

Gemini defaults to the Google Interactions API at `https://generativelanguage.googleapis.com/v1beta/interactions` using model `gemini-3.8-flash`. The request timeout is 60 seconds for response reads because generation can take longer than a short HTTP timeout. Optional overrides:

```powershell
$env:CHATBOT_API_URL = "https://generativelanguage.googleapis.com/v1beta/interactions"
$env:CHATBOT_API_MODEL = "gemini-3.8-flash"
```

The app sends the API key in the `x-goog-api-key` header. Never paste it into source code, logs, GitHub, or this chat.

## 3. Start the backend

```powershell
mvn clean test
mvn spring-boot:run
```

Wait for the Spring Boot startup success message. Keep this terminal open.

## 4. Start the frontend

Open a second PowerShell terminal:

```powershell
cd frontend
npm ci
npm run build
npm run dev
```

Open the Vite URL printed in the terminal, normally `http://localhost:5173`.

## 5. Functional test order

1. Register a patient account and sign in.
2. Refresh the dashboard; verify the session restores.
3. Verify the patient can see only their own clinical data.
4. Promote one local test account to administrator using the one-time instructions in `RBAC_MATRIX.md`.
5. Sign in as administrator and create a doctor account from **Users**.
6. Sign in as doctor in a separate browser profile; verify assigned-patient restrictions and clinical create/edit permissions.
7. Test appointment request, doctor approval/rejection, status transitions, exact same-start-time collision rejection, and notifications. The current collision check does not yet enforce clinic hours or duration-based overlapping slots.
8. Test file upload/download for valid PDF/JPEG/PNG files; verify invalid file types and oversized files are rejected.
9. Test chatbot with a harmless non-medical prompt such as `Write a short welcome message for a new MediConnect user.`
10. Test a medical-information query; Gemini currently handles general educational health responses. The MedlinePlus/Health.gov service is not wired into the chatbot request path in this snapshot.
11. Run the negative RBAC checks in `RBAC_MATRIX.md`.
12. Confirm that no real patient data or credentials are present in the repository.

## 6. Important release limitations

- This is a portfolio/demo application, not a certified clinical-record platform. Use synthetic patient data only.
- Gemini is an external service. Do not send identifiable patient/health information to it unless the applicable provider privacy, retention, and data-processing terms have been reviewed.
- Database schema creation currently uses Hibernate `DDL_AUTO=update`; Flyway is disabled because the included SQL files are incremental migrations, not a complete fresh-database baseline. Do not enable Flyway on a clean database until a full baseline migration is prepared.
- Before public deployment, add production HTTPS, managed secrets, backups, database least-privilege, rate limiting, audit logging, account recovery, and a reviewed privacy/security policy.
- The chatbot sends a recent session-scoped text window to Gemini with `store=false`; no Gemini-side conversation state is retained.
- Chatbot booking is intentionally not active; booking must use the authenticated appointment form until a clinic schedule/slot-duration policy and multi-turn booking workflow are implemented.
- Appointment conflict detection currently rejects duplicate active appointments at the exact same doctor/start-time. A production scheduling system still needs a clinic-hours and appointment-duration policy, plus concurrency-safe slot reservation.
