-- Rafiq Planner (Phases 1-7): academic classes & terms, versioned session series + exceptions,
-- multi-timetable personal events (RRULE), strictly private attendance overrides,
-- class & private rich-text planner notes, collision acknowledgements, and planner settings.

-- 1. Academic class level above courses (e.g. "CSED 28") and class leaders
create table if not exists academic_class (
    id uuid primary key default gen_random_uuid(),
    name varchar(160) not null check (btrim(name) <> ''),
    faculty varchar(160),
    academic_year varchar(30),
    join_code varchar(32) unique,
    status varchar(20) not null default 'active'
        check (status in ('active', 'upcoming', 'completed', 'archived')),
    created_by uuid references app_user(id) on delete set null,
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp
);

create table if not exists class_leader (
    class_id uuid not null references academic_class(id) on delete cascade,
    user_id uuid not null references app_user(id) on delete cascade,
    role varchar(20) not null default 'LEADER'
        check (role in ('LEADER', 'CO_LEADER')),
    created_at timestamptz not null default current_timestamp,
    primary key (class_id, user_id)
);

create index if not exists class_leader_user_idx on class_leader (user_id);

alter table course
    add column if not exists class_id uuid references academic_class(id) on delete set null;

create index if not exists course_class_id_idx on course (class_id);

-- 2. Academic terms and blackouts (holidays, exam periods, no-classes weeks, alternate timings)
create table if not exists academic_term (
    id uuid primary key default gen_random_uuid(),
    class_id uuid not null references academic_class(id) on delete cascade,
    name varchar(120) not null check (btrim(name) <> ''),
    starts_on date not null,
    ends_on date not null,
    week_start_day smallint not null default 6
        check (week_start_day between 1 and 7), -- ISO-8601: Mon=1 .. Sat=6 .. Sun=7
    timezone varchar(64) not null default 'Africa/Cairo',
    is_active boolean not null default true,
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp,
    constraint academic_term_dates_check check (ends_on >= starts_on)
);

create index if not exists academic_term_class_active_idx
    on academic_term (class_id, is_active, starts_on desc);

create table if not exists term_blackout (
    id uuid primary key default gen_random_uuid(),
    term_id uuid not null references academic_term(id) on delete cascade,
    from_date date not null,
    to_date date not null,
    kind varchar(20) not null
        check (kind in ('holiday', 'exam_period', 'no_classes', 'alt_timing')),
    label varchar(160) not null check (btrim(label) <> ''),
    shift_minutes integer not null default 0
        check (shift_minutes between -720 and 720),
    duration_scale_pct integer not null default 100
        check (duration_scale_pct between 25 and 200),
    time_shift_json text,
    created_at timestamptz not null default current_timestamp,
    constraint term_blackout_dates_check check (to_date >= from_date)
);

create index if not exists term_blackout_term_dates_idx
    on term_blackout (term_id, from_date, to_date);

-- Allow makeup sessions on course_event
alter table course_event
    drop constraint if exists course_event_kind_check;

alter table course_event
    add constraint course_event_kind_check
        check (kind in ('exam', 'other', 'makeup'));

-- 3. Richer schedule series with stable series ID + temporal versions + single-occurrence exceptions
create table if not exists class_session_series (
    id uuid primary key default gen_random_uuid(),
    course_id uuid not null references course(id) on delete cascade,
    session_type varchar(20) not null default 'lecture'
        check (session_type in ('lecture', 'section', 'lab', 'tutorial', 'seminar')),
    title varchar(200) not null check (btrim(title) <> ''),
    instructor varchar(160),
    location varchar(200),
    room varchar(100),
    online_url varchar(2000),
    day_of_week smallint not null check (day_of_week between 1 and 7),
    start_time time not null,
    end_time time not null,
    timezone varchar(64) not null default 'Africa/Cairo',
    week_pattern varchar(16) not null default 'all'
        check (week_pattern in ('all', 'odd', 'even', 'custom')),
    custom_weeks varchar(200),
    color varchar(24),
    status varchar(16) not null default 'published'
        check (status in ('draft', 'published')),
    version integer not null default 1 check (version >= 1),
    linked_resource_id uuid references resource(id) on delete set null,
    valid_from date not null default current_date,
    valid_until date,
    created_by uuid references app_user(id) on delete set null,
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp,
    constraint class_session_series_time_check check (end_time > start_time),
    constraint class_session_series_valid_check
        check (valid_until is null or valid_until >= valid_from)
);

