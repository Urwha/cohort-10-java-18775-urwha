# Contact Management System

Cohort 10 — Java Fullstack (Java + ReactJS) assignment for Urwha Nisar.

A web app where users register or log in with email or phone, then manage their own contacts
(create, view, update, delete, search, paginate) and their profile.

## Tech stack

| Layer    | Tech                                                         |
|----------|--------------------------------------------------------------|
| Backend  | Java 21, Spring Boot 3.5, Spring Data JPA / Hibernate, Gradle |
| Database | SQL Server (H2 in SQL Server mode for tests)                  |
| Testing  | JUnit 5, Mockito, Spring Boot Test                            |
| Logging  | Slf4j + Logback                                               |
| API docs | springdoc OpenAPI / Swagger UI                                |
| Frontend | React (Vite) — coming in week 3                               |

## Repository layout

```
backend/    Spring Boot REST API
frontend/   React app (added later)
.github/    PR template (and CI later)
```

Backend packages (`com.tenpearls.contactmanagement`): `config`, `common` (exception, response,
audit, util), `security`, `auth`, `user`, `contact`. Each feature package is split into
`controller`, `service`, `repository`, `entity` and `dto`.

## Running the backend

**Prerequisites:** JDK 21 and a running SQL Server on `localhost:1433`.

1. Create the database:
   ```sql
   CREATE DATABASE contact_management;
   ```
