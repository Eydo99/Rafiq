# Admin Dashboard API

Authenticated endpoints backing the platform admin console (`/admin`). Paths are relative to the configured API base (`/api/v1` by default).

All endpoints require an authenticated session with the `ADMIN` role (`401` when unauthenticated, `403` without `ADMIN`). All responses send `Cache-Control: no-store, private`. Writes require the session cookie and CSRF header from [Browser session API](session.md). Every privileged write appends a row to `admin_audit_log`.

## GET /admin/overview

Returns `{ metrics, recentAuditLogs }`:

- `metrics`: `totalUsers`, `adminCount`, `mfaEnabledUsers`, `totalCourses`, `activeCourses`, `pendingEnrollmentRequests`, `totalResources`, `unreleasedResources`, `cachedPdfCount`, `cachedPdfBytes`, `openChatReports`, `activeChatMutes`, `lockedChatRooms`, `studyMinutesLast7Days`.
- `recentAuditLogs`: latest 10 entries from `admin_audit_log`.

## Users & security

- `GET /admin/users` — optional `q` (username/email search), `role` (`STUDENT` | `ADMIN`), `limit` (1–200, default 50). Returns `{ items: AdminUserItem[] }`.
- `PUT /admin/users/{userId}/roles` — body `{ roleCodes: ("STUDENT" | "ADMIN")[], reason? }`. Rejects empty roles, self-removal of `ADMIN`, and removing the last `ADMIN` (`409`).
- `DELETE /admin/users/{userId}/mfa` — optional `?reason=...`. Clears TOTP factor + recovery codes for a locked-out user (`409` if targeting self).

## Classes, leaders & enrollment requests

- `GET /admin/classes` — optional `q`, `status` (`active` | `upcoming` | `completed` | `archived`), `semester` (case-insensitive exact match on class semester). Returns `{ items: AdminClassItem[] }` with member/resource/schedule/event counts and assigned `leaders`.
- `POST /admin/classes` — creates a class (`name` required, optional `code`, `description`, `lecturerName`, `teachingAssistants`, `semester`, `academicYear`, `academicLevel`, `bylawsYear`, `status`). Returns `201`.
- `PATCH /admin/classes/{courseId}` — partial update of class metadata and `status`.
- `PUT /admin/classes/{courseId}/leader` — body `{ userId, classRole?: "LEADER" | "MODERATOR" | "STUDENT", reason? }`. Enrolls the user if needed and syncs `student_course.class_role` + `course_admin`.
- `GET /admin/enrollment-requests` — optional `status` (`pending` | `approved` | `rejected`). Returns `{ items: AdminEnrollmentRequestItem[] }`.
- `PATCH /admin/enrollment-requests/{requestId}` — body `{ decision: "approved" | "rejected", rejectionReason? }`. Approving enrolls the student in `student_course`.

## Resources & PDF cache

- `GET /admin/resources` — optional `q`, `courseId`, `cachedOnly` (`true` | `false`). Returns `{ items: AdminResourceItem[] }` with cached PDF metadata from `resource_file_cache`.
- `PATCH /admin/resources/{resourceId}/release` — body `{ released: boolean, reason? }`. Toggles `resource.is_released`.
- `DELETE /admin/resources/{resourceId}/cache` — optional `?reason=...`. Deletes the cached PDF from disk and `resource_file_cache` (`204`).

## Moderation & audit log

- `GET /admin/moderation` — returns `{ openReports, lockedRooms, activeMutes }`.
- `PATCH /admin/moderation/reports/{reportId}` — body `{ status: "ACTIONED" | "DISMISSED", deleteMessage?: boolean, reason? }`. Optionally soft-deletes the reported message (`REMOVED_BY_MODERATOR`) and logs to `chat_moderation_log`.
- `PATCH /admin/moderation/rooms/{roomId}/lock` — body `{ locked: boolean, reason? }`.
- `DELETE /admin/moderation/mutes/{muteId}` — lifts an active chat mute (`204`).
- `GET /admin/audit-logs` — optional `action`, `limit` (1–200, default 50). Returns `{ items: AuditLogEntry[] }`.
