# MediConnect release runbook

Follow these steps in order. Do not skip the test and database gates.

## 0. Protect credentials and data

- This distributable intentionally excludes `.env` and local uploads.
- Rotate the Gemini API key and any database password that was present in the uploaded local `.env` file.
- Keep real credentials only in local environment variables or the deployment provider's secret manager.
- Back up the existing local MySQL database before starting the application against it.
- Use synthetic patient information only in development, screenshots, GitHub, and the deployed demo.

## 1. Restore dependencies on Windows

Open PowerShell in the project root:

```powershell
java -version
mvn -version
node --version
npm --version

mvn clean test
```

Open a second PowerShell window:

```powershell
cd frontend
npm ci
npm run build
```

Do not proceed if either test/build fails. Save the complete error output and fix that first.

## 2. Configure and run locally

In the backend PowerShell window, set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CHATBOT_API_KEY`, and `CORS_ALLOWED_ORIGINS` as documented in `README.md` / `.env.example`. Keep the same JWT secret while testing so issued tokens remain valid.

Then run:

```powershell
mvn spring-boot:run
```

In the frontend terminal:

```powershell
npm run dev
```

Verify login, patient registration, appointment request, doctor approval/rejection, status changes, notifications, records, lab reports, prescriptions, file access, and chatbot behavior.

## 3. Required appointment tests

- A patient can create an appointment only for themselves.
- A patient cannot set their own status to APPROVED or COMPLETED.
- A doctor can act only on appointments assigned to that doctor.
- An administrator can manage appointments without changing patient ownership.
- PENDING can become APPROVED or CANCELLED.
- APPROVED can become COMPLETED or CANCELLED.
- COMPLETED and CANCELLED cannot be reopened through the update endpoint.
- Past appointment creation/rescheduling is rejected.
- A second active appointment for the same doctor at the exact same start timestamp is rejected.
- A patient receives an appointment request/approval/cancellation notification as applicable.

Current limitation: collision detection checks identical start timestamps only. Before production scheduling, define clinic hours and appointment duration, implement interval-overlap checks and concurrency-safe slot reservation, and test concurrent requests.

## 4. Required chatbot tests

Use a patient account and verify:

- Asking for all four status counts returns Pending, Approved, Completed, Cancelled, and Total from the database.
- Asking for a single status returns the same count as the appointment list for that status.
- Asking `give all details` after a status question returns stored appointment details for that status.
- A patient cannot retrieve another patient's records.
- A doctor sees only their assigned appointments/patients.
- An administrator sees the system-wide appointment summary.
- Asking to book through chat does not result in a false claim; the assistant directs the user to the appointment form.
- General and educational health questions remain cautious and non-diagnostic.

## 5. Database readiness gate

The current SQL files are incremental migrations, not a complete schema baseline. Flyway is intentionally disabled and Hibernate `DDL_AUTO=update` is currently used for local development.

Before deploying a fresh production database:

1. Take a schema-only export of the verified local database (no patient rows, no credentials).
2. Compare it with all JPA entities and relationships.
3. Create and test a complete initial Flyway baseline migration on a brand-new empty database.
4. Reconcile the existing V1–V5 scripts so they are safe after the baseline and do not duplicate schema changes.
5. Test upgrading a copy of the existing database and initializing a fresh database.
6. Only then enable Flyway and use `DDL_AUTO=validate` in production.
7. Test backup restoration before loading any demo data.

Do not simply change `FLYWAY_ENABLED=true` on the current configuration. The existing migration set cannot initialize a fresh database.

## 6. GitHub release gate

From the project root:

```powershell
git status --short
git check-ignore -v .env
git status --ignored
```

Before staging:

- Confirm `.env`, `.env.local`, `.env.*.local`, `uploads/`, logs, database dumps, `target/`, `node_modules/`, and `frontend/dist/` are not tracked.
- Inspect the full Git history for previously committed credentials. If any were committed, rotate them and clean the history before pushing.
- Review screenshots and documentation for real patient data, email addresses, API keys, and local file paths.
- Update the README with final setup instructions and screenshots from synthetic data only.

Then stage and push only after all checks pass:

```powershell
git add .
git status --short
git diff --cached --check
git commit -m "Prepare MediConnect release candidate"
git push
```

## 7. Deployment order

1. Provision managed MySQL and private persistent file storage.
2. Apply the validated schema baseline and create a least-privilege database user.
3. Configure backend secrets and allowed frontend origin in the backend host.
4. Deploy the backend and verify its health/startup logs.
5. Configure the frontend `VITE_API_URL` to the deployed backend API base URL.
6. Deploy the frontend over HTTPS.
7. Test login, appointment lifecycle, chatbot, file upload/download, notifications, and data persistence after a backend restart.
8. Verify backups and restore procedure.

Do not use a temporary application filesystem for medical uploads. Do not load real patient records into the public portfolio demo.

## Release status

A successful local build/test run and live integration checks are required before calling this project deploy-ready. This runbook is a gate list, not evidence that those checks have already passed.
