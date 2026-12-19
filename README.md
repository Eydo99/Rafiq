<div align="center">

<img src="frontend/public/brand/rafiq-lockup-horizontal-light-flat.svg" alt="Rafiq" width="300">

# Rafiq

A bilingual college workspace for classes, study resources, planning, chat, and team projects.

**React · TypeScript · Java 21 · Spring Boot 4 · PostgreSQL**

[Open the live demo](https://rafiq-r1kx.onrender.com/) · [Privacy policy](https://rafiq-r1kx.onrender.com/privacy.html) · [Deployment story](https://eyadamr1644.atlassian.net/browse/SCRUM-212)

</div>

## Contents

- [Feature tour](#feature-tour)
- [Architecture](#architecture)
- [Repository guide](#repository-guide)
- [Run locally](#run-locally)
- [Configuration](#configuration)
- [Testing and CI](#testing-and-ci)
- [Deploy and promote a release](#deploy-and-promote-a-release)
- [Troubleshooting](#troubleshooting)
- [API and project documentation](#api-and-project-documentation)

## Feature tour

Rafiq brings classes, study material, schedules, and collaborative work into one browser session. The interface supports English and Arabic, including right-to-left layouts.

| Area | What you can do |
| --- | --- |
| Home | Meet the five animated Rafiq companions and navigate to the workspace. |
| Account | Sign up with an email verification code, sign in using a password or Google, and manage authenticator-based MFA and recovery codes. |
| Dashboard | Review upcoming work, class events, and study activity. Track personal tasks, study sessions, and study goals. |
| Classes | Browse the catalog, request enrollment, and open enrolled class workspaces. Class Leaders can approve or decline pending join requests for their classes. |
| Study | Find sheets, labs, lectures, and other class materials. Track progress, save resources, and use the study room and classmate-help features. |
| Planner | View schedules and deadlines, manage personal timetables and notes, inspect suggested study time, and subscribe to an ICS calendar feed. |
| Chat | Exchange messages in class rooms over WebSockets and reload saved conversation history. Room permissions govern who can participate and moderate. |
| Projects | Create project workspaces, invite members, assign tasks, and share uploaded files or external links. Project membership governs document downloads. |
| Administration | Review users, class leadership, resource and PDF-cache operations, moderation, and audit activity. |

The hosted demo has been tested with external Google sign-in, new Google signup and email verification, enrollment approval, two-way chat that persists after a refresh, and document downloads that survive a redeploy. Signed-out users and signed-in non-members were denied the tested document download.

## Architecture

```mermaid
flowchart LR
    Browser["Browser · React and TypeScript"]
    App["Render · Spring Boot and React assets"]
    DB["Neon · PostgreSQL"]
    Google["Google OAuth · account sign-in"]
    Mail["Gmail API · verification email delivery"]
    Files["Cloudflare R2 · private project uploads"]

    Browser -->|HTTPS and WebSocket| App
    Browser -->|Google consent| Google
    Google -->|Browser redirect to Rafiq| App
    App -->|JDBC · Hibernate and SQL| DB
    App -->|HTTPS · Gmail API| Mail
    App -->|S3-compatible API| Files
```

| Layer | Implementation |
| --- | --- |
| Browser | React 19, TypeScript, React Router, CSS modules, and Create React App build tooling. |
| Backend | Java 21, Spring Boot 4.1.1, Spring MVC, Spring Security, Hibernate/JPA, and JDBC queries. |
| Database | PostgreSQL 16 in local development and CI. Flyway applies schema migrations at startup. The hosted demo uses Neon. |
| Realtime | STOMP over WebSocket at `/ws/chat`. PostgreSQL stores chat history and workspace data. |
| Authentication | Server-side sessions, CSRF protection for browser requests, Google OpenID Connect, and authenticator-based MFA. |
| Project files | Local filesystem by default, private Cloudflare R2 bucket when configured. PostgreSQL stores document metadata and storage keys. |
| Verification email | Mailpit or SMTP for local development, Gmail API over HTTPS on Render. Gmail sending has separate OAuth credentials from public Google sign-in. |

The Docker build compiles the frontend and packages it with Spring Boot. Both are served from one HTTPS origin in production. In local development the React server runs on port `3000` and proxies requests to Spring Boot on port `8080`.

### Signup and verification

```mermaid
sequenceDiagram
    actor Student
    participant App as Rafiq
    participant DB as PostgreSQL
    participant Mail as Verification mail provider
    Student->>App: Submit signup details
    App->>DB: Store pending signup and code verifier
    App->>Mail: Send verification code
    Mail-->>Student: Deliver email
    Student->>App: Submit verification code
    App->>DB: Validate code and create account
```

Google signup starts with the Google callback and then follows the verification flow for a new account. A linked Google account can sign in using the account’s existing MFA policy.

## Repository guide

```text
Rafiq/
├── backend/
│   ├── pom.xml, mvnw, mvnw.cmd     Maven build and wrapper
│   ├── src/main/java/com/example/rafiq/
│   │   ├── auth/                   Signup, sessions, OAuth, MFA, verification mail
│   │   ├── classes/                Catalog, enrollment, and class workspaces
│   │   ├── resources/              Study resources, progress, bookmarks, PDF handling
│   │   ├── dashboard/              Student dashboard and academic calendar
│   │   ├── planner/                Timetables, notes, suggestions, and calendar export
│   │   ├── chat/                   Rooms, messages, moderation, and WebSockets
│   │   ├── project/                Workspaces, members, tasks, and document storage
│   │   ├── admin/                  Administration and audit operations
│   │   └── config/                 Shared configuration and production frontend routes
│   ├── src/main/resources/         Spring profiles and Flyway migrations
│   ├── src/test/                   Backend tests
│   └── docs/chat/                  Chat OpenAPI specification
├── frontend/
│   ├── src/features/               Landing, account, and workspace screens
│   ├── src/components/             Shared UI and layout
│   ├── src/routing/                Browser routes and navigation helpers
│   ├── src/services/               Shared API and session clients
│   ├── public/                     Brand, character assets, and privacy page
│   └── e2e/                        Playwright authentication tests and OIDC fixture
├── api/                            API guides and browser session contract
├── scripts/                        SQL fixtures for demo data
├── Dockerfile                      Combined frontend and backend image
├── docker-compose.e2e.yml          PostgreSQL and Mailpit for local test setup
└── .github/workflows/ci.yml        Backend, frontend, and browser checks
```

## Run locally

Install **Git**, **JDK 21**, and **Node.js 22 with npm**. Use PostgreSQL 16 installed locally or run it through Docker. The backend includes a Maven wrapper. Python and `pre-commit` are used for Git hooks.

```bash
git clone https://github.com/Eydo99/Rafiq.git
cd Rafiq
git switch dev
pre-commit install
```

### Start PostgreSQL and Mailpit

For a quick local setup, the Compose file starts a development-test database on port `5433` and Mailpit on ports `1025` and `8025`. Its database name is `rafiq_e2e`.

```bash
docker compose -f docker-compose.e2e.yml up -d postgres-e2e mailpit
```

In a terminal at the repository root, run:

```bash
export SPRING_DATASOURCE_URL='jdbc:postgresql://localhost:5433/rafiq_e2e'
export SPRING_DATASOURCE_USERNAME=app
export SPRING_DATASOURCE_PASSWORD=app
export SPRING_PROFILES_ACTIVE=dev,mailpit
export MFA_ENCRYPTION_KEY="$(openssl rand -base64 32)"
export SIGNUP_OTP_KEY="$(openssl rand -base64 32)"

cd backend
./mvnw spring-boot:run
```

Save the generated keys in your local run configuration if you keep the database between runs. Keep the MFA key stable for existing authenticator enrollments. On Windows, use `mvnw.cmd` and set the same environment variables in your shell or IDE.

In another terminal:

```bash
cd frontend
npm ci
npm start
```

Open [Rafiq locally](http://localhost:3000/) and use the [Mailpit inbox](http://localhost:8025/) to read signup codes. The [seed scripts](scripts/) can populate a demo database after Flyway runs. Read the script headers and check the target database before applying them.

### Test Google sign-in locally

Add `http://localhost:8080/login/oauth2/code/google` to the Google **web** client’s authorized redirect URIs. Set `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` on the backend and run with `SPRING_PROFILES_ACTIVE=dev,mailpit,google`. Keep `SIGNUP_OTP_KEY` set. Use `localhost` for both the browser app and the OAuth callback so the session works throughout signup.

The optional [SMTP startup script](backend/build.sh) reads `backend/.env.local` and configures Gmail SMTP for local inbox delivery. Run it from `backend/` with your local backend environment configured, and omit the `mailpit` profile when using Gmail SMTP.

## Configuration

Set backend environment variables in your local run configuration or in **Render → Environment**. Keep runtime secrets out of commits and browser builds.

| Purpose | Backend variables |
| --- | --- |
| Runtime | `SPRING_PROFILES_ACTIVE`. Use `prod,google` for the hosted demo. Render provides `PORT`. |
| PostgreSQL | `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`. Use a JDBC URL with TLS for Neon. |
| MFA and signup | `MFA_ENCRYPTION_KEY` and `SIGNUP_OTP_KEY`. Both use Base64-encoded 32-byte keys. |
| Google sign-in | `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GOOGLE_FRONTEND_ORIGIN`, `GOOGLE_REDIRECT_URI`. The hosted callback ends in `/login/oauth2/code/google`. |
| Gmail API delivery | `RAFIQ_AUTH_SIGNUP_MAIL_TRANSPORT=gmail-api`, `RAFIQ_AUTH_SIGNUP_MAIL_FROM`, `RAFIQ_GMAIL_CLIENT_ID`, `RAFIQ_GMAIL_CLIENT_SECRET`, `RAFIQ_GMAIL_REFRESH_TOKEN`. |
| R2 uploads | `RAFIQ_PROJECT_DOCS_STORAGE=r2`, `RAFIQ_R2_ENDPOINT`, `RAFIQ_R2_BUCKET`, `RAFIQ_R2_ACCESS_KEY_ID`, `RAFIQ_R2_SECRET_ACCESS_KEY`. |
| Local uploads | `RAFIQ_PROJECT_DOCS_DIRECTORY` defaults to `./data/project-docs` relative to the backend process. |

For hosted Google sign-in, register the exact Render callback in the **public sign-in** Google Cloud project. Enable Gmail API in the **mail-sending** project and authorize the sending account for `gmail.send`. Keep the R2 bucket private, use its S3 endpoint without the bucket name appended, and scope its read/write credentials to that bucket.

## Testing and CI

Run backend checks with the local database and required environment variables set. Point tests at a separate database from the hosted demo.

```bash
# From backend/
./mvnw -B verify
```

```bash
# From frontend/
npm ci
npx eslint .
npx prettier --check .
npm test -- --watchAll=false
npm run build
```

GitHub Actions runs the **backend** build against PostgreSQL 16, **frontend** lint, formatting, tests and build, and **authentication E2E** with Playwright, Mailpit, and a local OIDC provider. The required **CI gate** depends on all three jobs. The [workflow](.github/workflows/ci.yml) contains the exact dependency startup commands and environment variables for reproducing the browser tests.

The [pre-commit hooks](.pre-commit-config.yaml) check formatting and common repository issues. If a hook reformats a file, review the changes and stage it again before committing.

## Deploy and promote a release

```text
feature branch → dev → staging → master
```

1. Open feature PRs into **`dev`** with the Jira issue, a summary, and test results. Wait for CI and teammate approval before merging.
2. Promote **`dev` → `staging`** using a PR and **Create a merge commit**. Review the full diff and verify the staging build.
3. Promote **`staging` → `master`** the same way. Confirm the CI gate and review before merging.
4. In Render, use the existing **Docker Web Service** and set its branch to the release branch you intend to serve. Leave the root directory at the repository root, use the root `Dockerfile`, and set the health check path to `/`. Confirm the deploy shows the expected Git commit and reaches **Live**.

### Release checks

- Open the homepage and `/login` signed out. Confirm the homepage character assets load.
- Test email signup and resend, then complete new Google signup with an emailed code.
- Submit an enrollment request as a student and approve it as the class Leader.
- Exchange chat messages using two accounts and refresh both sessions to check history.
- Upload a project PDF, verify it appears in R2, and download it again after redeploying. Confirm signed-out users and signed-in non-members are denied.
- Check the mail and storage credentials before presenting. Gmail authorization obtained in external Testing mode expires after seven days. An expiring R2 key must be replaced in Render before it expires.

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| Backend cannot connect to PostgreSQL | Confirm database name, JDBC URL, credentials, and reachability. For the Compose setup above, use port `5433`. |
| Signup says it is unavailable | Confirm `SIGNUP_OTP_KEY` and the mail sender configuration are set for the running backend. |
| Gmail reports a token-refresh failure | Check the mail-sending client ID, client secret, and refresh token as a set. Renew the token if it expired. |
| Gmail reports HTTP 403 on send | Check that Gmail API is enabled in the mail-sending project and that the sender granted `gmail.send`. |
| Google shows a redirect URI mismatch | Match the callback URL exactly in both the OAuth client and `GOOGLE_REDIRECT_URI`. |
| Class approval section is missing | Confirm the request is pending and the reviewer is a **Leader** for that class. |
| An older upload is missing after a redeploy | Files saved to Render’s local disk need their original bytes copied to durable storage. PostgreSQL metadata cannot reconstruct them. |
| Maven CI fails with HTTP 429 | Maven Central rate-limited the runner. Rerun the failed jobs after the rate limit clears. |

The demo uses Render Free, so the first request after an idle period can be slow. Project deadline announcements still use a stub publisher in this deployment. Class chat and other announcement flows have their own implementation paths.

## API and project documentation

| Reference | Covers |
| --- | --- |
| [Authentication and MFA](api/auth.md) | Signup, login, verification, authenticator enrollment, and recovery. |
| [Browser sessions](api/session.md) | Session lookup, CSRF, and logout. |
| [Resources](api/resources.md) | Search, resources, progress, saved items, and classmate help. |
| [Dashboard and academic calendar](api/dashboard.md) | Dashboard, calendars, study planning, and class schedule endpoints. |
| [Admin API](api/admin.md) | Administrative access, users, classes, resources, and audit. |
| [Chat OpenAPI](backend/docs/chat/chat-openapi.yaml) | Chat routes and API schemas. |
| [Project specification](Rafiq_Project_Spec_V4.md) | Product scope and design context. |