2. Copy `backend/.env.example` to `backend/.env` and fill in your SQL Server login.
   (`.env` is git-ignored. You can also set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` as normal
   environment variables instead.)
3. Start the app from the `backend` folder:
   ```
   ./gradlew bootRun        # Windows: gradlew.bat bootRun
   ```
4. Check it:
   - Health: http://localhost:8080/actuator/health
   - Swagger UI: http://localhost:8080/swagger-ui.html

Logs are written to the console and to `backend/logs/contact-management.log` (rolled daily or at 10 MB).

### Database schema

The schema is managed by [Flyway](https://flywaydb.org/) migrations, which run automatically on
startup. Hibernate only validates that the entities match (`ddl-auto: validate`).

```
backend/src/main/resources/db/migration/
  common/      runs on every database (tables, keys, checks)
  sqlserver/   SQL Server-only scripts (filtered unique indexes)
  h2/          H2 equivalents, used by the tests
```

Never edit a migration that has already run. Add a new `V<next>__description.sql` instead.

| Table            | Purpose                                                             |
|------------------|---------------------------------------------------------------------|
| `users`          | account holders; email and/or phone (each unique), password hash    |
| `contacts`       | a user's contacts; `deleted_at` marks soft-deleted rows             |
| `contact_emails` | labeled emails of a contact (WORK, HOME, PERSONAL, OTHER)           |
| `contact_phones` | labeled phone numbers of a contact                                  |

## API endpoints

Full request/response details are in Swagger UI.

| Method | Path                 | Description                                                    |
|--------|----------------------|----------------------------------------------------------------|
| POST   | `/api/auth/register` | create an account (email and/or phone); returns 201 with user |

Passwords are stored as BCrypt hashes and are never returned by the API.

## API errors

Every error produced by the application's own endpoints (controllers under `/api`) has the same JSON
shape (`common/response/ErrorResponse`). Actuator endpoints such as `/actuator/health` are not
covered and return Spring Boot's own response format.

```json
{
  "timestamp": "2026-12-11T10:15:30Z",
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "path": "/api/auth/register",
  "fieldErrors": [
    { "field": "email", "message": "must be a well-formed email address" }
  ]
}
```

`fieldErrors` only appears for validation errors. Clients should branch on `code`:

| code                     | status | when                                                       |
|--------------------------|--------|------------------------------------------------------------|
| `VALIDATION_FAILED`      | 400    | a field or parameter breaks a validation rule              |
| `MALFORMED_REQUEST`      | 400    | the body is missing or isn't valid JSON                    |
| `BAD_REQUEST`            | 400    | wrong parameter type, missing parameter, or a business rule |
| `UNAUTHORIZED`           | 401    | not logged in / invalid token (from PR6)                   |
| `FORBIDDEN`              | 403    | logged in but not allowed (from PR6)                       |
| `NOT_FOUND`              | 404    | resource or endpoint doesn't exist                         |
| `METHOD_NOT_ALLOWED`     | 405    | wrong HTTP method for the endpoint                         |
| `NOT_ACCEPTABLE`         | 406    | the `Accept` header asks for a format other than JSON      |
| `CONFLICT`               | 409    | clashes with existing data, e.g. email already registered  |
| `UNSUPPORTED_MEDIA_TYPE` | 415    | body isn't `application/json`                              |
| `INTERNAL_ERROR`         | 500    | unexpected server error; details are only in the logs      |

In code, throw `ResourceNotFoundException`, `ConflictException` or `BadRequestException` from
`common/exception`; `GlobalExceptionHandler` turns them into this response and logs them
(4xx at WARN, 5xx at ERROR with stack trace).

## Running the tests

```
cd backend
./gradlew test
```

Tests use the `test` profile with an in-memory H2 database, so no SQL Server is needed.

## Code quality

### Coverage (JaCoCo)

```
cd backend
./gradlew build
```

`build` runs the tests, writes a coverage report and **fails if line coverage is below 80%**.
Open `backend/build/reports/jacoco/test/html/index.html` to see it. The main class, `config`,
`dto` and `entity` packages are excluded because they hold no logic.

### Continuous integration

[`.github/workflows/backend-ci.yml`](.github/workflows/backend-ci.yml) runs on every PR and push to
`develop` or `main` that touches `backend/`: build, tests and the coverage gate. Test and coverage
reports are attached to each run as the `backend-reports` artifact. A SonarQube step also runs
when the repo has `SONAR_HOST_URL` and `SONAR_TOKEN` secrets. PRs from forks never get secrets, so
there it is skipped.

### SonarQube (local)

1. Download **SonarQube Community Build** from https://www.sonarsource.com/products/sonarqube/downloads/
   and unzip it, e.g. to `C:\sonarqube`.
2. Start it: `C:\sonarqube\bin\windows-x86-64\StartSonar.bat`, and wait for `SonarQube is operational`.
3. Open http://localhost:9000, log in as `admin` / `admin` and set a new password.
4. **Create a local project** with project key `contact-management`, choose **Locally**, and
   generate a token.
5. Run the analysis from `backend` (PowerShell):
   ```
   $env:SONAR_HOST_URL = "http://localhost:9000"
   $env:SONAR_TOKEN = "<your token>"
   ./gradlew sonar
   ```
6. Open the project in the dashboard to see bugs, code smells, security hotspots and coverage.

## Branching and PR rules

This project uses a **fork workflow**. Contributors don't push to the original repo;
they push to their own fork and open pull requests, which a reviewer merges.

| Remote     | Points to                                    | Used for              |
|------------|----------------------------------------------|-----------------------|
| `upstream` | `10pshine-cohort-10/cohort-10-java-18775-urwha` (original) | pulling the latest code |
| `origin`   | your fork, e.g. `Urwha/cohort-10-java-18775-urwha`          | pushing your branches  |

One-time setup after cloning your fork:

```
git remote add upstream https://github.com/10pshine-cohort-10/cohort-10-java-18775-urwha.git
git remote -v
```

Rules:

- `main` is the integration branch; reviewed PRs are merged into it. Nobody commits directly to
  `main`, including on the fork.
- Every task gets its own branch from the latest upstream `main`:
  ```
  git checkout main
  git pull upstream main
  git push origin main                        # keep the fork's main in sync
  git checkout -b feature/prNN-short-name     # fix/... for bug fixes
  ```
- Push the branch to your fork, then open a PR from `your-fork:feature/prNN-...` into
  `upstream:main`:
  ```
  git push -u origin feature/prNN-short-name
  ```
- One concern per PR, with its own tests, kept under ~400 changed lines.
- Each PR fills in the PR template and closes its GitHub issue.
- Before opening a PR, run `git pull --no-rebase upstream main` on the branch so it's built on
  the latest code. `--no-rebase` merges explicitly (fast-forwarding when possible); without it, newer
  Git versions stop with "Need to specify how to reconcile divergent branches".
- If a feature depends on an unmerged one, branch off that feature and point its PR at that branch.
  After the parent merges, pull upstream `main` into it and re-point the PR at `main`.
- After a PR merges, sync `main` from upstream and delete the branch.

### Commit messages

[Conventional Commits](https://www.conventionalcommits.org/) style:

```
feat: add registration endpoint
fix: return 404 when contact is missing
test: cover login with wrong password
docs: add setup steps to README
chore: bump Spring Boot version
```
