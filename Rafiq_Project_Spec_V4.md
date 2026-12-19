# Rafiq (رفيق) — Exam Survival Planner

**Course:** CSE322 Software Engineering, Final Project · **Team:** 6 students · **Stack:** Java 21 + Spring Boot + Hibernate + React (web) + React Native (mobile) + Amazon Aurora (PostgreSQL-compatible) + a Python AI service (intake assist, quiz generator, hints)

> **One-line pitch:** Your whole class lives in one app. The class leader uploads sheets, labs, lectures, and deadlines once; they land in every student's schedule, vault, and chat by themselves. Rafiq turns them into a realistic plan built around the exams that decide your grade, reminds you hard, teaches you each lecture like a professor, and re-plans when life happens.

⭐ = must-have for that version's delivery. No star = build if time allows. **(suggested)** = an addition from the assistant, not from the team's original ideas; drop it freely. **Honest course target:** V1 complete + all ⭐ of V2. V3 is selective. Frozen packs (Section 9) are documented but not built.

> **Direction change (this version):** the earlier plan read sheets from students' own Telegram, Drive, and Gmail through connectors. That depended on access routes and terms we do not control, and it put the intake model in the position of scraping other apps. Rafiq now becomes the place the class lives: a **class leader** publishes into a **Class Vault**, everything syncs to every member, and a **class chat** replaces the WhatsApp group. The intake model stays, but its job changes: it helps the leader fill the upload form from pasted text or files. External connectors move to Frozen Packs (Section 9). The database is Amazon Aurora (PostgreSQL-compatible). The flagship feature is an **AI Professor** that understands a lecture, turns it into a slide-based lesson, and teaches it step by step (Module 14). Everything not mentioned here is unchanged.

---

## 1. Problem Statement (proposal requirement: 5+ sentences)

University students in Egypt receive their work through scattered channels: the class leader (رئيس الدفعة) collects sheets, labs, and lectures from instructors and teaching assistants and forwards them through WhatsApp groups, Telegram channels, Google Drive folders, and email, where corrections ("deadline moved", "problem 3 removed") are buried between other messages. Students end up with many overlapping deadlines, some of the sheets are very hard, and in many courses a single final exam decides most of the grade, so every week becomes a stressful guessing game about what to do first. Existing planners expect the student to type every task by hand, which is where most people quit after the first weeks of the semester, and they assume that everything fits in the time available, so none of them help when the honest answer is "you cannot do it all". Chat apps are not built for studying either: files get lost, nothing syncs to a schedule, and nobody can see what is due. Rafiq is an Arabic-first exam survival platform built around the class itself: the leader gets a dashboard to upload and organize sheets, labs, and lectures once into a shared class vault, every member's schedule, reminders, and plan update automatically, and a class chat room replaces the WhatsApp group. On top of that, Rafiq builds a daily plan around the exams that carry the most risk, sends escalating reminders, re-plans when a day is missed, and lets students solve problems in a drawing notebook, ask for hints, take generated quizzes, learn any lecture from an AI professor that turns it into a narrated, slide-based lesson, and see which sheets are hardest for their class. The result is one app for everything a student needs to study, and a student who spends less time organizing and more time on the work that protects their grade.

---

## 2. The Core Loop and the Six Pillars

```
 Class leader's dashboard (sheets, labs, lectures, deadlines, announcements)
            │  published once
            ▼
   [1] CLASS VAULT ── synced to every member's schedule; intake assist helps the leader fill the form
            ▼
   [2] EXAM-FATE PLANNER ── risk matrix + daily plan + re-plan
            ▼
   [3] ESCALATING REMINDERS ── push → email
            ▼
   [4] STUDY IN APP ── notebook per problem, notes, hints, quiz generator, AI professor (lecture → slide lesson → voice)
            ▼
   [5] AUTOMATION RULES ── visible, reversible, logged
            ▲
   [6] CLASS CHAT & COMMUNITY ── class chat room, course intel, resources, squads
```

| # | Pillar | One-sentence promise |
|---|---|---|
| 1 | **Class Vault** | One upload by the class leader reaches every member's schedule, reminders, and vault without anyone typing it. |
| 2 | **Exam-fate planner** | The plan protects the exams that decide your grade, and tells you what to drop when the week is impossible. |
| 3 | **Strong reminders** | Reminders escalate until you act, without nagging or shaming. |
| 4 | **Study in app** | Work on each problem in a OneNote-style notebook, learn any lecture from an AI professor that turns it into a narrated step-by-step lesson, get hints, notes, difficulty, and generated quizzes; status and time are tracked per problem. |
| 5 | **Automation** | Rules do the boring work; every action says why and can be undone. |
| 6 | **Class chat & community** | The class talks, asks, and helps in one place, with spaces that are useful even when only a few people use them. |

Supporting layers (accessibility, admin tools) feed these; they never replace them.

---

## 3. Users and Roles

| Role | Who | Main powers | From |
|---|---|---|---|
| Student | Signed up with Google or username; joins a class with the leader's code (approved by the leader) | All personal features; class chat for approved class members; open community posting for adults with a verified account (university-email verification comes later) | V1 |
| Class Leader (في مصر: رئيس الدفعة / ليدر) | A student who runs a class; requests the role and is approved by an admin (suggested; university-email proof comes later). He is also a normal student: one account, two modes (Student and Leader) | For his own class only: dashboard to upload and organize sheets, labs, lectures; set deadlines; post announcements; accept members; lock or mute in class chat; appoint co-leaders (suggested); see what members opened (suggested). No access to members' private data | V2 |
| Moderator | Trusted student or volunteer, granted by an admin | Review, hide, and lock community posts; handle reports; warn or mute in assigned spaces; no access to private data | V2 |
| Admin | The first admin is hardcoded (from environment variables); the admin can promote other users to admin or moderator | Users, role promotion, class-leader approval, reports queue, site content (courses, templates), feedback | V1 |

**Scoped roles:** the moderator and leader grants are stored as `role_grants(user, role, scope_type, scope_id)`, so a moderator can be limited to certain spaces and a leader to one class (`scope_type = class`). V1 needs only Student and Admin.

---

## 4. Assignment Requirements Checklist

