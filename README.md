# Rafiq

Web application built with **Spring Boot + Hibernate** (backend), **PostgreSQL** (database) and **React** (frontend).

> Read this file fully before your first commit. It explains what to install, how to run the project, and how we work with branches and pull requests.

---

## Table of contents

1. [Project structure](#1-project-structure)
2. [What to install](#2-what-to-install)
3. [First-time setup](#3-first-time-setup)
4. [Running the project](#4-running-the-project)
5. [Branches](#5-branches)
6. [How to work on a task](#6-how-to-work-on-a-task)
7. [Branch protection rules](#7-branch-protection-rules)
8. [Continuous integration (CI)](#8-continuous-integration-ci)
9. [Pre-commit hooks](#9-pre-commit-hooks)
10. [Troubleshooting](#10-troubleshooting)

---

## 1. Project structure

```
Rafiq/
├── .github/
│   ├── workflows/ci.yml            CI pipeline
│   └── pull_request_template.md    PR template
├── .pre-commit-config.yaml         pre-commit hooks
├── .gitignore
├── README.md
├── backend/                        Spring Boot (Maven)
│   ├── mvnw / mvnw.cmd             Maven wrapper (no need to install Maven)
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/example/rafiq/
│       └── main/resources/         application.properties, db/migration/
└── frontend/                       React (Vite)
    ├── package.json
    └── src/
```

---

## 2. What to install

| Tool | Version | Notes |
|---|---|---|
| **Git** | latest | |
| **JDK** | **21** (LTS) | Eclipse Temurin recommended. Any vendor's 21 works, but **not** 17, 23, 25, 26 etc. |
| **Node.js** | **22** (LTS) | includes npm |
| **PostgreSQL** | **16** | installed locally, or run it with Docker (see below) |
| **Python** | 3.10+ (3.12 recommended) | only needed to run `pre-commit` |
| **IDE** | IntelliJ IDEA (recommended) | VS Code works too |

You do **not** need to install Maven. Use the included wrapper (`./mvnw`, or `mvnw.cmd` on Windows).

> **Windows users:** make sure `python` points to the official python.org installation and not the MSYS2/MinGW one. See [Troubleshooting](#10-troubleshooting).

---

## 3. First-time setup

### 3.1 Clone the repo

```bash
git clone <repo-url>
cd Rafiq
git checkout dev
```

### 3.2 Install the pre-commit hooks (once per clone)

```bash
pip install pre-commit
pre-commit install
```

Git does not share hooks automatically, so every teammate must run `pre-commit install` once.

### 3.3 Set up the database

Create a PostgreSQL database for local development. The quickest way is Docker:

```bash
docker run --name rafiq-db -e POSTGRES_DB=rafiq -e POSTGRES_USER=app -e POSTGRES_PASSWORD=app -p 5432:5432 -d postgres:16
```

Or create a database called `rafiq` in your local PostgreSQL install.

### 3.4 Configure the backend

Database credentials are read from environment variables, so no passwords are committed to Git. Set these before running the backend (they match the Docker command above):

```
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/rafiq
SPRING_DATASOURCE_USERNAME=app
SPRING_DATASOURCE_PASSWORD=app
```

In IntelliJ: **Run → Edit Configurations → your Spring Boot config → Environment variables**.

Never commit secrets. Files like `.env` and `application-local.properties` are git-ignored.

### 3.5 Install frontend dependencies

```bash
cd frontend
npm ci
```

---

## 4. Running the project

**Backend** (from the `backend/` folder):

```bash
./mvnw spring-boot:run      # Windows: mvnw.cmd spring-boot:run
```

**Run backend tests:**

```bash
./mvnw verify
```

**Frontend** (from the `frontend/` folder):

```bash
npm run dev       # start the dev server
npm test          # run tests
npm run lint      # ESLint
npm run build     # production build
```

### Try Google signup locally

- In your Google OAuth web client, register `http://localhost:8080/login/oauth2/code/google` as an authorized redirect URI.
- Set `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, and `SIGNUP_OTP_KEY` in the backend environment. Start the backend with `SPRING_PROFILES_ACTIVE=dev,mailpit,google` and Mailpit running.
- Open `http://localhost:3000/login` and select **Continue with Google**. Use `localhost` for both apps so the callback and signup API share the session cookie. Set `GOOGLE_FRONTEND_ORIGIN` and `GOOGLE_REDIRECT_URI` if you use different origins.
- Authenticate with a Google account whose email is new to Rafiq, choose a username and password, then enter the Rafiq code from Mailpit at `http://localhost:8025`. A successful verification creates the account and links Google. A linked Google account can sign in through the same Rafiq MFA policy as password login. To link an existing Rafiq account, sign in to that account and confirm the link.

---

## 5. Branches

We use three long-lived branches:

| Branch | Purpose |
|---|---|
| **`dev`** | Integration branch. All finished tasks are merged here first. This is where daily work lands. |
| **`staging`** | Near-final version used for final testing and demos. |
| **`main`** | Stable, released version. Only tested code reaches it. |

```
feature/xyz ──PR──► dev ──PR──► staging ──PR──► main
```

**Nobody pushes directly to `dev`, `staging` or `main`.** Every change goes through a pull request (PR).

---

## 6. How to work on a task

### 6.1 Create a feature branch from `dev`

```bash
git checkout dev
git pull
git checkout -b feature/short-description
```

Branch name examples: `feature/login-page`, `fix/null-pointer-in-order-service`, `chore/update-dependencies`.

### 6.2 Work and commit

```bash
git add .
git commit -m "Add login endpoint"
```

The pre-commit hooks run automatically. If a hook fixes your files (formatting, trailing spaces), run `git add .` again and re-commit.

### 6.3 Push and open a pull request

```bash
git push -u origin feature/short-description
```

Then open a PR on GitHub:

- **Base branch:** `dev` (for normal tasks)
- Fill in the PR template:
    - **What was the task?**: task or issue link and a short description
    - **How was it tested?**: tests added, manual steps, screenshots
    - Tick the checklist (CI green, reviewer assigned)
- **Choose a reviewer** in the *Reviewers* box on the right. Pick a teammate who knows that area.

### 6.4 Review and merge

- The reviewer **approves**, **requests changes**, or leaves comments.
- A PR can be merged only when **CI is green** and it has **1 approval**.
- Fix requested changes by pushing new commits to the same branch. The PR updates automatically.
- You can't approve your own PR. Any teammate with write access can approve.
- After merging, delete the feature branch.

### 6.5 Promoting changes

When `dev` is stable and ready for the next stage:

1. Open a PR from **`dev` → `staging`**. After it's tested, open a PR from **`staging` → `main`**.
2. Use **Create a merge commit** for these two (not squash), so the branches stay in sync.
3. For feature branches into `dev`, **Squash and merge** is fine.

---

## 7. Branch protection rules

A GitHub ruleset applies to **`dev`**, **`staging`** and **`main`**:

- A **pull request is required**. No direct pushes.
- **1 approval** is required (from any teammate; the author picks a reviewer).
- The **`CI gate`** status check must pass.
- **Force pushes** and **branch deletion** are blocked.

Code-owner approval is not required, so reviews stay flexible. The rules may be tightened later (for example 2 approvals on `main`) if the team decides to.

---

## 8. Continuous integration (CI)

CI runs automatically on every pull request and on every push to `dev`, `staging` and `main` (`.github/workflows/ci.yml`).

| Job | What it does |
|---|---|
| **Backend (Spring Boot)** | Starts a PostgreSQL 16 service, then runs `./mvnw -B verify` (compile + tests) with Java 21 |
| **Frontend (React)** | `npm ci`, ESLint, Prettier check, tests, build (Node 22) |
| **CI gate** | Passes only if all jobs above pass. This is the single required check. |

If CI fails, open the failing job on the PR page, read the log, fix the problem and push again. A new run starts automatically.

---

## 9. Pre-commit hooks

Hooks run on every `git commit` (configured in `.pre-commit-config.yaml`):

- Fix trailing whitespace and end-of-file newlines
- Check YAML and JSON syntax
- Detect merge-conflict markers and committed private keys
- Block large files (protects the repo from accidental data or build output commits)
- Format Java code (google-java-format)
- Format and lint frontend code (Prettier, ESLint)

Useful commands:

```bash
pre-commit run --all-files     # run all hooks on the whole repo
git commit --no-verify         # skip hooks (emergency only)
```

CI is the final safety net, so skipping hooks locally doesn't help once you open a PR.

---

## 10. Troubleshooting

**`./mvnw: Permission denied` (in CI or on Linux/macOS)**

```bash
git update-index --chmod=+x backend/mvnw
git commit -m "make mvnw executable"
```

**pre-commit fails on Windows with "virtualenv python version did not match created version"**

Your `python` is probably the MSYS2/MinGW build. Use the official Python instead:

```powershell
py -3.12 -m pip install pre-commit
pre-commit clean
py -3.12 -m pre_commit install
py -3.12 -m pre_commit run --all-files
```

**Backend can't connect to the database**

Check that PostgreSQL is running and that the three `SPRING_DATASOURCE_*` environment variables are set in the same environment you run the app from.

**My PR can't be merged**

Check that CI is green, you have 1 approval, and your branch is not out of date with its base branch. If it is, update it with the *Update branch* button on the PR page, or merge the base branch into yours.

**A hook modified my files and the commit was rejected**

That's normal. Run `git add .` and commit again.
