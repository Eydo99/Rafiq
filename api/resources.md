# Resource workspace API

Session-authenticated Resource workspace endpoints and response shapes. Paths are relative to the configured API base, which defaults to `/api/v1` on the backend (and are also served at `/api/resources/...`). Responses are JSON.

## Authorization

Resolve the student from the authenticated request. Return only released resources in the student’s enrolled courses. Resource progress and bookmarks belong to the authenticated student. Never accept a student identifier from the client to scope these reads. Enforce membership again on detail and mutation requests. Progress, votes, and display name are viewer-specific.

Use `401` for a missing or expired session, `403` when the session lacks access, and `5xx` for service failures. Send `Cache-Control: private, no-store` for personalized responses. Send the session cookie with reads and the CSRF header with writes. See [Browser session API](session.md).

## GET /resources/overview

Fetch all five Overview sections together (`continuing`, `dueSoon`, `courses`, `classUpdates`/`classActivity`, and `classmateHelp`). Return `200` for a valid account without data. Use empty arrays for empty sections.

### Query parameters

| Parameter  | Semantics                                                                                                                   |
| ---------- | --------------------------------------------------------------------------------------------------------------------------- |
| `courseId` | Optional enrolled course UUID. Filters all sections to that course; an un-enrolled course returns empty sections.           |
| `scope`    | Optional `class` (default) or `mine`. `class` scopes to class-published resources and approved classmate help; `mine` scopes to items owned, started, bookmarked, authored, or voted helpful by the current student. Returns `400` for any other value. |

### Response fields

