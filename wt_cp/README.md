# WorkPilot — Workflow Management System

A beginner-friendly workflow app for assigning tasks, tracking progress, reviewing submissions, and keeping a simple activity history. It is a Java 21 / Spring Boot modular monolith with a React and Vite client and a MySQL database.

## Prerequisites

- Java 21
- Maven 3.9+
- Node.js 20+ and npm
- MySQL 8+

## Database and environment setup

WorkPilot targets the existing local MySQL schema `workflow_db`. The local default connection uses `root` / `root`, and environment variables can override those values. If `workflow_db` does not exist on your local MySQL instance, create only that named schema:

```sql
CREATE DATABASE IF NOT EXISTS workflow_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Copy `backend/src/main/resources/application.properties.example` for reference and set these environment variables in your shell. Do not commit real values:

```text
DB_URL=jdbc:mysql://localhost:3306/workflow_db?useSSL=false&serverTimezone=UTC
DB_USERNAME=root
DB_PASSWORD=root
JWT_SECRET=<random secret of at least 32 characters>
JWT_EXPIRATION_MS=3600000
FRONTEND_ORIGIN=http://localhost:5173
```

PowerShell example (values are for local development only):

```powershell
$env:DB_URL='jdbc:mysql://localhost:3306/workflow_db?useSSL=false&serverTimezone=UTC'
$env:DB_USERNAME='root'
$env:DB_PASSWORD='root'
$env:JWT_SECRET='replace-this-with-a-random-secret-of-32-or-more-characters'
$env:FRONTEND_ORIGIN='http://localhost:5173'
```

The application uses Hibernate `ddl-auto=update` for convenient local project setup. For production, use reviewed schema migrations and set database permissions more narrowly.

## Run locally

For the local role accounts below, start the backend with the `demo` profile. Set the database and JWT environment variables in that same PowerShell session, then run from the repository root:

```powershell
$env:DB_URL='jdbc:mysql://localhost:3306/workflow_db?useSSL=false&serverTimezone=UTC'
$env:DB_USERNAME='root'
$env:DB_PASSWORD='root'
$env:JWT_SECRET='replace-this-with-a-random-secret-of-32-or-more-characters'
$env:FRONTEND_ORIGIN='http://localhost:5173'
mvn -f backend/pom.xml spring-boot:run '-Dspring-boot.run.profiles=demo' '-Dspring-boot.run.arguments=--server.port=8080'
```

In another terminal, from the repository root, explicitly point Vite at that API and use port 5173:

```powershell
$env:VITE_API_URL='http://localhost:8080/api'
npm run dev -- --host localhost --port 5173
```

Open <http://localhost:5173>. The integration-test profile is separate and points to `workpilot_it` on port 3307; do not use that profile to run the local application. To point the UI at another API origin, set `VITE_API_URL` (including `/api`).

## Isolated backend integration tests

The `integration` Maven profile uses only the dedicated `workpilot_it` database on `127.0.0.1:3307`; it does not read `DB_URL` or connect to `workflow_db`. Start a disposable MySQL 8 instance and run the HTTP/database integration tests with:

```bash
docker compose -f compose.integration.yml up -d --wait
mvn -Pintegration verify
docker compose -f compose.integration.yml down --volumes --remove-orphans
```

The integration profile creates and drops its tables in `workpilot_it`. The Compose service has no persistent volume, binds only to loopback, and uses test-only credentials. Do not point this profile at a database containing useful data.

## Local Admin and Manager accounts

The local `demo` Spring profile connects to the same `workflow_db` schema using `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` (defaults shown above). It adds `admin_users` and `manager_users` with BCrypt hashes, unique emails, active state, timestamps, and references to the existing `users` account profiles. Hibernate's non-destructive `ddl-auto=update` creates missing tables; it does not drop or rename existing tables. Account initialization is idempotent and runs only with the `demo` profile, excluding `prod` and `production`. Existing matching accounts and their passwords are left unchanged. If a default email is already used by an account with a different role, initialization skips it rather than promoting the account.

Set a strong JWT secret, then start the backend and frontend:

```powershell
$env:DB_URL='jdbc:mysql://localhost:3306/workflow_db?useSSL=false&serverTimezone=UTC'
$env:DB_USERNAME='root'
$env:DB_PASSWORD='root'
$env:JWT_SECRET='replace-with-a-random-secret-of-at-least-32-characters'
mvn -f backend/pom.xml spring-boot:run '-Dspring-boot.run.profiles=demo'
```

In a second terminal, run `npm run dev` and open <http://localhost:5173>. Use these local-only credentials in the matching login option:

| Role | Email | Password |
|---|---|---|
| ADMIN | `admin@workpilot.local` | `AdminDemo@2026` |
| MANAGER | `manager@workpilot.local` | `ManagerDemo@2026` |

Employee registration and login continue to use the `users` table. Public registration always creates an EMPLOYEE and cannot choose a role. These demo credentials are for local development only; do not run the `demo` profile in a deployed environment. Override database and JWT settings with environment variables for any non-local deployment.

## Roles

- **ADMIN:** sees all tasks and users, manages roles and activation, creates/edits/assigns tasks, and can correct task status.
- **MANAGER:** sees tasks they created or are assigned, creates and assigns tasks, comments, and approves/rejects work awaiting review.
- **EMPLOYEE:** sees tasks assigned to them, comments, and moves work through the employee steps.

The backend checks these rules on every request. Managers' permitted scope is tasks they created or are assigned. A manager rejecting work must include a review comment. The last active admin cannot be demoted or deactivated.

## API overview

All endpoints are under `/api`. Protected endpoints require `Authorization: Bearer <token>`.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/auth/register` | Register as employee |
| POST | `/auth/login` | Login |
| GET | `/tasks` | Scoped tasks; optional `status`, `priority`, `search` filters |
| GET | `/tasks/{id}` | Task details |
| POST | `/tasks` | Manager/admin create |
| PUT | `/tasks/{id}` | Manager/admin edit and assign |
| PATCH | `/tasks/{id}/status` | Workflow action; rejection requires `comment` |
| DELETE | `/tasks/{id}` | Admin delete |
| GET/POST | `/tasks/{id}/comments` | Read/add comments |
| GET | `/tasks/{id}/activity` | Read activity history |
| GET | `/dashboard/stats` | Scoped workflow counts |
| GET | `/users` | Admin/manager user list for assignment |
| PATCH | `/users/{id}/role` | Admin role management |
| PATCH | `/users/{id}/active` | Admin activate/deactivate |

