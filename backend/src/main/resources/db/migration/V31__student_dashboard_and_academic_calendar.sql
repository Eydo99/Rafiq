-- Student dashboard (phases 1-3) and academic calendar.
-- Class-defined events are stored once per course; each student's calendar is derived
-- from their enrolled courses plus their own personal tasks and study sessions.

-- Recurring weekly lecture schedule configured by the class admin for a course.
-- A schedule change is modelled by closing the previous row's valid_until and adding
-- a new row, so historical occurrences stay correct.
create table if not exists course_lecture_schedule (
    id uuid primary key default gen_random_uuid(),
    course_id uuid not null references course(id) on delete cascade,
    title varchar(200) not null check (btrim(title) <> ''),
    location varchar(200),
    day_of_week smallint not null check (day_of_week between 1 and 7), -- ISO-8601: Mon=1 .. Sun=7
    start_time time not null,
    end_time time not null,
    timezone varchar(64) not null default 'Africa/Cairo',
    valid_from date not null default current_date,
    valid_until date,
    created_by uuid references app_user(id) on delete set null,
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp,
    constraint course_lecture_schedule_time_check check (end_time > start_time),
    constraint course_lecture_schedule_valid_check
        check (valid_until is null or valid_until >= valid_from)
);

create index if not exists course_lecture_schedule_course_idx
    on course_lecture_schedule (course_id, day_of_week);

-- One-off academic events (exams and other) published per course by the class admin.
create table if not exists course_event (
    id uuid primary key default gen_random_uuid(),
    course_id uuid not null references course(id) on delete cascade,
    kind varchar(20) not null check (kind in ('exam', 'other')),
    title varchar(200) not null check (btrim(title) <> ''),
    description text,
    location varchar(200),
    starts_at timestamptz not null,
    ends_at timestamptz,
    created_by uuid references app_user(id) on delete set null,
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp,
    constraint course_event_time_check check (ends_at is null or ends_at >= starts_at)
);

create index if not exists course_event_course_starts_idx
    on course_event (course_id, starts_at);

-- Personal tasks created by a student. A task may optionally reference an enrolled course.
create table if not exists personal_task (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references app_user(id) on delete cascade,
    course_id uuid references course(id) on delete set null,
    title varchar(200) not null check (btrim(title) <> ''),
    notes text,
    due_at timestamptz,
    priority varchar(10) not null default 'normal'
        check (priority in ('low', 'normal', 'high')),
    status varchar(20) not null default 'todo'
        check (status in ('todo', 'in_progress', 'done')),
    estimated_minutes integer
        check (estimated_minutes is null or estimated_minutes between 1 and 1440),
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp
);

create index if not exists personal_task_user_due_idx
    on personal_task (user_id, due_at);
create index if not exists personal_task_user_status_idx
    on personal_task (user_id, status);

-- Personal study sessions: planned sessions and completed study logs (focus timer).
create table if not exists study_session (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references app_user(id) on delete cascade,
    course_id uuid references course(id) on delete set null,
    task_id uuid references personal_task(id) on delete set null,
    title varchar(200) not null check (btrim(title) <> ''),
    starts_at timestamptz not null,
    ends_at timestamptz,
    planned_minutes integer not null check (planned_minutes between 1 and 1440),
    actual_minutes integer check (actual_minutes is null or actual_minutes between 0 and 1440),
    status varchar(20) not null default 'planned'
        check (status in ('planned', 'completed', 'cancelled')),
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp,
    constraint study_session_time_check check (ends_at is null or ends_at >= starts_at)
);

create index if not exists study_session_user_starts_idx
    on study_session (user_id, starts_at);
create index if not exists study_session_user_status_idx
    on study_session (user_id, status);

-- Weekly study goal per student, used by the dashboard metrics.
create table if not exists study_goal (
    user_id uuid primary key references app_user(id) on delete cascade,
    weekly_minutes integer not null check (weekly_minutes between 0 and 10080),
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp
);
