# Student dashboard and academic calendar API

Authenticated endpoints backing the student dashboard (academic overview, personal planner, deterministic insights) and class-admin planning tools. Paths are relative to the configured API base (`/api/v1` by default).

All responses send `Cache-Control: no-store, private`. Writes require the session cookie and the CSRF header from [Browser session API](session.md). Personalized queries ignore any client-supplied student ID and scope from the authenticated session; unauthenticated requests return `401`.

## Academic calendar model

- Class-defined lecture schedules, class events, and assignments are stored once per course. No per-student copies are created.
- `GET /dashboard/calendar` derives each student's events from enrolled courses (`course_lecture_schedule` expanded weekly, released `resource` + `resource_assignment` deadlines, `course_event`) plus the student's own `personal_task` and `study_session` rows.
- Weekly lecture recurrence uses `dayOfWeek` (ISO-8601, Monday = 1 … Sunday = 7), `startTime`/`endTime`, `validFrom`/`validUntil` dates, and an IANA `timezone`. DST is handled when resolving each local occurrence.
- A schedule change can PATCH the row in place or close the previous row's `validUntil` and create a new row. Only occurrences inside the schedule's validity window and the requested calendar range are returned.
- Calendar event IDs are stable (`lecture:<scheduleId>:<date>`, `assignment:<resourceId>`, `event:<eventId>`, `task:<taskId>`, `study:<sessionId>`). Events are sorted by start time with deterministic tie-breaking and de-duplicated.

## GET /dashboard/overview

Return the student's academic overview: `displayName`, `courses`, `recentActivity`, `study`, `upcoming`, `weeklySummary`, `briefing`, and `recommendations`.

- `courses`: enrolled courses with lecture progress (`lecturesOpened`/`lecturesTotal`), assignment progress (`assignmentsDone`/`assignmentsTotal`), `progressPercent`, deterministic `health` (`on_track` | `needs_attention` | `at_risk`), `nextDeadlineAt`/`nextDeadlineTitle`, and `canManage` for class admins.
- `study`: `todayMinutes`, `weekMinutes`, `weeklyGoalMinutes`, `streakDays`, `activeDaysThisWeek`, `sessionsThisWeek`, and 7-day `daily` minutes.
- `briefing`: `todayLectures`, `dueToday`, `upcomingDeadlines`, and `plannedSessions` derived from the calendar.
- `recommendations`: deterministic, explainable suggestions sorted by priority and due time (see below). No external AI provider is called.

## GET /dashboard/calendar

Return `{ items: CalendarEvent[] }` for the authenticated student.

### Query parameters

| Parameter  | Semantics                                                                                       |
| ---------- | ----------------------------------------------------------------------------------------------- |
| `from`     | Optional ISO 8601 timestamp with offset. Defaults to start of today (UTC).                       |
| `to`       | Optional ISO 8601 timestamp with offset. Defaults to `from + 30 days`.                            |
| `types`    | Optional comma-separated list of `lecture`, `assignment`, `exam`, `other`, `task`, `study`.      |
| `courseId` | Optional enrolled course UUID; filters derived events to that course.                            |

Return `400` for invalid timestamps, `to` before `from`, a range over 800 days, or an unknown event type. Recurring lectures and deadlines are expanded for enrolled courses only; non-enrolled courses never leak events. Unreleased assignments and cancelled study sessions are excluded.

Each item contains: `id`, `type`, `title`, `courseId`, `courseName`, `courseCode`, `startsAt`, `endsAt`, `allDay`, `location`, `status` (`scheduled`, `unsubmitted`, `submitted`, `overdue`, `todo`, `in_progress`, `done`, `planned`, `completed`), `href`, and optional `resourceId`, `taskId`, `scheduleId`, `eventId`.

## Personal tasks