Requests are validated with Bean Validation. Errors use a small JSON `{ "error": "..." }` response. Authentication failures return 401, authorization failures return 403, missing resources return 404, and invalid input returns 400.

## Security and architecture

The backend is organized into `controller`, `service`, `repository`, `entity`, `dto`, `security`, `config`, and `exception`. Controllers handle HTTP; services contain permissions and workflow rules; repositories use Spring Data JPA; DTOs prevent entity and password-hash exposure. The four entities are User, Task, TaskComment, and TaskActivity.

Passwords use BCrypt. Signed JWTs are validated by a Spring Security filter, and inactive users cannot authenticate. The UI keeps the bearer token only in React memory, not localStorage, so a page reload signs the user out. This reduces persistence but bearer tokens are still accessible to JavaScript while the app is running; prevent XSS and use HTTPS in deployment. A production browser deployment should consider HttpOnly Secure SameSite cookies with CSRF protection. CORS permits only the configured frontend origin. Set a unique strong `JWT_SECRET` and never log credentials or tokens.

Activity records are append-only through the application and contain the actor/action/task/time. Deleting a task is a soft delete: it disappears from task lists and task endpoints, while its comments and activity history remain in the database and a `DELETED` activity entry is added. Comments cannot be edited through the API. Hibernate schema update and the local SQL role-promotion demo are development conveniences, not a production migration/admin procedure.

## Tests and build checks

Backend tests are in `backend/src/test`. Run them with `mvn test`. Build the frontend with `npm run build`. Test results should be reported only after those commands have executed in the target environment.