### 4.1 Technology rules
| Requirement | How we comply |
|---|---|
| Java | Java 21 for backend, scheduler, class and vault services, integrations |
| Spring Boot + Hibernate | Spring Boot 3, Spring Data JPA/Hibernate, Spring Security |
| Frontend | **React** web app and **React Native** mobile app, both talking to the same Spring Boot API (React Native is the team's choice, not a course requirement) |

### 4.2 Mandatory requirements
| # | Requirement | Our implementation |
|---|---|---|
| 1a | Sign up/in with Gmail | Google OAuth2 (Spring Security OAuth2 Client) |
| 1b | Sign up/in with username + password | Registration + login forms, hashed passwords, JWT session |
| 1c | Admin basic auth, 1 hardcoded admin who promotes others | Admin seeded from environment variables; Users listing with **Promote** (to admin or moderator) button and audit log |
| 2 | 10+ UI forms or listings | **about 27 in V1** (requirement: 10), about 65 in V2, about 72 in V3 (Sections 6-8; recount in the design phase). Every form has inputs + submit; every listing has search/filters |
| 3 | Relational DB with site data and user data | Amazon Aurora (PostgreSQL-compatible) for the cloud deployment, a local PostgreSQL install for development and tests, Flyway migrations. **Site data:** course/university structure, rule templates. **User data:** everything the user submits, classes, vault items, credentials |

### 4.3 Deliverables per phase
| Phase | Deliverable |
|---|---|
| Proposal | Problem statement (5+ sentences), functionalities, forms/listings ≥ 10, possible users → Sections 1, 2, 3, 6 |
| Design | FR + NFR, architecture (components, interaction diagrams, detailed class diagram, CRC cards), changes since proposal, feature schedule per milestone |
| Milestones 1-3 | Sprint requirements, use-case diagrams, activity/sequence diagrams, design changes + reasons, Jira walkthrough, PRs linked to stories, ≥ 60% backend coverage, executable (not IDE run), tests written first, regression + integration tests |
| Milestone 3 | The surprise functional requirement (announced before the last milestone) |

### 4.4 Process rules
- **Branching:** `main` never receives direct commits. `milestone_X` branches from `main`. Features: `milestone_X/feat-[JIRA_ID]-[3-5-word-description]`, merged to `milestone_X` when tests pass; `milestone_X` merges to `main` at sprint end.
- **Jira:** Epic per module, Story per functional requirement, Task per atomic work, Bug for defects. Estimates and logged time, divided fairly.
- **GitHub:** every story linked to a PR; each member opens ≥ 1 PR and reviews ≥ 1 other.
- **Confluence:** design and milestone reports, formal requirements, surprise-requirement design changes.
- **Testing:** test cases before implementation; JUnit 5 + Mockito + Testcontainers (runs in CI; locally it needs Docker, or point the tests at a local PostgreSQL) + JaCoCo; CI fails below **60% backend coverage**; regression suite each milestone.
- **Executable delivery (no Docker Compose):** a **deployed system on AWS** (Spring Boot JAR on a managed host, React build on S3/CloudFront or the same host, Amazon Aurora PostgreSQL-compatible, S3 for files, the AI service on a managed host), deployed by GitHub Actions, plus a **runnable package** (JAR + built web app + a README and run script that uses a local PostgreSQL and a local-disk file store) for a grader's machine. Tests run with `./mvnw verify`. The React Native app is delivered as a build (APK / Expo build) pointing at the deployed API. **Confirm with the doctor that a deployed URL plus a runnable JAR counts as "executable, not IDE run".**
- **Team:** fair split, everyone present and ready to present. **No copying from existing GitHub repos.**
- **Timeline:** the milestone dates are the same as last year's handout (the instructor did not change them). Reports are due before the first lab at 12:00 PM. The **pilot with real classes is planned for the start of next term**; Milestone 2 must be stable before then.

---

## 5. Build Order and Module Catalogue

This section is the single place that says **what each part of the app is, what features it has, and when it is built**. Sections 6-8 list what ships in each version; this catalogue is the source for the details.

**Legend:** `[V1]` `[V2]` `[V3]` = the milestone a feature ships in · `[Future]` = after the course · **(suggested)** = an addition that was not in the team's original list.

### 5.1 Build order

| Phase | Work stream | Starts when | Version |
|---|---|---|---|
| 0 | **Foundations:** repository, branching, CI/CD to AWS, local development setup (native PostgreSQL, local-disk file store), baseline database, coding standards, Jira/Confluence, and **technical spikes** (shared editor, PDF annotation, drawing canvas, lecture ingestion + RAG, text-to-speech voices, AI provider, AWS deployment path) | Day 1 | V1 |
| 1 | **Landing page + design system:** colors, typography, components, layouts every later page reuses | After 0 | V1 |
| 2 | **Accounts, routing, and security:** sign up/in, roles, guards, protection | After the design system has its tokens and form components | V1 |
| 3 | **Student workspace:** 3a shell and navigation → 3b My Classes → 3c Courses, Exams and Planner → 3d Study Room → 3e Sheet Solver & Organizer → 3f Note Taker → 3g Project Management → 3h main student dashboard (last, because it summarizes the others) | After 2 | Thin slices in V1, deeper in V2 |
| 4 | **Admin and special dashboards:** admin console, moderator dashboard, class leader dashboard | Roles from phase 2; runs in parallel with 3 | Admin + thin leader tools in V1, full in V2 |
| 5 | **Community and AI injection:** class chat, spaces, resources, squads, automation, and the AI features built on the AI track (intake assist, quizzes, hints, AI lessons, voice) | After 3 and 4 (the AI track feeds in) | V2, then V3 |
| DB | **Database design and architecture** (continuous track): every phase delivers its ERD slice, migrations, API contract, and architecture update before its coding starts | Alongside every phase | All |
| AI | **AI foundations** (parallel track): lecture ingestion, RAG index, lesson-generator and voice prototypes on sample lectures, evaluation set | Week 1, independent of the student pages | Prototype during V1, shipped in V2 |

**Rules of the order**
- Build **one thin vertical slice per module first** (screen + API + table + test), then deepen it. Every phase ends with something demoable.
- Phase 3b (My Classes) needs a minimal "leader posts a sheet" that belongs to phase 4. Build that thin piece inside 3b and the full leader dashboard in phase 4.
- The rich-text editor, PDF/file viewer, and drawing canvas are used by the Study Room, Note Taker, Sheet Solver, and Project Management. **Build each once, as shared workspace components, in phase 1 or at the start of phase 3** (suggested), not once per module.
- The main student dashboard (3h) is built last because every card on it comes from another module.

### 5.2 Module catalogue

#### Module 1: Landing page & design system (phase 1)
**Purpose:** the public face of Rafiq, and the visual rules every later page follows.

*Landing page*
- [V1] Hero in Arabic first (RTL) with an English switch, one clear promise ("your whole class in one app"), and sign up / log in buttons.
- [V1] Sections: the problem (files and deadlines scattered across chat apps), how it works in three steps (the leader uploads → it syncs to everyone → you plan and study), for students, for class leaders, feature tour (planner, Study Room, sheet solver, notes, projects, class chat), FAQ, privacy and copyright note, footer (contact, terms, privacy).
- [V1] Responsive, fast, accessible, light and dark, basic SEO (titles, descriptions, share image) (suggested).
- [V2] Screenshots or a short demo clip, and a "bring your class" call to action for leaders (suggested).

*Design system*
- [V1] **Tokens:** the Section 14 palette; semantic colors (risk green/yellow/red always paired with an icon or label, never color alone); Arabic + Latin type scale with OFL fonts; spacing, radius, shadows; motion that respects reduced-motion; light/dark.
- [V1] **RTL-first rules:** mirrored layouts and icons, mixed Arabic/English text, numeral style setting.
- [V1] **Components:** buttons, inputs, selects, date/time pickers, tabs, cards, tables with search/filter/pagination, modals and drawers, toasts, badges, progress bars, avatars, file dropzone, empty states, skeleton loaders, error pages (403/404/500).
- [V1] **Layout templates:** public page, auth page, app shell (sidebar + top bar), dashboard grid, full-screen workspace (for the Study Room and notebook).
- [V1] **Shared workspace components** built once: rich-text editor, PDF/file viewer, drawing canvas (suggested).
- [V1] A style-guide page showing every component, with an automated accessibility check (suggested).
- [V2] The same tokens exported to React Native.

#### Module 2: Accounts, routing & security (phase 2)
- [V1] Sign up and sign in with Google or username + password; sign out; remember me.
- [V1] Profile setup after the first login: name, university, faculty, year, courses (can be skipped and finished later).
- [V1] Roles: Student, Class Leader, Moderator, Admin (scoped grants, Section 3). The hardcoded admin is seeded from environment variables and forced to change the password on first login.
- [V1] **Routing:** public routes (landing, login, sign up), protected routes, role-based guards, redirect after login to the right home (student → Today, leader → class dashboard, admin → admin console), return to the page the user wanted, 403 and 404 pages.
- [V1] **Security basics** (Section 12): hashed passwords, JWT with refresh, input validation, CORS/CSRF settings, rate limits and backoff on login, audit log of sign-ins and role changes.
- [V1] Account settings: language, theme, accessibility, delete my account and all data. [V2] Export my data.
- [V2] Password reset by email, email verification (Google-verified accounts first), session list with "sign out everywhere". [V3] University-email verification (a list of allowed domains per university, kept as site data).
- [Future] Two-factor sign-in (suggested).

#### Module 3: Student shell & main dashboard (phases 3a and 3h)
*Shell (built first)*
- [V1] Sidebar with every student workspace (Dashboard, My Classes, Courses & Exams, Planner, Study Room, Sheets, Notes, Projects, later Community), top bar (quick add, notifications bell, profile menu, language, theme), mobile bottom navigation.
- [V1] Quick add from anywhere: task, note, sheet, study session.
- [V1] **Student / Leader mode switch** for class leaders: a leader is a student first and keeps his own plan, Study Room, and notes (suggested).
- [V1] First-use empty states that tell the student what to do next.
- [V2] Notification center; global search across tasks, sheets, lectures, notes, and projects.
- [V2] Subject filter ("show me only Databases") that applies across every page (suggested).
- [V3] Keyboard shortcuts and a command palette (suggested).

*Main dashboard (built last)*
- [V1] Cards: today's tasks, next deadlines, new class sheets, **continue where you left off** (last lecture, note, or problem), study time today and this week, exam countdowns, quick actions (add task, start a focus session, open the Study Room).
- [V2] Top-risk exam, today's plan, overload warning, class updates (old → new), project tasks due, exam readiness snapshot.
- [V3] Choose, hide, and reorder cards (suggested).

#### Module 4: My Classes & Class Vault (phase 3b; the leader side is in module 11)
*Student side*
- [V1] Join a class with the leader's code or link; pending state until accepted; leave a class; belong to more than one class, for example a main section and an elective (suggested).
- [V1] Class page: subjects, sheets and lectures by subject, deadlines, member count.
- [V1] A sheet the leader posts appears in every member's Sheets list and Planner automatically.
- [V1] Lectures and files open in the Study Room (PDF) or as links.
- [V2] **Class feed:** new and changed items; an edit shows old → new; "new" badges; **Hide** an item from my plan with Undo.
- [V2] Class calendar of deadlines, pinned announcements, version history of replaced files, search and filters inside the vault, mute per subject.
- [V2] Class chat (module 13).
- [V3] Offline downloads of vault files.

*Thin slice for Milestone 1:* request leader role → admin approves → create class → join with code → leader posts a sheet → members see it in their list.

*Personal mode (a student with no class yet)*: Rafiq must be useful on day one, even before the class joins.
- [V1] **Course catalog:** choose university → faculty → year and tick your courses (site data kept by admins, with typical credit hours and grade weights as templates) instead of typing everything.
- [V1] Add exams, deadlines, and sheets by hand; the Planner, Today view, Study Room (own PDFs), notes, and projects all work without a class.
- [V1] **First-session goal:** within two minutes the student sees a real Today view (pick courses → add one exam → see the countdown and tasks).
- [V1] **Invite your leader:** a share link with a short pitch page ("your class in one app") that a student can send to his class leader (the growth loop).
- [V2] **Upload your own lecture** to the Study Room and get an AI lesson and quizzes from it, so a student with no class still gets the flagship feature. Paste a message or a photo of a sheet and let intake assist fill it.
- [V2] **Start a class yourself:** request the leader role from the same screen (suggested).
- [V2] **Joining later merges, it does not duplicate:** when the student joins a class, his personal sheets and exams that match class items (same subject, title, deadline) are linked to them and keep his progress.

#### Module 5: Courses, Exams & Grades (phase 3c)
- [V1] Subjects with credit hours; exams with date and grade weights; exam countdown list.
- [V2] Instructor and course code, semester; exam time, place, and duration; **syllabus topics per exam** with a checklist (feeds readiness); weekly timetable with clash detection.
- [V2] **Grade tracker:** scores per component (quiz, midterm, lab, project), running total, "what do I need on the final to reach X?", and the credit-hour GPA calculator.
- [V2] Exam-day checklist: when to leave, what to bring, where (suggested).
- [V3] Semester history and cumulative GPA (suggested).

#### Module 6: Planner & Reminders (phase 3c)
- [V1] Tasks with title, subject, priority, deadline, and effort; sheets create tasks; **Today view** (due and overdue); in-app reminder banner; study session log with timer; weekly study chart.
- [V2] Week and month calendar with drag to reschedule; subtasks; recurring tasks; "just 5 minutes" mode; energy toggle.
- [V2] **Study time:** weekly study goal, preferred study hours and days off, study blocks placed in the free time that is left, planned vs actual view.
- [V2] **Non-negotiables:** meals, commute, family, and custom blocks such as prayer or work, planned around first.
- [V2] Exam-fate risk matrix, daily plan generator, auto re-plan that shows what moved, overload (rescue) view, crunch-week detection (Section 10).
- [V2] Escalating reminders (arrival notice → start-today nudge → final warning with a minimum plan), push then email, quiet hours, snooze, repeat limit; wording never shames.
- [V3] Weekly review summary; calendar export (ICS / Google Calendar) (suggested); offline plan.

#### Module 7: Study Room (phase 3d)
**Purpose:** the student's workspace for a lecture or topic: open it, read it, write on it, add your own explanation, and save everything together to revise later.

*Open and read*
- [V1] Lecture library by subject (from the class vault plus the student's own uploads and links); open a PDF with page navigation and zoom; web and video links open as link cards.
- [V1] **Split view:** lecture on one side, notes on the other, resizable; full-screen focus mode.
- [V2] Search inside the lecture, outline and thumbnails, bookmarks, reading progress per lecture, last page remembered.
- [V3] OCR for scanned slides and photos.

*Write*
- [V1] Typed notes beside the lecture; **link injection:** paste a link and keep it in the workspace with a title and a note.
- [V2] Rich notes: headings, lists, checklists, tables, code blocks, math formulas, images and screenshots.
- [V2] Notes **anchored** to a page or selected text ("page 12" opens that page); highlights in colors and categories (definition, important, exam, confusing).
- [V2] **My explanation** blocks: the student's own words next to the slide, clearly marked as theirs.
- [V2] **Paste from other resources** with an automatic source tag (link, title, date) and a quoted style, so copied text is always recognizable and attributable.
- [V2] Video links with timestamped notes (suggested); link a note to a problem, sheet, or exam topic (feeds readiness).

*Pen tools*
- [V2] Draw and write on the pages with a pen, finger, or mouse: pen (pressure where available), highlighter, eraser, colors and thickness, shapes and lines, text boxes, sticky notes, lasso select and move, undo/redo, pan and zoom, palm rejection on tablets. It is the **same canvas as the Problem Notebook**; strokes are stored as data per page.
- [V3] Export the lecture with its annotations as PDF; replay.

*Save and revise*
- [V1] Autosave; the workspace reopens where the student left off; study time spent in the room is logged to the Planner.
- [V2] Everything for one lecture (notes, highlights, strokes, links, bookmarks) lives in one **workspace**, with version history.
- [V2] **Revision mode:** one page with your highlights, "confusing" marks, and own explanations; mark each as revised; a "needs review" list for the Planner; revision reminders after 1, 3, and 7 days (suggested).
- [V2] Flashcards from highlights (manual); quick quiz on this lecture (quiz generator).
- [V3] Export notes to PDF or Markdown; share a workspace read-only with a friend or squad (suggested).

*AI Professor and helpers (full design in Module 14 and Section 10.12)*
- [V2] **Ask this lecture:** chat with the lecture; answers use retrieval over the lecture and the student's own workspace and cite the page.
- [V2] **AI lesson:** the app reads the lecture, understands its structure, refines it, and turns it into a **slide-based lesson** (title, key points, code blocks, images or diagrams, a speaker script, a checkpoint question per section) that the student steps through and saves in the workspace.
- [V3] **Voice professor:** the lesson is narrated step by step with a natural voice (Arabic and English, Egyptian Arabic as a goal), synchronized with each reveal, with pause, repeat, slower, "explain it differently", and "go deeper".
- [V3] Explain selected text, summarize, Arabic ↔ English glossary (suggested), flashcards from the lecture, feedback on the student's own explanation (suggested).
- Every AI output is labelled, grounded in the lecture, and kept only if the student saves it.


**Rules:** private by default; no graded solutions; copied text always carries its source.

#### Module 8: Sheet Solver & Organizer (phase 3e)
*Organizer*
- [V1] Sheets with subject, deadline, problem count, difficulty, and source (leader or personal); list with filters by subject, deadline, and status; sheet progress.
- [V1] Problems with status (not started / working / stuck / done / checked) and minutes spent.
- [V2] Board view by status, sort and search, tags, archive by semester, "revise later" flag, link to the lecture or topic the problem needs (suggested).
- [V2] Class difficulty per sheet: the leader's tag plus median minutes and stuck rate (aggregates only).

*Solver*
- [V2] **Problem notebook:** one workspace per problem with the same pen tools and text boxes, multiple pages, and the timer and status on the same screen.
- [V2] Attempts and **mistake log**: what you tried and why it failed (private), plus a final-answer field.
- [V2] When stuck: hint ladder (nudge → method → first step), ask the squad (status only), move it later in the Planner, note it for office hours (suggested).
- [V2] Revision list: problems marked wrong or "revise later" feed the Study Room revision mode.
- [V3] Export a solved sheet as PDF; notebook on mobile and tablets with stylus.

**Rules:** solutions stay private; squads see status only.

#### Module 9: Note Taker (phase 3f)
**Purpose:** all notes that are not tied to one lecture, using the same editor as the Study Room.
- [V1] Quick note from anywhere; notes organized by subject; search; pin; Arabic and English mixed in one note (direction follows each paragraph).
- [V2] Rich editor: headings, lists, checklists, tables, code blocks with highlighting, math formulas, images, links, markdown shortcuts, autosave.
- [V2] Notebooks and tags; links from a note to a subject, lecture page, problem, exam topic, or project, with backlinks (suggested).
- [V2] Templates: lecture notes, Cornell, formula sheet, mistake log, exam cheat sheet (suggested).
- [V2] Trash with restore, version history, export to Markdown.
- [V3] Voice notes, attachments, export to PDF, AI cleanup and summary.

**Same engine:** a note in the Study Room is a note with an anchor (lecture + page), and it also shows up here.

#### Module 10: Project Management (phase 3g)
**Purpose:** course projects and personal projects (including this one), with deadlines feeding the Planner.
- [V2] Projects with title, course, dates, and status; templates (course project, report, presentation, revision plan) (suggested).
- [V2] Board (Backlog / Doing / Review / Done, custom columns) and list view; tasks with description, subtasks, labels, due date, estimate, and links.
- [V2] Milestones with dates and progress %, deliverables checklist.
- [V2] Project tasks and milestones appear in the Planner with reminders.
- [V2] Project notes and meeting notes (Note Taker); decisions log.
- [V2] **Team projects:** invite classmates from your class or by link, owner/member roles, assignees, comments and mentions, activity feed (they reuse the class membership and authentication already built).
- [V3] Workload per member, timeline, and burndown (suggested).

**Scope note:** team boards reuse classes, roles, and notifications, so they ship with the personal boards in V2.

#### Module 11: Admin & special dashboards (phase 4)
*Admin console*
- [V1] Users list with search and filters, promote to admin or moderator, audit log, site content manager (universities, faculties, courses, templates), feedback inbox, **leader approval queue**, timeline of all logs.
- [V2] Class overview (leader, members, archive, transfer leadership), reports queue, suspend/unsuspend, takedown requests, announcements to everyone or one university (suggested), usage analytics (sign-ups, active users, classes, uploads) (suggested), storage usage (suggested).
- [V3] Feature flags and system limits such as file size and rate limits (suggested).

*Moderator dashboard*
- [V2] Reports queue, hide/restore, mute and lock rooms, review of new course intel cards, log of moderator actions.

*Class leader dashboard*
- [V1] The leader is also a student: one account with a Student / Leader mode switch.
- [V1] Create class, join code, accept requests, publish a sheet (title, subject, deadline, problems, difficulty), add a lecture (PDF or link).
- [V2] Full dashboard: subject folders; upload center for sheets, labs, lectures, and files; paste-a-message with intake assist; preview of what students see; publish, edit (old → new), unpublish, trash and restore; deadline calendar; pinned announcements; members and join requests, co-leaders, rotate the join code; chat moderation tools; "who opened" counts (suggested).
- [V3] Scheduled publishing, bulk import of a semester's files, per-subject templates, analytics, end-of-semester archive and roll-over (suggested), crunch alert when many deadlines land on one day (suggested).
- Everything in a class is published by its leader. Instructors and TAs do not upload directly.

#### Module 12: Automation (phase 5)
- [V2] Rules engine: trigger → condition → action from a fixed catalog, ready-made rules, ask-first by default, log with Undo, on/off switches.
- [V3] More triggers and actions, for example "when a lecture is published, create a revision task" (suggested).

#### Module 13: Class chat & community (phase 5)
- [V2] **Class chat:** a general room plus one room per subject, pinned leader announcements, reply threads, vault items as cards; no DMs; report, delete, mute, lock.
- [V2] Spaces, course intel cards, resource hub with Helped-me votes, sheet squads (status only), moderation.
- [V3] Chat extras: search, mentions, polls (suggested). Voice and live rooms stay frozen (Section 9).

#### Module 14: AI services and the AI Professor (AI track from week 1; ships V2-V3)
**Purpose:** the flagship of Rafiq: an AI that understands a lecture, refines it into a lesson, and teaches it like a professor.

*AI Professor*
- [V2] **Understand:** ingest a lecture (text, images, tables, code, formulas; OCR for scanned pages in V3), keep its page structure, and build a RAG index.
- [V2] **Refine into slides:** generate a structured lesson: sections, slide titles, key points, code blocks, figures cropped from the original pages or generated diagrams, a speaker script per slide, and a checkpoint question per section. Validated against a fixed schema before it is shown.
- [V2] **Lesson player:** step-by-step reveal, back/next, jump to a slide, "show source page", edit a slide, save to the workspace, export to PDF (PPTX later) (suggested).
- [V2] **Conversation:** ask a question at any point; the answer is grounded in the lecture (and optionally the student's notes), cites pages, and says when the lecture does not cover it.
- [V2] **Quizzes** generated from the lesson or lecture with explanations; results feed readiness.
- [V3] **Voice:** narration per slide with synchronized reveal, speed control, repeat, "explain differently", "go deeper", and voice questions (suggested).
- [V3] **Languages:** Arabic, English, and mixed technical terms; the student picks the explanation language (Egyptian Arabic style as a goal, reviewed by native speakers).
- [V3 / Future] Planner assistant ("what should I do tonight?", "why is this exam first?"), notes cleanup, search across my own notes.

*Platform*
- [V2] One AI service behind `AiProvider` (LLM, embeddings) and `SpeechProvider` (text-to-speech); per-user and per-class quotas and a cost cap; lessons and audio **cached per lecture version** and shared inside the class (generated once, not once per student); outputs labelled "generated" with thumbs and a report button; no personal data in logs; an opt-in screen that says exactly what leaves the app; a setting to switch AI off.
- [V2] **Access control in retrieval:** the index respects class membership and privacy, so a student can only retrieve from material he is allowed to open.

*For leaders*
- [V2] Intake assist (paste or upload → pre-filled form, confidence per field); generate the lesson for a published lecture so the whole class gets it. [V3] OCR for photos and PDFs.

*Quality*
- A **golden set** of real lectures and questions; faithfulness checks (every claim traceable to a page); a sample review each milestone with native Arabic speakers; never full solutions for graded work.

**Design:** Section 10.12.

#### Module 15: Platform services (built when first needed)
- Notifications: in-app banner [V1]; web push, mobile push, email, quiet hours, preferences [V2].
- File storage and viewer safety: object storage, signed URLs, type and size checks, malware scan (suggested) [V1 for PDFs; V2 for other files].
- Search: database full-text first [V2]. Audit log [V1]. Background jobs and scheduler [V2].
- Arabic/English and RTL everywhere, accessibility, light/dark [V1].
- Logs, health checks, backups [V1 basic]. Data delete [V1]; data export [V2].
- Deployment: GitHub Actions builds, tests, and deploys to AWS; no Docker Compose [V1].

### 5.3 How the modules connect
- **Subject is the spine:** every sheet, lecture, note, task, project, and exam belongs to a subject; notes, highlights, and tasks can also link to a lecture page, a problem, or an exam topic. One generic link table (`links(source_type, source_id, target_type, target_id)`) (suggested) keeps this simple and lets later modules plug in.
- **Shared building blocks** (built once): rich-text editor, PDF/file viewer, drawing canvas, file dropzone, notification service.
- **Where it runs:** every module on the web. React Native (V2) covers Today, class feed and vault, class chat, Planner, reminders, problem status, quiz, and the Study Room in read-and-type mode; pen tools on tablets in V3.

### 5.4 Depth by version

| Module | V1 | V2 | V3 / Future |
|---|---|---|---|
| 1 Landing & design system | Complete | React Native tokens | Polish |
| 2 Accounts, routing & security | Sign up/in, Google, roles, guards, admin | Reset, verification, sessions | University-email verification, two-factor |
| 3 Shell & main dashboard | Shell, core cards | Smart cards, search, notifications | Customizable cards |
| 4 My Classes & Vault | Thin slice, personal mode | Feed, calendar, versions, merge on join | Offline |
| 5 Courses, Exams & Grades | Subjects, exams, weights | Topics, grades, GPA, timetable | History |
| 6 Planner & Reminders | Tasks, Today, timer | Risk matrix, plan, re-plan, reminders | Review, calendar export |
| 7 Study Room | PDF + notes + links | Pen, highlights, workspace, revision, AI lesson, ask this lecture | Voice professor, export, sharing |
| 8 Sheet Solver & Organizer | Sheets, problem status | Notebook, mistake log, hints | PDF export, tablets |
| 9 Note Taker | Quick notes | Rich editor, links, templates | Voice, AI |
| 10 Project Management | — | Personal and team boards, milestones | Timeline, burndown, workload |
| 11 Admin & dashboards | Admin, approvals, thin leader | Full leader, moderator | Analytics, flags |
| 12 Automation | — | Rules + log | More rules |
| 13 Chat & community | — | Class chat, community | Chat extras |
| 14 AI services | — | Ingestion + RAG, AI lesson (slides + script), ask the lecture, quiz, hints, intake assist | Voice professor, planner assistant, OCR |
| 15 Platform services | Basics | Push, search, jobs | — |

### 5.5 Database and architecture track
- Every phase starts with its **design slice**: ERD, Flyway migrations, API contract (OpenAPI), and component/sequence diagrams for what it builds. The team reviews it before coding.
- Write a short **decision record** for each big choice (for example: how notebook strokes are stored, Aurora vs local PostgreSQL, chat transport, shared link table).
- Keep a running **"changes since proposal"** list for the Design report.
- Each bundle owner delivers their slice; one person reviews consistency across slices (suggested).

---

## 6. VERSION 1 — CORE (Milestone 1: passes every requirement)

**Goal:** the manual version of the whole loop, plus a thin class slice. A student can sign up, join a class, see the leader's sheets, enter courses, exams, and sheets by hand, work in a basic Study Room and Note Taker, and get a working Today view, with secure login, role-based routing, and an admin. The landing page and design system exist before any other screen (build order: Section 5.1).

### 6.1 Accounts & Admin
- ⭐ Google sign up/in. ⭐ Username + password sign up/in.
- ⭐ Hardcoded admin from environment variables, forced password change on first login.
- ⭐ Admin promotes users (to admin or moderator), written to the audit log.
- Profile (name, university, year, time zone) and accessibility (dark/light, font size, Arabic/English, reduced motion).
- Delete my account and all data.
- ⭐ Role-based routing: public and protected routes, guards per role, redirect after login to the right home, 403 and 404 pages.

### 6.2 Courses & Exams
- ⭐ **Subjects** with credit hours.
- ⭐ **Exams** with date and **grade weights** (for example "final = 100%" or "midterm 30 / final 70"). This is the input the risk matrix needs.
- Exam countdown list.
- ⭐ Course catalog: choose university → faculty → year and tick courses (site data from the admin), with typical credit hours and grade weights as templates.

### 6.3 Sheets & Problems
- ⭐ **Sheet** with subject, deadline, number of problems, difficulty (easy/medium/hard), source (manual in V1).
- ⭐ **Problem status** per problem: not started / working / stuck / done / checked, plus minutes spent.
- Sheets list with filters by subject, deadline, and status.

### 6.4 Planner (basic)
- ⭐ **Tasks** with title, subject, priority, deadline, effort. Sheets create tasks.
- ⭐ **Today view:** due today and overdue.
- In-app reminder banner when a deadline is near.

### 6.5 Study
- ⭐ Study session log (manual or timer). Weekly study chart.

### 6.6 Feedback
- Feedback form and admin inbox.

### 6.7 Landing page and design system (phases 1-2)
- ⭐ Landing page and design system as described in Section 5.2 (module 1): Arabic-first RTL, light/dark, shared components.

### 6.8 Student shell and main dashboard (phase 3)
- ⭐ App shell (sidebar, top bar, quick add) and a main dashboard with today's tasks, next deadlines, new class sheets, continue where you left off, study time, and exam countdowns.

### 6.9 Classes, thin slice (phases 3b and 4)
- ⭐ A student requests the class-leader role and an admin approves it; the leader creates a class and gets a join code; students join with the code.
- ⭐ The leader publishes a sheet (title, subject, deadline, problems, difficulty) and a lecture (PDF or link). Every member sees them on the class page, in the Sheets list, and in the Planner.
- ⭐ Personal mode: a student with no class chooses courses from the catalog, adds exams and sheets, and uses the Planner, Study Room, and notes on his own; he can send his leader an invite link.
- Not in V1: edits shown as old → new, class feed, chat, intake assist, the full leader dashboard.

### 6.10 Study Room and Note Taker, basic (phases 3d and 3f)
- ⭐ Lecture library; open a PDF or link; split view with typed notes; link injection; autosave; study time logged to the Planner.
- ⭐ Quick notes by subject with search, Arabic and English mixed.
- PDF upload and viewing stay in V1 because the Study Room and the AI lesson depend on them. Cut order if V1 is tight (last resort): PDF viewer (links only) → notes search → split view → class members list.

### V1 forms and listings

**Forms (15):** sign up · sign in · profile + accessibility · subject · exam + grade weights · sheet · problem status/time update · task · study session · feedback · create class (leader request) · join class (code) · publish class sheet · add lecture (PDF or link) · note

**Listings (12):** Today/tasks · sheets · exams countdown · study history · admin users (with promote) · admin site content (courses, templates) · timeline of all logs · my classes · class page (sheets, lectures, members) · lecture library (Study Room) · notes list · leader approval queue

**Total V1: 27** (requirement: 10). The extra 17 come from the class slice and the basic Study Room and notes; Section 6.10 gives the cut order.

**Tech:** Spring Boot modular monolith, Spring Security (OAuth2 + JWT), JPA/Hibernate, PostgreSQL + Flyway (Amazon Aurora PostgreSQL-compatible when deployed), React (web), object storage for lecture PDFs (Amazon S3; a local-disk `FileStore` for development), PDF.js for the viewer, a rich-text editor for notes (for example TipTap), GitHub Actions (build, test, deploy to AWS), JUnit 5 + Mockito + Testcontainers + JaCoCo.

---

## 7. VERSION 2 — THE REAL APP (Milestone 2; everything in V1, plus)

**Goal:** the loop closes. The leader's uploads sync to every member and update their plan, the planner decides, reminders escalate, the student studies and solves in full workspaces, and the class chat and community work at small scale. (V1 already has the thin class slice and the basic Study Room; this version deepens them.)

### 7.1 Classes & Vault (pillar 1)
- ⭐ **Classes:** a class (university → faculty → year → section) is created by a leader and approved by an admin. Students join with a join code or link from the leader (the leader can accept or reject requests). Joining needs a Google-verified account and the leader's approval (university-email verification comes later).
- ⭐ **Leader dashboard:** one customized place where the leader uploads and organizes sheets, labs, lectures, and files by subject; sets deadlines, problem counts, and difficulty; posts announcements; manages members; and (suggested) appoints co-leaders and sees how many members opened each item.
- ⭐ **Class Vault:** every item the leader publishes is stored once and synced to all members. Sheets and labs become sheets + tasks in each member's schedule with the deadline; lectures and files appear in the vault by subject. Replaced files keep their version history.
- ⭐ **Automatic sync, no approval for students:** published items enter each member's plan directly (sheet + tasks + plan update + reminder ladder).
- ⭐ **Class feed:** every item the leader published or changed, with its fields and file link. When the leader edits a deadline or removes a problem, the change is applied to every member's copy, the feed shows old → new values, and the planner re-plans. A student can **Hide** an item from his own plan, with Undo (the leader's original is not affected).
- ⭐ **Intake assist (the team's NLP/AI model, now helping the leader):** the leader pastes a message (for example an instructor's WhatsApp announcement) or uploads a file, and the model classifies it (sheet, lab, lecture, deadline, update, irrelevant) and pre-fills title, subject, deadline, problem count, and a difficulty guess, with a confidence per field. Handles Arabic, English, and mixed text (keywords such as شيت / واجب / تسليم / ميعاد are only one of its signals). The leader reviews and publishes in one click. Corrections the leader makes are saved as training data. Photos and PDFs through OCR in V3.
- ⭐ **Duplicate merge:** the same item uploaded twice (for example by the leader and a co-leader) merges instead of duplicating.
- **Personal upload:** a student without a class can upload a file or paste a message for himself; the same intake assist fills his own sheet.
- **(suggested)** Items whose fields the model filled with low confidence carry a "check this" badge on the leader's publish screen.
- **Privacy rule:** Rafiq does not read any student's personal channels. Only what a leader publishes or a student uploads is processed and stored.

### 7.2 Planner (pillar 2)
- ⭐ **Exam-fate risk matrix** (Section 10.2): each exam gets a score from its grade weight, readiness, and urgency, shown as a sorted green/yellow/red list.
- ⭐ **Daily plan generator:** first the non-negotiables (meals, commute, family, and any custom block the student adds), then fixed classes, then work placed by risk and deadline in the time left.
- ⭐ **Auto re-plan:** when a task is missed or a sheet is added, the plan is rebuilt, and Rafiq shows what moved (large changes need approval).
- ⭐ **Overload view (rescue):** when total estimated hours exceed available hours, Rafiq shows the shortfall and proposes what to do first, what to shrink, and what to drop, with the reason for each.
- Energy toggle (Low/Medium/High), set by the student, hides heavy tasks on Low.
- Credit-hour GPA calculator ("what do I need to reach 3.0?"). Timetable with clash detection.

### 7.3 Reminders (pillar 3)
- ⭐ **Escalation ladder** per sheet: *arrival notice → start-today nudge at the planned start → final warning with a minimum plan*. Channels: push (web push and mobile push), then email if unopened. Quiet hours, snooze, and a repeat limit. Wording is never shaming.

### 7.4 Automation (pillar 5)
- ⭐ **Rules engine v1:** trigger → condition → action from a fixed catalog, with ready-made rules (for example "when a sheet is added, create review tasks before its exam"). Each rule runs in **ask first** mode by default.
- ⭐ **Automation log:** every run shows *what happened, why, and an Undo button*.
- Rules can be switched on and off.

### 7.5 Study & Solve (pillar 4)
- Full feature lists for the Study Room, Sheet Solver, and Note Taker are in Section 5.2 (modules 7-9). This section lists what ships in V2.
- ⭐ **Problem notebook:** one OneNote-style workspace per problem. The student can **draw and write with a pen, finger, or mouse**, and also place **text boxes** to type. Tools: pen (pressure where available), highlighter, eraser, colors and thickness, shapes and lines, undo/redo, pan and zoom, multiple pages per problem. The timer and status buttons sit on the same screen.
- Strokes are stored as data, so work can be replayed and exported as an image or PDF. No handwriting-to-text promise in the course version.
- ⭐ **Focused-minutes tracking** (timer pauses on marked distraction) and a weekly planned-vs-actual view.
- Subtasks, recurring tasks, and "just 5 minutes" mode.
- ⭐ **Quiz generator:** from a vault item or a topic the student picks, Rafiq generates a short quiz (multiple choice and short answer) with explained answers; results are saved and weak topics feed readiness in the risk matrix.
- ⭐ **Sheet difficulty:** the leader's tag plus the class's median minutes and stuck rate per sheet ("this sheet is hard for your class"); aggregates only, never individual data.
- **Hint ladder:** per problem, hints in three levels (nudge → method → first step), never the full solution; hint use is logged.
- **Notes:** personal typed notes linked to a lecture, sheet, or problem.

### 7.6 Class chat & community (pillar 6)
- ⭐ **Class chat room:** the class's own room inside Rafiq, replacing the WhatsApp group: a general room plus one room per subject, leader announcements pinned (an announcement with a deadline creates a class item through the same publish path), reply threads, vault items attached as cards (files are shared only through the vault). Real-time text; no private DMs; report button; leader and moderators can delete, mute, and lock rooms (for example during exams).
- ⭐ **Spaces:** each class is a space (university → faculty → year → class) with its courses as sub-spaces; course intel cards, resources, and squads hang from them. Students join with the leader's code and the leader's approval.
- ⭐ **Course intel cards:** a verified student who took the course (a senior) writes a short card per course (exam style, topics that always come up, how to pass, common traps). One contributor is enough to make a course useful.
- ⭐ **Resource hub:** books, videos, playlists, tools with a required "why it helped me", duplicate check, and **Helped-me votes** (one per verified student, Wilson-score ranking).
- ⭐ **Sheet squads (2-5 students):** shared per-problem *status only* (never solutions), "I'm stuck on problem 3" requests, group nudges.
- ⭐ **Moderation:** moderators review reported posts and new course intel cards. Report button, hide-first-then-review, rules page (no solutions to graded work, no exam leaks, no pirated files, no ads). Links only; no copyrighted files are hosted.
- **Minors (proposal, to confirm):** class chat is a closed room (approved members only, no DMs, no public profiles, report/mute/lock, leader and moderators) and stays open to every approved member, including students under 18. Open community posting (across classes) needs a self-declared adult (birth year asked at sign-up); younger users read only. Check Egypt's personal-data rules for children with the doctor or a lawyer. See the open decision in 17.3.

### 7.7 Mobile app (React Native)
- ⭐ Core screens on the same API: Today, class feed, class vault (browse and download), class chat, weekly plan, reminders with mobile push, problem status, and quiz. The leader dashboard stays on the web in the course version (suggested); the problem notebook on mobile and tablets follows in V3. (If the schedule is tight, move this block to V3; it is the first thing to cut from V2.)

### 7.8 Accounts & Admin
- ⭐ Password reset and email verification. Reports queue (admin and moderators). Announcements to everyone or one university (suggested). (The admin content manager and leader approval queue already exist in V1.)

### 7.9 Study Room (full) and Note Taker
- ⭐ All `[V2]` items of modules 7 and 9 in Section 5.2: notes anchored to pages, highlights, "My explanation" blocks, source-tagged paste, pen tools on the shared canvas, one workspace per lecture, revision mode, flashcards from highlights, rich editor, templates, links between notes.

### 7.10 Project Management (personal and team)
- ⭐ Personal and team projects: board, tasks, milestones, Planner links, invites from the class, roles, assignees, and comments (module 10).

### 7.11 AI Professor and RAG (pillar 4)
- ⭐ Ingestion + RAG index for every lecture (class lectures and a student's own uploads), with access control.
- ⭐ **Ask this lecture:** grounded chat with page citations.
- ⭐ **AI lesson:** the lecture refined into a slide-based lesson with a speaker script, code, figures, and checkpoint questions; a lesson player with step-by-step reveal; saved to the workspace; cached per lecture version and shared inside the class.
- ⭐ Quiz generator on lessons and lectures; hint ladder; intake assist for leaders.
- Voice narration is in V3 (pull it into V2 if the speech spike shows it is cheap).
- Details: Module 14 and Section 10.12.

### V2 new forms and listings

**New forms (20):** password reset · verify email · edit published item · announcement · non-negotiables setup · automation rule · problem notebook page · Study Room annotation/highlight · generate quiz · generate AI lesson · ask-the-lecture message · add resource · course intel card · create/join squad · report content · chat message · project · project task · invite to project · project comment

**New listings (18):** class feed · class vault · class members and join requests · leader dashboard · class chat room · risk matrix · weekly plan/calendar · automation log · notifications · quiz history · lesson library · resource hub · course spaces + intel cards · squads · reports queue · project board · project members · revision list

**Total V2: 27 + 38 = 65** (recount in the design phase)

**Tech adds:** Spring WebSocket (STOMP) for chat, a shared drawing canvas component for the Study Room and Problem Notebook, a drag-and-drop board library for projects, object storage for all vault files (Amazon S3, short-lived signed URLs), an AI service (Python for document parsing, OCR, and evaluation; the Java/Python split is decided in the spike) with an LLM provider behind `AiProvider`, **pgvector** on Aurora PostgreSQL for the RAG index (verify that the engine version supports it), a text-to-speech provider for the voice in V3, Spring Scheduler/Quartz, Web Push (VAPID) and mobile push (FCM/Expo), React Native, canvas drawing (HTML canvas with Pointer Events on web; Skia or a similar library on mobile), optional Redis (chat fan-out, rate limits).

---

## 8. VERSION 3 — SELECTIVE (Milestone 3: surprise requirement first, then this order)

1. ⭐ **Voice professor:** narrated step-by-step lessons (synchronized reveal, speed, repeat, "explain differently", "go deeper", voice questions), Arabic and English, an Egyptian Arabic voice as a goal. (If the speech spike is easy, pull this into V2.)
2. ⭐ **Intake assist upgrades and OCR:** PDFs and photos of sheets, scanned slides, mixed Arabic/English text, retraining on the corrections leaders make.
3. ⭐ **Notebook and Study Room on mobile and tablets** with stylus support, plus replay and export (image/PDF, lecture with annotations, lesson to PPTX).
4. ⭐ **Offline-first for students and leaders** (Section 10.11): downloaded lectures, vault items, notes, and plan; an offline edit queue; leader drafts offline.
5. **Planner and study assistant:** "what should I do tonight?", "why is this exam first?", weekly review, calendar export (ICS / Google Calendar).
6. **Leader tools v2 (suggested):** analytics (who opened what), scheduled publishing, bulk import of a semester's files, per-subject templates, end-of-semester archive.
7. **Project extras (suggested):** timeline, burndown, workload per member.
8. **Chat extras (suggested):** search, mentions, polls.
9. **Shared workspaces (suggested):** share a Study Room workspace read-only with a friend or squad.
10. **University-email verification** and two-factor sign-in (suggested).

**New forms/listings (7):** notebook/workspace export · notebook replay · bulk import · leader analytics · project timeline · shared workspace · voice and language settings

**Total V3: about 72**

---

## 9. Frozen Packs (documented, not built in the course)

These stay out of V1-V3 so the core stays small. The architecture must not block them. Each can return as a pack that **feeds the planner** instead of being a separate module.

| Pack | Reorganized idea | Condition to unfreeze |
|---|---|---|
| **Body & Health** | Gym, health stats, medications, food and water as optional planner inputs, not separate trackers | Core loop is stable and students ask for it |
| **Life admin** | Student budget, upcoming fees, career/CV, portfolio export | Core loop is stable and retention data exists |
| **Focus Coach (camera)** | On-device fatigue/focus/posture signal as an *input method* for focused-minutes tracking | Doctor approves extra tech; consent flow reviewed |
| **Food photo / lab OCR** | OCR reused as an input method for sheets and schedules first; food/lab uses come last | OCR is already running for intake |
| **Voice/live rooms, forums, mentor program** | Social layers on top of class chat, squads, and course spaces | Community has real users and moderators |
| **External channel connectors** | Telegram, Google Drive, Gmail intake for classes whose leader will not move to Rafiq (read-only, per-channel consent, in-memory processing) | The pilot shows low leader adoption, and each route and its terms are confirmed |
| **Business (V4)** | Billing, SSO, marketplace, institution dashboards, Kubernetes | After the course |

---

## 10. Key Designs

### 10.1 Class publishing and intake assist
```
leader fills the form, pastes a message, or uploads a file
        → (optional) intake assist service: classify (sheet / lab / lecture / deadline / update / irrelevant) → pre-fill fields + confidence
        → leader reviews and publishes
        → class_items (PUBLISHED) → fan-out to each member: sheet + task + plan update + reminder ladder
        → class feed (old → new on edits; Hide / Undo for each student)
```
- **Membership model:** a student joins a class once; items belong to the class, and each member gets his own copies (tasks, status, time) so personal progress stays private.
- Tables: `classes(id, university_id, faculty_id, year, name, join_code, status)`, `class_members(class, user, role, status)`, `class_items(id, class, subject, kind, title, file_ref, extracted JSON, confidence, version, status, published_by)`, `class_item_versions(item, version, old_json, new_json)`, `member_item_state(user, item, hidden, task_id)`. Status: `PUBLISHED / EDITED / REMOVED`.
- **Fan-out (suggested):** one item row, per-member tasks created by an asynchronous, idempotent job, so a class of 300 does not block the leader's publish.
- Duplicate key: class + subject + normalized title + deadline. Edits create a new version with old/new values stored for undo.
- **The model's output is restricted to a fixed schema.** Pasted text and files are **untrusted data**: they never choose actions, tools, or recipients; they only fill proposed fields that the leader reviews.
- **Model plan:** rules and keyword patterns as a baseline, then a trained classifier/extractor evaluated on a labelled set of real (consented, anonymized) leader messages and sheets. Leader corrections become new training data. Report precision/recall in the design and milestone reports.

### 10.2 Exam-fate risk matrix
```
risk(exam) = gradeWeight × (1 − readiness) × urgency
urgency    = 1 / (1 + daysLeft / 7)          (grows as the exam gets closer)
```
- **gradeWeight:** share of the course grade the exam decides (from the exam form).
- **readiness (0-1):** (suggested) a blend of sheet completion on linked topics, quiz results on those topics, and the student's own rating. Self-rating alone is the weakest input, so show readiness as an estimate.
- **Output:** a sorted list with green/yellow/red and a plain sentence ("Databases: high risk, 18 days left, 40% of linked sheets done").
- For do-or-die courses, auto-create spaced review tasks at 14/7/3/1 days before the exam.
- Plain rules, fully explainable.

### 10.3 Planner and overload view
1. Place non-negotiables, then fixed classes.
2. Order remaining work by `priority = risk(exam) × deadlineUrgency`, then by effort.
3. Fill free slots; respect the energy filter.
4. **Overload:** if needed hours > free hours, compute `valuePerHour = marksAtStake × expectedGain / estimatedHours` and propose: do first / shrink / drop, with reasons. The student can accept or edit.
5. **Re-plan** on missed task, new sheet, or changed deadline; show a before/after diff.
6. **Estimates:** each task has an estimated duration; (suggested) Rafiq compares estimates with actual time per problem and corrects future estimates for that student.

### 10.4 Reminder ladder
| Step | When | Channel order |
|---|---|---|
| Arrival | Sheet added | In-app, push |
| Start-today | At the planned start of the work | Push, then email |
| Final warning | Deadline minus a workload-sized margin, with a minimum plan | Push, then email |
- Quiet hours, snooze 10 min, max 3 repeats per step, "stop for this sheet" option. Never shames; skipping changes nothing.

### 10.5 Automation rules
- **Triggers (fixed list):** class item published, sheet changed, task missed, day ended with unfinished work, exam added, crunch week detected.
- **Actions (fixed list):** create task, move task, propose re-plan, send reminder, create review tasks.
- **Safety:** allowlist only, validated inputs, per-day rate limit, `automation_runs(rule, trigger, action, reason, undo_payload)`, undo within 24 hours, ask-first default.

### 10.6 Solve-in-app (problem notebook)
- Per problem: a notebook with pages. `problem_attempts(problem_id, status, minutes, updated_at)` and `notebook_pages(attempt_id, page_no, strokes_json, text_boxes_json, updated_at)`.
- Input: pen, finger, or mouse through Pointer Events on web (pressure and tilt where available) and the native touch/stylus APIs in React Native. Strokes and text boxes are stored as JSON; export as image or PDF.
- Autosave on every stroke batch; undo/redo kept on the client.
- No handwriting recognition promised. The "stuck" status triggers squad "I'm stuck" requests.

### 10.7 Community and chat design rules
- Everything must work with a handful of users: course intel from one senior, helped-me votes need no minimum, squads need 2 people.
- Typed posts, no DMs, no infinite feed, no follower counts, finite pages, sorted by helpfulness. Class chat is a room with paged history, not a DM system.
- Academic integrity: no graded solutions, no exam leaks, no pirated books. The Class Vault hosts only files the leader is entitled to share (instructor-provided sheets and labs, the class's own notes); every file shows who uploaded it; instructors can ask for takedown. What is allowed for lecture slides is an open decision (17.3).
- Moderators review reports and new intel cards; every moderator action is logged.

### 10.8 Class chat
- `chat_rooms(class, kind: general | subject | announcements, subject_id)`, `chat_messages(room, user, body, reply_to, attached_item, created_at, status)`.
- Transport: Spring WebSocket (STOMP); the JWT is checked at connect and **class membership is re-checked on every subscribe and send**; history loads in pages from the database; polling fallback if the socket drops (suggested).
- A leader announcement can carry a deadline and then creates a class item through the same publish path as the dashboard.
- Moderation: report, hide-first-then-review, leader and moderators can delete, mute, and lock a room; per-user rate limits; link filtering; no DMs; no file uploads inside chat (files go through the vault).
- Mentions and announcements use the same notification channels as reminders; rooms can be muted.

### 10.9 Study helpers (quiz, hints, difficulty)
- **Quiz generator:** input is a vault item or topic the student can open; output is validated against a fixed JSON schema (question, options, answer, explanation); stored in `quizzes` and `quiz_attempts`; weak topics feed readiness (10.2).
- **Hint ladder:** three levels (nudge → method → first step), never the full solution for graded work; each use is stored in `hint_log`.
- **Notes:** `notes(user, linked_item_or_problem, body)`, typed, private.
- **Difficulty (suggested):** leader's tag + class median minutes + stuck rate per sheet, shown only when enough members have logged data; never individual data.
- **Quality:** generated content is labelled, has thumbs up/down and a report button, and is spot-checked on a sample each milestone. The AI provider sits behind an `AiProvider` interface; the choice is an open decision (17.3).
- The model never selects actions, tools, or recipients; it only sees material the student is allowed to open.


### 10.10 Merge rules: leader edits vs student progress (suggested; confirm in the design phase)

| Leader change | What happens to every member | What the student keeps |
|---|---|---|
| Deadline changed | Tasks update, reminders reset, the planner re-plans, the feed shows old → new | His priority overrides and pinned blocks, all progress |
| Problem count increased | New problems appear as "not started" | All statuses, time, notes |
| Problems removed | They leave the plan and the sheet progress but are archived ("removed by the leader") | Time, notes, and notebook pages |
| Problem text edited | The edit shows in the feed | Status and notebook pages |
| Sheet already done, deadline moved | It stays done; it reopens only if new problems were added | The done state |
| File replaced | A new version is created; the AI lesson is regenerated for it, the old lesson is kept | Annotations stay on the version they were made on, with a "lecture updated" banner and a best-effort move to the same page of the new version |
| Item unpublished or deleted | Hidden from plans and feeds (soft delete; the leader can restore for 30 days) | His own notes, highlights, and copies |
| Leader and co-leader edit the same field | Last write wins per field with a version check; the feed shows both edits | Everything personal |

**Ranking rule:** plan order = risk score (10.2) adjusted by deadline and the student's own pins. A student's pins and overrides always beat the automatic rank. A new difficulty tag changes the time estimate but never moves a pinned block.

### 10.11 Offline and sync
- **Scope (V3):** offline *read*: plan, tasks, sheets, downloaded lectures and vault items, lessons (with downloaded audio), notes, workspaces. Offline *write*: tasks, problem status and time, notes, highlights, strokes, study sessions, and for leaders **drafts** of uploads and announcements. Publishing needs a connection.
- **Mechanism:** a local store (web: IndexedDB through a service worker; mobile: SQLite) plus an outbox of operations with ids; the server applies them idempotently.
- **Conflicts:** status and fields use per-field last-write-wins on sync; strokes are append-only and never conflict; text uses version history and keeps both copies if two devices edited the same paragraph (suggested); items the leader published always take the server version, while a student's offline edits to his own copies are kept.
- **Students and leaders:** a leader is also a student, so he gets the student offline features plus the draft queue.
- Show a clear sync status (offline / syncing / conflict) and never drop an edit silently. Cap the storage per device. AI features need a connection, except already-downloaded lessons.

### 10.12 AI Professor pipeline
```
lecture file (leader or student upload)
  → ingestion: text, images, tables, code, formulas per page (OCR in V3); keep page and position
  → structure: sections, topics, definitions, examples
  → RAG index (chunks + embeddings in pgvector, tagged lecture / version / class / owner)
  → lesson planner (LLM, fixed JSON schema): sections → slides: title, key points, code,
      figure refs (page crops) or diagram source, speaker script, checkpoint question, source pages
  → validation: schema, every claim has source pages, length limits, language
  → lesson stored per lecture version, shared inside the class
  → player: step-by-step reveal · Ask (RAG answer with citations) · quiz · [V3] voice: text-to-speech per slide, cached audio, synchronized reveal
```
- **Access control:** index entries carry class and owner; every query is filtered server-side by membership.
- **Untrusted text:** lecture text is data in the prompt, never instructions; output is validated; the model cannot call tools that change data.
- **Cost control:** generate once per lecture version and cache; per-user and per-class quotas; a smaller model for drafts and a stronger one for the final lesson (suggested); a monthly cap.
- **Grounding:** answers cite pages; if the lecture does not cover a question the answer says so (general knowledge only if clearly labelled).
- **Language:** the student picks the lesson language; code and technical terms stay in English; Arabic wording is reviewed by native speakers.
- **Evaluation:** a golden set of lectures and questions, faithfulness and coverage checks, a human sample review each milestone, thumbs up/down tracked.
- **Privacy:** opt-in; the screen states what is sent to the provider (lecture text and the question) and what is stored; check each provider's terms on training use.
- Providers sit behind interfaces so the choice can change after the spike.


---

## 11. Architecture and Tech Stack

**Components:** React web app · React Native mobile app · Spring Boot API (modular monolith, one package per module) · WebSocket chat gateway inside the Spring app · Amazon Aurora PostgreSQL-compatible database (with pgvector for the RAG index; a local PostgreSQL for development) · object storage for the vault (Amazon S3; local disk in development) · scheduler/notification workers · AI service (lecture ingestion, RAG, AI lessons, quiz, hints, intake assist) with an LLM and a text-to-speech provider behind `AiProvider` and `SpeechProvider`.

| Layer | V1 | V2 | V3 |
|---|---|---|---|
| Frontend | React (web) | + React Native app, leader dashboard, class chat UI, canvas notebook | + mobile/tablet notebook, offline sync |
| Backend | Spring Boot, JPA, Security | + classes and vault, fan-out, WebSocket chat, scheduler, rules engine, web + mobile push | + leader analytics, bulk import |
| Database | PostgreSQL + Flyway (Aurora when deployed) | + JSONB for class items, rules, notebook pages; object storage for files | same |
| AI / NLP | none | AI service: ingestion + RAG, intake assist, quiz generator, hints, AI lessons (slides + script) | + voice professor, OCR, retraining from leader corrections |
| DevOps | GitHub Actions (build, test, deploy to AWS) | + Testcontainers in CI, S3 buckets per environment | + dependency scanning |

**Core tables:** `users, roles, profiles, subjects, exams, grade_weights, sheets, problems, problem_attempts, notebook_pages, tasks, plan_blocks, classes, class_members, class_items, class_item_versions, member_item_state, chat_rooms, chat_messages, reminders, notification_log, push_subscriptions, device_tokens, automation_rules, automation_runs, study_sessions, non_negotiables, quizzes, quiz_attempts, notes, note_links, lectures, lecture_workspaces, annotations, highlights, flashcards, files, projects, project_tasks, milestones, grades, grade_components, timetable_entries, links, hint_log, course_intel, resources, resource_votes, squads, squad_members, role_grants, reports, mod_actions, feedback, audit_log`; site data: `universities, faculties, courses, rule_templates`.

**Design patterns:** Strategy (planner algorithms, intake extractors), Observer (reminders, automation triggers, chat events), Factory (event/trigger types), Adapter (web push / mobile push / email behind one `NotificationChannel`; S3 / local disk behind `FileStore`; LLM, embedding, and speech providers behind `AiProvider` / `SpeechProvider`), Command (undo for automation and class-item edits), Builder (daily plan), Repository, Facade.

**Surprise-requirement readiness:** trigger/action catalogs, item sources (leader publish, personal upload), notification channels, file stores, and AI providers are plug-in points, so a sudden requirement should touch one module. Keep 15-20% of Milestone 3 free.

**Non-functional requirements (start list)**
| ID | Requirement |
|---|---|
| NFR-SEC | Section 12 |
| NFR-PRIV | Rafiq reads no personal channels; only what leaders publish or students upload is processed and stored; sensitive data encrypted, exportable, deletable |
| NFR-A11Y | WCAG 2.2 AA |
| NFR-I18N | Arabic RTL + English, Egyptian-friendly wording |
| NFR-PERF | Main screens < 2 s on a mid-range phone; plan generation < 3 s for 50 tasks; notebook stroke latency feels immediate; chat messages delivered < 1 s; a leader's publish reaches 300 members' plans within 30 s |
| NFR-REL | Reminders fire within 60 s of schedule; one retry on failure; channel fallback if unopened |
| NFR-INTAKE | (suggested) Intake-assist accuracy targets set after the first evaluation on the team's labelled test set; the leader reviews before publishing, and every published item can be edited with old → new shown to members |
| NFR-AVAIL | Sheets and plan readable offline (V3) |
| NFR-TEST | ≥ 60% backend coverage; regression suite each milestone |
| NFR-MAINT | Modular packages; no cross-module DB access |
| NFR-SCALE | (suggested) A class of 300 members and 20 classes in the demo; publish fan-out and chat are asynchronous |

---

## 12. Security and Privacy

| Area | Decision | From |
|---|---|---|
| Google sign-in | OAuth2/OIDC code flow, `state` + `nonce`, scopes `openid email profile` | V1 |
| Passwords | Argon2id or BCrypt cost ≥ 12, min length 10, never logged | V1 |
| Tokens | Web: short-lived JWT in memory; rotating refresh token in `HttpOnly; Secure; SameSite=Strict` cookie; never localStorage. Mobile: refresh token in the OS secure store (Keychain/Keystore) | V1 |
| Authorization | Roles (student, moderator, admin) with `@PreAuthorize`; scoped moderator grants via `role_grants`; **owner check on every query** (IDOR); promotions audited | V1 |
| Hardcoded admin | Credentials from env vars; forced change on first login; TOTP later | V1 |
| Input | Bean Validation, parameterized queries, output encoding, upload whitelist + magic bytes + size limit + random names | V1 |
| Web | CORS allowlist, CSRF for the refresh cookie, CSP, HSTS, security headers | V1 |
| Secrets | Env vars or AWS Secrets Manager; only `.env.example` in Git | V1 |
| **Classes, vault, and leaders** | Leader role approved by an admin and scoped by `role_grants`; **membership check on every class query and file download** (IDOR); uploads: whitelist + magic bytes + size limit + malware scan (suggested) + random names, stored outside the web root and served through short-lived signed URLs; join codes rotatable and rate-limited; every leader action in the audit log; takedown process for files | V2 |
| **Intake and AI text is untrusted** | Pasted messages, uploaded files, and class material only fill proposed fields or prompts; model output is validated against a fixed schema; it never selects actions, tools, or recipients; the leader reviews before publishing; quiz and hint generators only see material the student may open | V2 |
| Rate limiting | Login, reset, push, upload, chat messages, join-code attempts (Bucket4j) | V2 |
| Community and chat | Verified email, typed messages, no DMs, link filtering, SSRF-safe link previews, one-vote rules, report/block, WebSocket authenticated per connection and re-checked per room, per-user rate limits, leader/moderator mute and lock, moderator audit log | V2 |
| Privacy controls | Export all data, delete everything, no sensitive data in logs; leaving a class removes the member's copies of its items (not the leader's uploads) | V2 |
| Cloud database | (suggested) Aurora encrypted at rest and in transit, private network access only, secrets from env or a secrets manager, least-privilege DB user, automated backups | V2 |
| Dependencies | Dependabot, OWASP Dependency-Check, Trivy | V2 |
| Process | STRIDE threat model in Design phase, OWASP ASVS L1 checklist, mandatory code review | V1 |

---

## 13. UI / UX

| Topic | Decision |
|---|---|
| Home | **Today screen:** top risk exam, next deadlines, today's plan, new-class-update badge |
| First minute | Onboarding in under 2 minutes: sign in, join your class with the leader's code (its sheets, deadlines, and files arrive on their own), add exam dates and weights. Nothing to set up before the first sheet appears (the blank planner is the failure point) |
| Class feed | One card per item the leader published or changed: title, subject, deadline, problems, file link; changed items show old → new; each student can Hide an item from his own plan with Undo |
| Leader dashboard | One customized page per class: upload area (drop a file or paste a message, fields pre-filled), subject folders, deadline calendar, announcements, members and join requests, who-opened counts (suggested) |
| Class chat | A general room plus one room per subject; leader announcements pinned at the top; reply threads; vault items attached as cards; mute per room |
| Overload view | A plain list: Do first · Shrink · Drop, each with a one-line reason |
| Automation | "Why did Rafiq do this?" on every action; Undo toast instead of confirm dialogs |
| Problem notebook | Full-screen canvas like OneNote: pen, highlighter, eraser, shapes, text box, page strip; status chips and timer in a slim toolbar |
| Look | Dark default plus light, high-contrast, and a calm low-stimulation mode; RTL-first, logical CSS properties, proper bidi |
| Motion | 150-250 ms, respects reduced motion |
| Accessibility | WCAG 2.2 AA, targets ≥ 44 px, full keyboard use, dyslexia font, charts with a table view |
| Usability testing | 5 students per round, SUS ≥ 75, task success ≥ 90%, results in Confluence |

**Signature screens to design first:** Onboarding · Today · Class feed · Leader dashboard · Class vault · Class chat · Risk matrix · Weekly plan · Overload view · Problem notebook · Quiz · Admin console.

---

## 14. Brand (short form)

- **Name:** Rafiq (رفيق), "companion". Check trademark, app stores, domains before committing; keep a backup name.
- **Tone:** warm, calm, never shaming; Egyptian-friendly Arabic, plain English. Sample lines (have a native speaker polish): "ابدأ بخمس دقايق، والباقي هيمشي" · "أنت مش متأخر، أنت في الطريق" · "الراحة جزء من المذاكرة".
- **Companions:** a family of five toon-style 3D characters replaces the old single mascot. Full sheets (looks, personalities, Arabic lines, animations, checklist) are in `rafiq_characters.md`; this section is the summary.
- **Palette:** Nile Teal `#0B7A6E` (primary) / `#0E9F8E` (graphics), Sunrise Amber `#F5A524` (accent), Lotus Lilac `#8B7CF6` (calm), Papyrus `#FAF6EE`, Ink `#101828`, Midnight `#0B1220`. Check every text/background pair for contrast.
- **Licensing:** use only OFL/MIT/ISC/Apache/CC0 fonts, icons, and sounds; use Google marks (and any other brand marks) only per their brand guidelines; generate `THIRD_PARTY_LICENSES.md`. Agree in writing who owns what among the six members and ask whether the university claims student-project IP. Not legal advice.


### 14.1 Companions: Rafiq's Oasis

**Story:** a student's semester is a desert of deadlines. Rafiq built an oasis camp where students rest, plan, and study, and each friend runs one corner of it. As the student works, the oasis grows (palms, lanterns, more camp). Progress is built, never lost: no streak guilt, skipping changes nothing.

| Companion | Meaning | Section of the app | Main color |
|---|---|---|---|
| **Rafiq (رفيق)**, boy | Companion | Onboarding, Today, Squads (guest), anywhere no one else lives | Sunrise Amber `#F5A524` |
| **Malik (مالك)**, boy | King | Planner: risk matrix, weekly plan, Overload view | Nile Teal `#0B7A6E` |
| **Rawi (راوي)**, boy | Storyteller | Course intel cards, resource hub, class vault | Lotus Lilac `#8B7CF6` |
| **Fajr (فجر)**, girl | Dawn | Reminders (escalation ladder) | Coral `#F2784B` (new, check contrast) |
| **Nagham (نغم)**, girl | Melody | Class feed and class chat | Light Teal `#0E9F8E` |

The Problem Notebook has no companion (full-screen canvas); Rafiq may sit in a corner or be hidden.

**Shared rules**
- One chibi humanoid base and one skeleton; only hair, clothes, color, and a fantasy detail change. One outline color for the family (Ink `#101828`). Different hairstyles and skin tones; one character wears a hijab.
- Animations on the shared rig: idle, talk, think, celebrate, encourage, plus a few special clips per character.
- Budget: 10-20k triangles each, Draco-compressed GLB, lazy-loaded per section; must respect NFR-PERF.
- Never shame or nag. Characters can be minimized or muted. Reduced-motion and low-stimulation modes show a still pose with a text bubble only.
- Fallback on React Native: a still pose or a short pre-rendered loop if 3D is too heavy or unstable.
- Sounds (for example Nagham's intake motif) must be CC0 or self-made; models and art are made by the team (see Licensing).
- Arabic lines are drafts in Egyptian-friendly wording and must be reviewed by a native speaker.

---

## 15. Milestone Schedule

| Phase | Deliver | Target |
|---|---|---|
| Proposal | Sections 1, 2, 3, 6 with the form/listing count | V2 committed |
| Design | Full package (FR/NFR, components, interaction diagrams, class diagram, CRC cards), threat model, UI prototypes, AI service plan (intake assist, quiz, hints) | Architecture shows V3 plug-in points |
| Spikes | Weeks 1-2, in parallel with the proposal and design: shared editor, PDF annotation, drawing canvas, lecture ingestion + RAG, text-to-speech voices, AI provider, AWS deployment path | One decision record per spike |
| Milestone 1 | All of V1: landing page and design system, accounts and routing, student shell and dashboard, the thin class slice, basic Study Room and notes, admin; CI with 60% coverage; deployed build + runnable package | **V1 complete** |
| Milestone 2 | All ⭐ of V2 in this order: classes + personal mode + leader dashboard + vault sync + class feed + merge rules → planner intelligence (risk matrix, plan, re-plan, reminders) → Study Room full + Note Taker rich + problem notebook (shared canvas) → ingestion + RAG + ask this lecture + AI lesson → intake assist → class chat → quiz + hints → project management (personal + team) → rules engine + log → React Native core screens → community (course intel, resource hub, squads) | **V2 ⭐ complete** |
| Milestone 3 | **Surprise requirement first**, then V2 leftovers, then V3 in the order of Section 8 | **V2 complete + V3 selected** |
| Pilot | Start of next term with 2-3 real classes (date to set) | Milestone 2 core (classes, vault, sync, planner, chat) stable before the pilot |

**Cut rule (a safety net only; the team plans to deliver everything):** cut from the bottom first (chat extras, leader tools v2, project extras, offline mode, mobile notebook, React Native screens, squads' extras); never cut V1, tests, security, the class loop (publish → sync → plan → remind), or the AI lesson.

---

## 16. Work Bundles (suggestion; assignment decided later)

| Bundle | Phase | Modules |
|---|---|---|
| A | 0-2, 4 | CI/CD to AWS, local dev setup, Landing page + design system, Accounts, routing & security, Admin console and moderator dashboard, audit log |
| B | 3a, 3c, 3h | Student shell, main dashboard, Courses/Exams/Grades, Planner and Reminders (risk matrix, plan, re-plan, overload, scheduler, push), notifications and search |
| C | 3b, 4, 5 | My Classes & Vault (including personal mode), leader dashboard, sync fan-out, merge rules, class feed, Class chat |
| D | 3d, 3f | Study Room, Note Taker, shared rich-text editor, PDF viewer, drawing canvas, AI lesson player (UI) |
| E | 3e, 3g, 5 | Sheet Solver & Organizer (problem notebook), Project Management (personal + team), Automation rules engine, Community (intel cards, resources, squads) |
| F | AI track | AI service: ingestion, RAG, AI lessons, voice, quiz, hints, intake assist, evaluation set, cost control |

Bundle F starts in week 1 on prototypes with sample lectures, so it does not wait for the student pages; it joins bundle D when the lesson player is built.


Every bundle also owns its **database and architecture slice** (Section 5.5). Bundles A and B start first because every other bundle needs the design system, login, and shell.

Everyone writes tests for their bundle, opens ≥ 1 PR, reviews ≥ 1 PR.

---

## 17. Validation Plan, Reality Checks, and Open Decisions

### 17.1 Validate before building (this week)
Ask 10-15 classmates: **"What did you do the last time you had more work than time?"** and **"Where do sheets and deadline changes reach you, and how often do you miss one?"** Then talk to 2-3 real class leaders: **"What do you upload, where, how often, and what is the most annoying part of running the class group? Would you move your class to Rafiq if one upload also reached everyone's schedule?"** Put the answers in the proposal as evidence. The current evidence is thin: it comes from general student-app research and the team's own experience, with almost no Egypt-specific data.

**Intake assist data:** collect 50-100 real (consented, anonymized) leader messages and sheet files from your own classes, labelled as sheet / lab / lecture / deadline / update / irrelevant with the correct fields. This set trains and tests the intake model.

### 17.2 Reality checks (say these in the discussion)
| Topic | Reality | Our design |
|---|---|---|
| Leader adoption | The design fails if class leaders keep using WhatsApp | Win leaders first: one upload does what they do in five places (vault, schedule sync, deadline reminders, who-opened); pilot with 2-3 real classes; "paste a message" intake assist makes moving over cheap; a class works with one leader and 10 members |
| Leader mistakes | A leader can publish a wrong deadline | Edits apply to every member with old → new in the feed; students can Hide and Undo; the leader reviews intake-assist fields before publishing |
| Copyright of files | Slides, books, and sheets belong to instructors or publishers | Leader accepts upload rules; every file shows its uploader; takedown process; no pirated books; ask the doctor and check university policy before the final demo |
| Class chat | Chat needs moderation and is where abuse happens | Leader and moderators can mute, lock, and delete; reports; rate limits; no DMs; keep it simple (rooms, replies, pins) |
| Quiz and hints | Generated questions and hints can be wrong or leak answers | Labelled as generated, schema validation, hint ladder, feedback buttons, spot-check on a sample each milestone |
| Message parsing | Arabic/English mixed text, photos, and edits are messy | Rules baseline first, trained model after, OCR in V3; the leader reviews before publishing, so errors rarely reach students |
| Aurora | Aurora is AWS-only, has a running cost, and cannot run on a laptop | Develop and test on a local PostgreSQL (same dialect, same Flyway migrations); use Aurora for the deployed system; the team owns the AWS budget and sets a budget alert |
| Student with no class | An empty app on day one kills retention | Personal mode: course catalog, own exams and sheets, own PDFs with AI lessons, invite-your-leader link, start a class yourself; joining later merges, it does not duplicate (Module 4) |
| AI cost and quality | LLM and speech calls cost money, and lessons can be wrong | Generate once per lecture version and share inside the class, quotas and a cost cap, grounding with page citations, a golden test set, native-speaker review, labelled outputs |
| Executable without Docker | The course wants a runnable build, not an IDE run | Deployed system on AWS plus a runnable JAR package with a README; confirm with the doctor |
| Planner quality | A plan that feels arbitrary will be ignored | Personas, invariants, simulation, and real semesters (17.4) |
| Handwriting | Recognizing handwritten math as text is hard | Store strokes only; the notebook is for drawing and typed text boxes |
| Push notifications | Push can be blocked by the browser or OS | Fallback ladder (push → email) |
| Readiness | Self-rated readiness is unreliable | Show it as an estimate; blend with sheet completion |
| Community cold start | Rankings need users | Features chosen to work with 1-5 people |
| Crowd statistics | Median time and difficulty need enough members with data | Computed per class and shown only when enough members (suggested: 10) have logged time; the planner still uses the student's own estimates and actual times |
| Minors | Many students are under 18 | Consent and read-only rules (Section 7.6) |
| Scope | Six students, three milestones, two frontends, now also a file vault, chat, and AI helpers | Frozen packs, cut rule, React Native core screens can move to V3; removing the external connectors pays for the new core |

### 17.3 Open decisions
- [ ] Which 2-3 class leaders will pilot Rafiq at the start of next term, and what is the exact pilot date?
- [ ] Do sheets in your faculty arrive as typed text, PDFs, or photos? This decides the extraction and OCR effort.
- [ ] Who collects and labels the intake training data and the lecture evaluation set, and in what time frame?
- [ ] File rules: the team agrees the upload rules with the doctor (what leaders may upload, takedown process).
- [ ] **Minors in class chat (needs a decision):** the proposal in Section 7.6 keeps class chat open to every approved member with safeguards, and limits open community posting to self-declared adults. Confirm or change.
- [ ] What counts as "executable" without Docker Compose: a deployed URL plus a runnable JAR? Confirm with the doctor.
- [ ] AI choices from the spikes: LLM provider, embedding model, speech provider and an Egyptian Arabic voice, the Java/Python split, and a monthly cost cap.
- [ ] AWS: who owns the account, which region, the budget alert, and who maintains the deployment.


### 17.4 Planner test data plan (suggested)
The planner has no real users yet, so test it with five sources, in this order:
1. **Personas and scenarios (week 1):** 8-10 hand-written student situations, each with the properties the plan must have: final-exam week with three exams, one exam worth 100%, a light week, a sheet storm before a midterm, a student who misses two days, a student with prayer, work, and commute blocks, and a class leader who also runs a class.
2. **Invariants as automated tests:** never schedule over a non-negotiable; planned hours never exceed free hours; the highest-risk exam gets the largest share of study time; the same input gives the same plan; a missed task moves instead of vanishing; the overload view appears exactly when demand is greater than supply. Property-based tests generate thousands of random semesters and check these rules.
3. **Real semesters from the team:** the six of you and classmates enter last semester's real exams, weights, sheets, and deadlines (anonymized); replay them week by week and compare the plan with what actually happened (what was late, what was crammed).
4. **Simulation:** a generator creates synthetic semesters and simulated students with different habits (finish rate, procrastination) and measures missed deadlines, hours given to top-risk exams, and re-plan stability against two baselines: earliest-deadline-first, and no planning.
5. **Pilot signals (after launch):** log plan blocks accepted, moved, or skipped, and a "this plan is realistic" thumbs; use them to tune the weights. Keep the weights in configuration so tuning needs no release.

Show the formula on screen ("why is this exam first?") so a wrong plan is visible and the student can fix it. **Success measure:** on the real-semester replays, the plan beats earliest-deadline-first on hours given to the exam that decided the grade and on missed deadlines.


---

## 18. Definition of Done (per milestone)
- [ ] All stories merged via PR (each member ≥ 1 PR authored, ≥ 1 reviewed)
- [ ] Test cases written before code, all passing, coverage ≥ 60%
- [ ] Regression suite green
- [ ] The deployed system works from a clean browser, and the runnable package starts from the README on a clean machine
- [ ] Use-case, activity, and sequence diagrams updated in Confluence
- [ ] Jira board shows fair split, estimates, and logged time
- [ ] Milestone report delivered before 12:00 PM of the lab day