| Field                  | Type and semantics                                                                                                                                                                                                              |
| ---------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `displayName`          | String or null. The current student’s username.                                                                                                                                                                                 |
| `canModerateHelp`      | Boolean. True when the current user is an `ADMIN` or holds `class_role` (`LEADER`, `CO_LEADER`, or `MODERATOR`) for at least one enrolled (or filtered) course.                                       |
| `lastClassUpdateAt`    | ISO 8601 timestamp or null. Most recent `updated_at` among released class resources in scope.                                                                                                                                   |
| `continuing`           | Up to 2 entries, most recently updated first, from the current student’s unfinished released lectures, sheets, and labs. Each contains `resource`, `position` (`{ kind: "page" \| "problem", current, total }`), and `progressPercent`. |
| `dueSoon`              | Up to 5 entries with `resource`, `dueAt`, and `overdue` (boolean), ordered by `dueAt` ascending. Includes unsubmitted and unfinished released sheets and labs with deadlines (overdue items appear first with `overdue: true`, followed by upcoming deadlines). |
| `courses`              | Enrolled courses in scope. Each contains `id`, `code`, `name`, `lecturesOpened` (released lectures opened by this student), `lecturesTotal` (all released lectures), `sheetsLabsToDo` (released sheets and labs not submitted and not marked done, including overdue ones), and `nextDue` (`{ resourceId, title, dueAt }` for the nearest future deadline among those to-do items, or `null`). |
| `classUpdates`         | Up to 5 recent released resource additions or updates from enrolled courses, newest first. Each contains `id`, `resource`, `change` (`new` or `updated`), and `occurredAt`. (`classActivity` mirrors `classUpdates` for backward compatibility.) |
| `classmateHelp`        | Approved classmate help items (or the student's authored/voted items when `scope=mine`) linked to released sheets or labs in enrolled courses. Ordered by: work due soon first (upcoming `dueAt` ascending before past-due/undated), then `helpfulCount` descending, then `createdAt` descending. |
| `pendingClassmateHelp` | Pending classmate help items awaiting moderation in courses the current user is authorized to moderate (`[]` for normal students).                                                                                              |

## PUT /resources/{resourceId}/progress

Upsert personal study progress for a released lecture, sheet, or lab in an enrolled course. Accepts `{ currentPage?, totalPages?, currentProblem?, totalProblems?, finished? }` and returns `200` with the updated `Resume` position (or `204` when marked finished). Returns `404` if the resource does not exist or the student is not enrolled in its course.

## POST /resources/classmate-help

Submit classmate help material linked to a released `sheet` or `lab` in an enrolled course.

- Body: `{ resourceId, title, category, body, resourceUrl?, noGradedSolutionsConfirmed }`
- `category`: `explanation`, `similar-example`, or `common-mistakes`.
- `noGradedSolutionsConfirmed` must be `true` (no solutions to graded work).
- Created with `status: "pending"` and returns `201`. Returns `400` on validation errors and `403`/`404` if the student is not enrolled in the resource's course.

## PATCH /resources/classmate-help/{helpId}/moderation

Approve or reject a classmate help submission.

- Body: `{ status: "approved" | "rejected", reason? }`
- Allowed only for `ADMIN`, or a `LEADER`, `CO_LEADER`, or `MODERATOR` (`student_course.class_role`) enrolled in that item's course (`403` otherwise).

## POST /resources/classmate-help/{helpId}/helped

Toggle the authenticated student's single `"Helped me"` vote on an `approved` classmate help item in an enrolled course. Enforces at most one vote per student (`(help_id, user_id)` primary key). Returns `{ helpfulCount, viewerHelped }`.

## GET /resources/search

Provide at least one of these optional query parameters. The server applies all supplied conditions together to accessible resources.

| Parameter  | Match                                                                                                    |
| ---------- | -------------------------------------------------------------------------------------------------------- |
| `q`        | Trimmed, case-insensitive partial match on title, up to 200 characters.                                  |
| `kind`     | Exact resource kind from the list below.                                                                 |
| `courseId` | Exact ID of a course in the student’s enrolled course list. Return no matches for an unavailable course. |

Filters can be used without a title query. Return `400` if all parameters are absent or blank, or if `kind` is invalid. Limit results to 20 and order by title, breaking ties by ID. Return `200` with `{ items: [], hasMore: false }` when there are no matches. Set `hasMore` to true when the match count exceeds the limit.

## GET /resources/enrolled-courses

Return `200` with `{ items: [{ id, name }] }` for the authenticated student's enrolled courses, sorted by name. De-duplicate courses the student reaches through multiple classes. Return `{ items: [] }` when the student has no enrollments. Course IDs are stable and used by the `courseId` search filter.

## Resource summary

Each `resource` above and each search result has the same shape.

| Field         | Type                                                             |
| ------------- | ---------------------------------------------------------------- |
| `id`          | Stable string, unique across resource kinds.                     |
| `kind`        | `sheet`, `lab`, `lecture`, `reference`, `exam`, or `past-paper`. |
| `title`       | String.                                                          |
| `courseName`  | String. Display label for the resource's course.                 |
| `resourceUrl` | HTTP(S) URL or app-relative path, or null.                       |

The frontend uses the kind and ID to build internal navigation links. Resource detail views and their APIs are scheduled with the individual tabs.

## Design choices

- A combined Overview endpoint keeps the first screen to one request and lets the server apply consistent authorization and ordering. Separate endpoints would let the cards load, fail, and refresh independently.
- A separate server search covers the entire accessible library. Filtering in memory would only cover the records already returned by the Overview.
- React Router keeps the selected Resource tab in the URL.

## GET /resources/sheets-labs

List sheet and lab assignments the authenticated student can access. With no filters, return all accessible sheets and labs. Apply supplied filters together.

| Parameter          | Match                                                                       |
| ------------------ | --------------------------------------------------------------------------- |
| `q`                | Trimmed, case-insensitive partial match on the assignment title.            |
| `kind`             | Optional `sheet` or `lab`.                                                  |
| `courseId`         | Optional exact enrolled course ID, with the same rules as workspace search. |
| `submissionStatus` | Optional `submitted` or `unsubmitted`, evaluated for the current student.   |

Return `400` for an invalid `kind` or `submissionStatus`. Return `200` with `{ items: [] }` for an empty list. Order by earliest due date first, with assignments without due dates last. Use title and then ID to break ties.

Each item includes all resource summary fields plus the following fields.

| Field              | Type and semantics                                                                          |
| ------------------ | ------------------------------------------------------------------------------------------- |
| `dueAt`            | ISO 8601 deadline with timezone, or null.                                                   |
| `resourceUrl`      | HTTP(S) URL or app-relative path to the sheet or lab, or null.                              |
| `submissionUrl`    | HTTP(S) URL or app-relative path to the submission page, or null.                           |
| `submissionStatus` | `submitted` or `unsubmitted`. Opening a submission link does not change the status.         |
| `submittedAt`      | ISO 8601 timestamp with timezone, or null when unsubmitted or the timestamp is unavailable. |

## GET /resources/lectures

Returns `{ items }` with summaries of lectures from the current student's enrolled courses. Optional `q` and `courseId` use the same matching rules as workspace search. Without filters, return all accessible lectures sorted by title and ID.

## GET /resources/materials

List reference, exam, and past-paper resources from the authenticated student's enrolled courses. Optional `courseId` limits results to one enrolled course; an unavailable course returns `{ items: [] }`. Return `400` for an invalid `courseId`. Order by course name, then title, then ID. Each item has the resource summary fields plus `resourceUrl` (HTTP(S) URL or app-relative path, or null). The frontend lists these alongside lectures in the Study Room and applies the remaining title and kind filters there.

## GET /resources/saved

Return the current student's saved library as `{ folders, items }`. Return empty arrays when they have no bookmarks or folders. Return only resources the student currently has permission to open, ordered most recently saved first. The frontend scopes title search and type, course, and folder filters to this library.

A folder has a stable `id` and a `name`. A saved item has a bookmark `id` equal to its resource UUID within this student’s library, a `resource` with the resource summary shape above, and the following fields.

| Field      | Type and semantics                                                                                |
| ---------- | ------------------------------------------------------------------------------------------------- |
| `courseId` | Course ID used by the course filter, or null.                                                     |
| `folderId` | ID of a folder owned by the current student, or null for Unfiled.                                 |
| `openUrl`  | HTTP(S) or app-relative URL to open the original resource, or null to use its existing app route. |

## POST /resources/saved/folders

Accept `{ name }` and return the created folder with `201`. Trim the name and require 1–80 characters. Enforce case-insensitive name uniqueness per student. Return `400` for invalid names and `409` for a duplicate. Folders are private and flat.

## PATCH /resources/saved/{bookmarkId}

Accept `{ folderId }` and return the updated saved item with `200`. Use null to move an item to Unfiled. Repeating the same move is safe. Validate both the bookmark and destination folder against the current student, and return `404` if either record is outside their library or absent.

## GET /resources/{resourceId}/file

Streams the PDF behind a resource whose `resourceUrl` is a Google Drive or Google Docs/Slides/Sheets link. Authenticated; the student must be enrolled in the resource's course.

The server downloads the file from Google the first time anyone opens it, stores it on disk, and serves that copy to every later request. The copy is refreshed only if the resource's link changes or the stored file is missing. Only `https` links on Google hosts are fetched, files must start with `%PDF-`, and the size is capped (default 50 MB).

| Status | Meaning |
| ------ | ------- |
| `200`  | `application/pdf` body. Range requests are supported. |
| `401`  | No valid session. |
| `404`  | Unknown resource, no link, or the student is not enrolled in its course. |
| `422`  | The resource's link is not a supported Google link. |
| `502`  | Google refused the file, it was not a PDF (for example not shared with "Anyone with the link"), it was too large, or it could not be fetched. |