create index if not exists class_session_series_course_idx
    on class_session_series (course_id, status, day_of_week);

create table if not exists class_session_version (
    series_id uuid not null references class_session_series(id) on delete cascade,
    version integer not null check (version >= 1),
    effective_from date not null,
    effective_until date,
    session_type varchar(20) not null
        check (session_type in ('lecture', 'section', 'lab', 'tutorial', 'seminar')),
    title varchar(200) not null check (btrim(title) <> ''),
    instructor varchar(160),
    location varchar(200),
    room varchar(100),
    online_url varchar(2000),
    day_of_week smallint not null check (day_of_week between 1 and 7),
    start_time time not null,
    end_time time not null,
    timezone varchar(64) not null default 'Africa/Cairo',
    week_pattern varchar(16) not null default 'all'
        check (week_pattern in ('all', 'odd', 'even', 'custom')),
    custom_weeks varchar(200),
    color varchar(24),
    linked_resource_id uuid references resource(id) on delete set null,
    created_at timestamptz not null default current_timestamp,
    primary key (series_id, version),
    constraint class_session_version_time_check check (end_time > start_time),
    constraint class_session_version_valid_check
        check (effective_until is null or effective_until >= effective_from)
);

-- Backfill any existing course_lecture_schedule rows into class_session_series & version 1
insert into class_session_series (
    id, course_id, session_type, title, location, day_of_week,
    start_time, end_time, timezone, week_pattern, status, version,
    valid_from, valid_until, created_by, created_at, updated_at
)
select
    s.id, s.course_id, 'lecture', s.title, s.location, s.day_of_week,
    s.start_time, s.end_time, s.timezone, 'all', 'published', 1,
    s.valid_from, s.valid_until, s.created_by, s.created_at, s.updated_at
from course_lecture_schedule s
on conflict (id) do nothing;

insert into class_session_version (
    series_id, version, effective_from, effective_until, session_type, title,
    location, day_of_week, start_time, end_time, timezone, week_pattern, created_at
)
select
    s.id, 1, s.valid_from, s.valid_until, s.session_type, s.title,
    s.location, s.day_of_week, s.start_time, s.end_time, s.timezone, s.week_pattern, s.created_at
from class_session_series s
on conflict (series_id, version) do nothing;

create table if not exists session_exception (
    id uuid primary key default gen_random_uuid(),
    series_id uuid not null references class_session_series(id) on delete cascade,
    original_date date not null,
    action varchar(20) not null
        check (action in ('cancel', 'move', 'modify')),
    new_date date,
    new_start_time time,
    new_end_time time,
    new_location varchar(200),
    new_room varchar(100),
    new_online_url varchar(2000),
    new_instructor varchar(160),
    reason varchar(400),
    created_by uuid references app_user(id) on delete set null,
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp,
    unique (series_id, original_date),
    constraint session_exception_new_time_check
        check (
            new_start_time is null
            or new_end_time is null
            or new_end_time > new_start_time
        )
);

create index if not exists session_exception_series_idx
    on session_exception (series_id, original_date);

-- 4. Student timetables (College system layer + Study, Work, Personal, Custom) and RRULE events
create table if not exists timetable (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references app_user(id) on delete cascade,
    name varchar(100) not null check (btrim(name) <> ''),
    color varchar(24) not null default '#0f766e',
    icon varchar(40) not null default 'calendar',
    kind varchar(20) not null default 'custom'
        check (kind in ('college', 'study', 'work', 'personal', 'custom')),
    is_system boolean not null default false,
    visible boolean not null default true,
    collision_priority smallint not null default 50
        check (collision_priority between 1 and 100),
    allow_overlap boolean not null default false,
    default_reminder_min integer
        check (default_reminder_min is null or default_reminder_min between 0 and 10080),
    ics_token varchar(80) not null unique,
    sort_order smallint not null default 0,
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp
);

create index if not exists timetable_user_sort_idx
    on timetable (user_id, sort_order, created_at);

create unique index if not exists timetable_user_system_college_uidx
    on timetable (user_id)
    where is_system and kind = 'college';

