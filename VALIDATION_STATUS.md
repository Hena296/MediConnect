# Validation status — MediConnect release candidate

This package is a cleaned development/release-candidate handoff. It is not a production-certified healthcare platform. Do not publish or deploy it as production-ready until all checks below pass.

## Changes in this package

- Appointment history queries remain scoped to the authenticated patient, doctor, or administrator.
- A single chatbot request asking for counts of all four statuses now returns Pending, Approved, Completed, Cancelled, and Total counts from database records.
- Appointment follow-ups such as "give all details" use the prior appointment filter and return actual stored appointment fields, not model-generated placeholders.
- Patient appointment details include the doctor name; doctor details include the patient name; administrator details include both.
- Chatbot booking requests are explicitly directed to the authenticated appointment form. The chatbot will not claim a booking was made when it did not create one.
- Appointment creation rejects past dates and duplicate active appointments with the same doctor and exact start time.
- Appointment updates validate the supported lifecycle: PENDING → APPROVED/CANCELLED; APPROVED → COMPLETED/CANCELLED; COMPLETED and CANCELLED are terminal.
- Appointment cancellation/approval through the generic update path creates a patient notification.
- Upcoming appointment retrieval excludes cancelled/completed appointments.
- Doctor patient lists are based on APPROVED and COMPLETED appointments, excluding pending/cancelled requests.
- Existing appointment form status payload behavior is preserved.
- Removed local `.env`, dependency directories, generated frontend output, and build artifacts from this distributable. Only `.env.example` files are included.

## Checks completed in this environment

- Frontend TypeScript check: `node ./node_modules/typescript/bin/tsc --noEmit` passed before cleanup.
- `pom.xml` is valid XML.
- Java source brace-balance checks are required again after the edits below; this is not a substitute for compilation.

## Checks not completed

- Maven is not available in this review environment, so `mvn clean test` and a fresh backend compile were not run.
- The Vite build could not run because the uploaded `node_modules` contains Windows-specific executables; reinstall dependencies on Windows using `npm ci`.
- No live MySQL integration, migration, or restore test was run.
- No live Gemini API request was made.
- Full patient/doctor/admin negative authorization tests remain to be run.
- Chatbot booking is not implemented as a conversational transaction. Users must book through the existing appointment form.
- Appointment conflict prevention currently detects identical doctor/start timestamps only. A clinic-hours and duration-based overlap policy is still required before production scheduling.
- Flyway remains disabled because the included migrations are incremental and do not form a complete fresh-database baseline. Do not enable Flyway against a fresh or existing database without preparing and validating a baseline migration.

## Required Windows verification

From the project root:

```powershell
mvn clean test
mvn spring-boot:run
```

In a second terminal:

```powershell
cd frontend
npm ci
npm run build
npm run dev
```

Then execute `docs/FINALIZATION_CHECKLIST.md` and `docs/RBAC_MATRIX.md` with synthetic test accounts and synthetic patient data only.

## Credential warning

The uploaded archive contained a local `.env` file. This distributable excludes it. Rotate any API key or database password that was included in that local file before using the credentials for deployment. Never commit `.env` or upload it to GitHub.
