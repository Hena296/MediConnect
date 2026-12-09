# MediConnect role-based access control

MediConnect uses three authorities: `ROLE_PATIENT`, `ROLE_DOCTOR`, and `ROLE_ADMIN`.

## Enforcement layers

1. **Backend authentication:** Spring Security requires a valid JWT for every API except patient registration, login, and the public doctor directory.
2. **Backend role checks:** Controller methods use `@PreAuthorize`; service methods also check ownership/assignment before returning or changing clinical data.
3. **Frontend route checks:** clinical create/edit routes are limited to doctors and administrators; `/users` is administrator-only. These frontend checks improve navigation but are not a security boundary by themselves.
4. **Public registration:** `AuthenticationService.register` always assigns `ROLE_PATIENT`; a role submitted by a browser is ignored.

## Role permissions

| Feature | Patient | Doctor | Administrator |
|---|---|---|---|
| Dashboard and own profile | Yes | Yes | Yes |
| Medical records | Read own | Read/manage records assigned to them | Read/manage all |
| Lab reports | Read own | Read/manage reports assigned to them | Read/manage all |
| Prescriptions | Read own | Read/manage prescriptions on their assigned records | Read/manage all |
| Appointments | Create for self; read own; cancel own | Read/manage assigned appointments; approve/reject; schedule for linked patients | Read/manage all |
| Chatbot | Own sessions only | Own sessions only | Own sessions only |
| User directory and user management | No | No | Yes |
| Public doctor directory | Yes | Yes | Yes |

The backend service layer is the final authority for record ownership and doctor assignment. A user must not gain access by changing an ID in a URL or request body.

## Create the first local administrator

Public sign-up intentionally creates patients only. For a local development database, first register the account that you want to use as the administrator, then run this one-time SQL in MySQL Workbench.

Replace the email with the email address of the account you just registered:

```sql
USE health_records_db;

UPDATE users
SET role = 'ROLE_ADMIN'
WHERE email = 'your-admin-email@example.com'
  AND role = 'ROLE_PATIENT';

SELECT id, first_name, last_name, email, role
FROM users
WHERE email = 'your-admin-email@example.com';
```

### What this SQL does

- `USE health_records_db;` selects the MediConnect database so the statements run against the correct database.
- `UPDATE users ... SET role = 'ROLE_ADMIN'` changes the role of the selected account. It does not change its password or other profile fields.
- The `WHERE` clause limits the update to the exact email and only changes a patient account; it avoids accidentally promoting every account.
- `SELECT ...` verifies the resulting role.

Use this only for your own local development database. Do not expose an endpoint that lets users promote themselves. Sign out and sign back in after the role change so the application refreshes the account state.

## Create doctor and additional accounts

After signing in as the administrator:

1. Open **Users** from the navigation.
2. Select **Add User**.
3. Enter the user's details and choose `Doctor`, `Patient`, or `Administrator`.
4. For a doctor, enter a specialization.
5. Set a temporary password of 8–72 characters and give it to the account owner securely.
6. Ask the user to sign in and change their temporary password through the approved account process.

The backend hashes passwords with the configured `PasswordEncoder`. Never store a plaintext password in the database.

## Manual authorization checks

Use separate browser profiles or private windows for each role.

- Patient A can view Patient A's records, lab reports, prescriptions, appointments, and chat sessions.
- Patient A must receive `403 Forbidden` when requesting Patient B's private record/report/prescription/session IDs.
- A doctor can view records and reports assigned to that doctor, but must be denied access to another doctor's patients and records.
- A patient must be denied when directly opening `/medical-records/new`, `/lab-reports/new`, `/prescriptions/new`, or `/users`.
- A doctor must be denied when directly opening `/users`.
- An administrator can open `/users` and create, edit, and delete other accounts. The UI prevents deleting or changing the role of the administrator account currently in use.
- A request with no JWT must be denied for protected API endpoints.

A hidden menu item or frontend redirect is not proof of authorization; repeat these checks against the backend API as well.