create table if not exists personal_event (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references app_user(id) on delete cascade,
    timetable_id uuid not null references timetable(id) on delete cascade,
    title varchar(200) not null check (btrim(title) <> ''),
    notes text,
    location varchar(200),
    starts_at timestamptz not null,
    ends_at timestamptz not null,
    timezone varchar(64) not null default 'Africa/Cairo',
    all_day boolean not null default false,
    rrule varchar(400),
    rrule_until date,
    flexibility varchar(16) not null default 'fixed'
        check (flexibility in ('fixed', 'flexible')),
    course_id uuid references course(id) on delete set null,
    task_id uuid references personal_task(id) on delete set null,
    color varchar(24),
    reminder_min integer
        check (reminder_min is null or reminder_min between 0 and 10080),
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp,
    constraint personal_event_time_check check (ends_at >= starts_at)
);

create index if not exists personal_event_user_starts_idx
    on personal_event (user_id, starts_at);

create index if not exists personal_event_timetable_idx
    on personal_event (timetable_id);

create table if not exists personal_event_exception (
    id uuid primary key default gen_random_uuid(),
    event_id uuid not null references personal_event(id) on delete cascade,
    original_date date not null,
    action varchar(20) not null check (action in ('cancel', 'move')),
    new_starts_at timestamptz,
    new_ends_at timestamptz,
    created_at timestamptz not null default current_timestamp,
    unique (event_id, original_date),
    constraint personal_event_exception_time_check
        check (
            new_starts_at is null
            or new_ends_at is null
            or new_ends_at >= new_starts_at
        )
);

-- 5. Strictly private student attendance overrides (skip / hide + "Use this time" replacement)
create table if not exists attendance_override (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references app_user(id) on delete cascade,
    series_id uuid not null references class_session_series(id) on delete cascade,
    scope varchar(20) not null
        check (scope in ('occurrence', 'following', 'series')),
    occurrence_date date,
    action varchar(16) not null default 'skip'
        check (action in ('skip', 'hide')),
    replacement_event_id uuid references personal_event(id) on delete set null,
    reason varchar(200),
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp,
    constraint attendance_override_scope_date_check
        check (
            (scope = 'series' and occurrence_date is null)
            or (scope in ('occurrence', 'following') and occurrence_date is not null)
        )
);

create index if not exists attendance_override_user_series_idx
    on attendance_override (user_id, series_id, occurrence_date);

-- 6. Class (leader public) and Student (private) rich-text + checklist planner notes
create table if not exists planner_note (
    id uuid primary key default gen_random_uuid(),
    author_id uuid not null references app_user(id) on delete cascade,
    course_id uuid references course(id) on delete cascade,
    visibility varchar(16) not null default 'private'
        check (visibility in ('private', 'class')),
    target_type varchar(24) not null
        check (target_type in ('series', 'occurrence', 'course_event', 'assignment', 'personal_event')),
    target_id uuid not null,
    occurrence_date date,
    title varchar(200),
    content_html text not null default '',
    content_json text not null default '{}',
    plain_text text not null default '',
    color varchar(24) not null default 'default',
    pinned boolean not null default false,
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp,
    constraint planner_note_occurrence_date_check
        check (
            (target_type = 'occurrence' and occurrence_date is not null)
            or (target_type <> 'occurrence')
        )
);

create index if not exists planner_note_target_idx
    on planner_note (target_type, target_id, occurrence_date, visibility);

create index if not exists planner_note_author_idx
    on planner_note (author_id, pinned desc, updated_at desc);

create index if not exists planner_note_course_class_idx
    on planner_note (course_id, visibility)
    where visibility = 'class';

-- 7. Collision acknowledgements ("Accept overlap") and user planner settings
create table if not exists collision_ack (
    user_id uuid not null references app_user(id) on delete cascade,
    key_a varchar(160) not null,
    key_b varchar(160) not null,
    created_at timestamptz not null default current_timestamp,
    primary key (user_id, key_a, key_b),
    constraint collision_ack_canonical_order_check check (key_a <= key_b)
);

create table if not exists user_planner_settings (
    user_id uuid primary key references app_user(id) on delete cascade,
    week_start_day smallint not null default 6
        check (week_start_day between 1 and 7),
    day_start_hour smallint not null default 8
        check (day_start_hour between 0 and 23),
    day_end_hour smallint not null default 22
        check (day_end_hour between 1 and 24),
    travel_buffer_min smallint not null default 15
        check (travel_buffer_min between 0 and 120),
    default_view varchar(20) not null default 'week'
        check (default_view in ('week', 'day', 'month', 'agenda', 'deadlines', 'term')),
    active_profile varchar(40) not null default 'full_week',
    profiles_json text not null default '[]',
    updated_at timestamptz not null default current_timestamp,
    constraint user_planner_settings_hours_check check (day_end_hour > day_start_hour)
);
