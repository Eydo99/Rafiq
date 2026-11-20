create table course (
    id uuid primary key,
    name varchar(200) not null,
    created_at timestamptz not null default current_timestamp
);

create table student_course (
    user_id uuid not null references app_user(id) on delete cascade,
    course_id uuid not null references course(id) on delete cascade,
    primary key (user_id, course_id)
);

create table resource (
    id uuid primary key,
    course_id uuid not null references course(id) on delete cascade,
    kind varchar(20) not null,
    title varchar(300) not null,
    resource_url varchar(2000),
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp,
    constraint resource_kind_check
        check (kind in ('sheet', 'lab', 'lecture', 'reference', 'exam', 'past-paper'))
);

create index resource_course_kind_idx on resource (course_id, kind);