- `GET /dashboard/tasks` — optional `status` (`todo` | `in_progress` | `done`) and `courseId` (must belong to the student's enrolled courses) filters. Returns `{ items: Task[] }` owned by the authenticated student.
- `POST /dashboard/tasks` — body `{ courseId?, title, notes?, dueAt?, priority?: "low" | "normal" | "high", estimatedMinutes? }`. Title required (≤ 200 chars), notes ≤ 4000 chars, estimated minutes 1–1440. Returns `201` with `status: "todo"`.
- `PATCH /dashboard/tasks/{taskId}` — partial update of the same fields plus `status`. `404` when the task does not exist or belongs to another user. `400` for invalid values or a non-enrolled `courseId`.
- `DELETE /dashboard/tasks/{taskId}` — `204`; `404` if absent or not owned.

## Study sessions

- `GET /dashboard/study-sessions` — optional `from`, `to`, `courseId`; `400` when `to` is before `from`. Returns `{ items: StudySession[] }` owned by the student, newest first.
- `POST /dashboard/study-sessions` — body `{ courseId?, taskId?, title, startsAt, endsAt?, plannedMinutes? }`. Provide `plannedMinutes` or derive it from `endsAt`; both must be 1–1440 minutes. A linked `taskId` must be owned by the student and `courseId` must be enrolled. Returns `201` with `status: "planned"`.
- `PATCH /dashboard/study-sessions/{sessionId}` — partial update of the above plus `actualMinutes` (0–1440) and `status` (`planned` | `completed` | `cancelled`). Completing without `actualMinutes` uses `plannedMinutes`. `404` when absent or owned by another user.
- `DELETE /dashboard/study-sessions/{sessionId}` — `204`; `404` if absent or not owned.

## Study goal

- `GET /dashboard/study-goal` — returns `{ weeklyMinutes }` (default `300`).
- `PUT /dashboard/study-goal` — body `{ weeklyMinutes }`, integer 0–10080; returns `200` with the saved goal or `400` when out of range.

## Deterministic insights rules

`DashboardInsights` is a pure function over the student's course stats, calendar events, and study metrics:

1. **Course health** — `at_risk` when an overdue assignment exists or a deadline is within 3 days with progress under 35%; `needs_attention` when progress is under 70% or a deadline is within 7 days; otherwise `on_track`. Progress combines opened lectures and completed assignments.
2. **Recommendations** — sorted by priority (`high` → `low`) then due date: overdue assignments, assignments due within 3 days, exams within 14 days for courses under 60% progress, workload days with 3+ open deadlines in the next week, courses with 2+ lectures under 40% progress, no completed study this week, and a reminder to plan a session when deadlines are near and no study session is scheduled within 2 days.

Each recommendation includes `kind`, `priority`, optional `courseId`/`resourceTitle`, `dueAt`/`date`, `days`, `count`, and an in-app `href`.

## Class admin planning endpoints

Base path: `/classes/{courseId}`. Reads require enrollment in the course or class-admin permission. Writes require class-admin permission (`course_admin` or `student_course.class_role` in `LEADER`/`CO_LEADER`/`MODERATOR`), returning `403` for other students and `404` for an unknown course.

### Class members and moderators

These controls are shown in the student dashboard's Class admin tab. Leaders and moderators can view the member list and manage class materials, but only the class leader can add or remove students, appoint moderators, or review enrollment requests. Only regular students can be removed through this member-management flow. The API does not support appointing another leader.

- `GET /classes/{courseId}/members` — `{ canManage, canManageModerators, items: [{ userId, username, classRole }] }`.
- `GET /classes/{courseId}/members/search?q={username}` — searches users by username who are not already enrolled in the class; requires at least two search characters and returns at most 20 results.
- `POST /classes/{courseId}/members` — body `{ userId }`; directly adds an existing user as a student. Returns `409` if already enrolled.
- `DELETE /classes/{courseId}/members/{userId}` — removes a regular student; returns `403` for a class leader or moderator target.
- `PATCH /classes/{courseId}/members/{userId}/role` — body `{ classRole: "MODERATOR" | "STUDENT" }`; leader only. A student can be made a moderator, and a moderator can be returned to the student role. Returns `403` if called by a moderator.

Enrollment request review (`GET /classes/enrollment-requests/pending` and `PATCH /classes/enrollment-requests/{requestId}`) is also leader-only; moderators are denied both listing and reviewing requests.

### Lecture schedules

- `GET /classes/{courseId}/lecture-schedules` — `{ items: LectureSchedule[] }`.
- `POST /classes/{courseId}/lecture-schedules` — body `{ title, location?, dayOfWeek, startTime, endTime, timezone?, validFrom?, validUntil? }`. Accepts `HH:mm` times, `dayOfWeek` 1–7, IANA timezone (default `Africa/Cairo`), `endTime` after `startTime`, and `validUntil >= validFrom`. Returns `201`.
- `PATCH /classes/{courseId}/lecture-schedules/{scheduleId}` — partial update with the same validations. Returns `404` if absent from the course.
- `DELETE /classes/{courseId}/lecture-schedules/{scheduleId}` — `204`.

### Class events

- `GET /classes/{courseId}/events` — `{ items: CourseEventItem[] }`.
- `POST /classes/{courseId}/events` — body `{ kind: "exam" | "other", title, description?, location?, startsAt, endsAt? }`. Validate title length, `startsAt` required, and `endsAt >= startsAt`. Returns `201`.
- `PATCH /classes/{courseId}/events/{eventId}` — partial update. `DELETE` removes the event.

### Assignments

Uses the existing released `resource` + `resource_assignment` records (`sheet`/`lab`, with `due_at`) rather than duplicating records.

- `GET /classes/{courseId}/assignments` — `{ items: AssignmentItem[] }` with `released` flag.
- `POST /classes/{courseId}/assignments` — body `{ kind: "sheet" | "lab", title, resourceUrl?, dueAt?, released? }`. `released` defaults to `true`. Returns `201`.
- `PATCH /classes/{courseId}/assignments/{resourceId}` — partial update; unreleased assignments stay hidden from student calendars.
- `DELETE /classes/{courseId}/assignments/{resourceId}` — `204`.
