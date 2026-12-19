alter table course
    add column if not exists description text,
    add column if not exists lecturer_name varchar(150),
    add column if not exists teaching_assistants text,
    add column if not exists semester varchar(40),
    add column if not exists academic_year varchar(20),
    add column if not exists status varchar(20) not null default 'active';

do $$
begin
    if not exists (
        select 1 from pg_constraint where conname = 'course_status_check'
    ) then
        alter table course
            add constraint course_status_check
                check (status in ('active', 'upcoming', 'completed', 'archived'));
    end if;
end $$;

alter table student_course
    add column if not exists is_pinned boolean not null default false;

create table if not exists course_admin (
    course_id uuid not null references course(id) on delete cascade,
    user_id uuid not null references app_user(id) on delete cascade,
    role_label varchar(60) not null default 'Class Admin',
    created_at timestamptz not null default current_timestamp,
    primary key (course_id, user_id)
);

create index if not exists course_admin_user_idx on course_admin (user_id);

create table if not exists course_announcement (
    id uuid primary key default gen_random_uuid(),
    course_id uuid not null references course(id) on delete cascade,
    author_id uuid references app_user(id) on delete set null,
    title varchar(200) not null,
    body text not null,
    is_important boolean not null default false,
    created_at timestamptz not null default current_timestamp
);

create index if not exists course_announcement_course_idx
    on course_announcement (course_id, is_important desc, created_at desc);
