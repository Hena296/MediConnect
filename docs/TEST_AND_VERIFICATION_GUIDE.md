# MediConnect local test and verification guide

> This guide verifies the features present in this source snapshot. It does not verify email/SMS OTP, authenticator MFA, bills vault, or UPI payments; those features are not yet implemented.

## 1. Backup first

In PowerShell:

```powershell
cd C:\Users\kanth\Downloads
Copy-Item .\MediConnect_Final .\MediConnect_Final_BACKUP -Recurse
```

Back up MySQL separately before running schema updates:

```powershell
mysqldump -u root -p health_records_db > health_records_db_backup.sql
```

## 2. Check tools

```powershell
java -version
mvn -version
node --version
npm --version
mysql --version
```

Expected: Java 17+ (your Java 21 is suitable), Maven 3.8+, Node 18+, npm, and MySQL 8+.

## 3. Configure backend environment

Open PowerShell in the project root. Use the DB username/password you created for the local database. Do not commit credentials.

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/health_records_db?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true"
$env:DB_USERNAME = "mediconnect_user"
$secure = Read-Host "Enter MySQL password" -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new("", $secure).Password

$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
$env:CORS_ALLOWED_ORIGINS = "http://localhost:5173"
$env:DDL_AUTO = "update"
$env:FLYWAY_ENABLED = "false"
```

Optional chatbot key:

```powershell
$env:CHATBOT_API_KEY = Read-Host "Gemini API key (press Enter to skip)"
```

Email SMTP is configured in `application.properties`, but account verification OTP is not implemented in this snapshot. Never paste Gmail passwords or API keys into source code or chat.

## 4. Backend automated tests

From project root:

```powershell
mvn clean test
```

Expected: `BUILD SUCCESS` and all test classes pass. Current test classes:

- `MedicalRecordServiceAuthorizationTest`
- `AuthenticationServiceRegistrationTest`
- `FileStorageServiceTest`
- `ChatbotServiceAuthorizationTest`
- `LabReportServiceAuthorizationTest`
- `PrescriptionServiceAuthorizationTest`
- `AppointmentServiceAuthorizationTest`

If a test fails, copy the first failure and full stack trace. Do not skip or delete failing tests to get a green build.

## 5. Start backend

```powershell
mvn spring-boot:run
```

Wait for the Spring Boot started message. Keep this terminal open. Confirm MySQL connection succeeds and there are no unresolved placeholders such as `JWT_SECRET`.

## 6. Frontend automated build

Open a second PowerShell window:

```powershell
cd C:\Users\kanth\Downloads\MediConnect_Final\frontend
npm ci
npm run build
```

Expected: TypeScript completes and Vite reports a successful production build. If `npm ci` fails due network, retry when internet is stable. Do not use a partially populated `node_modules` folder; remove it and retry `npm ci`.

## 7. Start frontend

```powershell
npm run dev
```

Open the local URL Vite prints (normally `http://localhost:5173`).

## 8. Functional verification with synthetic data only

Create separate test accounts and use fake names/records:

1. Register a patient; log in; refresh the page and verify session behavior.
2. Verify patient cannot access another patient's medical records, lab reports, prescriptions, or appointments by changing record IDs in requests.
3. Promote a disposable local test account to admin only by following `docs/RBAC_MATRIX.md`; never make a public registration flow create admins.
4. As admin, create a doctor account. Log in as doctor in a separate browser profile.
5. Verify doctor sees only assigned patients and cannot access another doctor's patient data.
6. Verify admin-only user management endpoints reject patient and doctor tokens.
7. Create an appointment as patient; approve/reject as the assigned doctor; verify status transitions and notifications.
8. Try duplicate appointment start times for the same doctor; verify the current exact-start collision guard rejects duplicates.
9. Upload/download valid PDF, JPG and PNG files. Try an unsupported extension and a file larger than the configured 10 MB limit; verify rejection.
10. Verify chatbot uses only authorized appointment data and does not expose another patient's information.
11. Test disabled/deactivated account behavior if using the account deletion workflow.

## 9. Explicit negative tests

- Patient token calling `GET /api/users` must receive 403.
- Doctor token calling admin user-management endpoints must receive 403.
- Missing/invalid/expired JWT on protected endpoints must receive 401.
- Patient requesting another patient's record/file must be rejected.
- Invalid or oversized upload must be rejected.
- Patient must not be able to mark their own appointment as approved/completed.

## 10. Current release gate

Do not load real patient data or deploy publicly based on this snapshot. It still needs the requested OTP/MFA, document-vault, and payment features, plus production HTTPS, rate limiting, audit logs, tested backups/restores, secret management, and privacy/security review. `docs/FINALIZATION_CHECKLIST.md`, `docs/RBAC_MATRIX.md`, and `docs/RELEASE_RUNBOOK.md` provide additional current-state notes.
