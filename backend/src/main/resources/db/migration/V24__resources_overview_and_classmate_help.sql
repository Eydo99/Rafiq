insert into app_role (role_code)
values ('CLASS_LEADER'), ('MODERATOR')
on conflict (role_code) do nothing;

alter table student_course
    add column if not exists member_role varchar(20) not null default 'STUDENT';

alter table student_course
    drop constraint if exists student_course_member_role_check;

alter table student_course
    add constraint student_course_member_role_check
        check (member_role in ('STUDENT', 'CLASS_LEADER', 'MODERATOR'));

alter table resource
    add column if not exists is_released boolean not null default true,
    add column if not exists owner_user_id uuid references app_user(id) on delete cascade;

create index if not exists resource_course_released_idx
    on resource (course_id, kind)
    where is_released;

alter table user_resource_progress
    add column if not exists total_pages integer,
    add column if not exists current_problem integer,
    add column if not exists total_problems integer;

alter table user_resource_progress
    drop constraint if exists user_resource_progress_total_pages_check,
    drop constraint if exists user_resource_progress_current_problem_check,
    drop constraint if exists user_resource_progress_total_problems_check;

alter table user_resource_progress
    add constraint user_resource_progress_total_pages_check
        check (total_pages is null or total_pages >= 1),
    add constraint user_resource_progress_current_problem_check
        check (current_problem is null or current_problem >= 1),
    add constraint user_resource_progress_total_problems_check
        check (total_problems is null or total_problems >= 1);

create table if not exists classmate_help (
    id uuid primary key default gen_random_uuid(),
    resource_id uuid not null references resource(id) on delete cascade,
    author_id uuid not null references app_user(id) on delete cascade,
    title varchar(160) not null check (char_length(btrim(title)) between 1 and 160),
    category varchar(30) not null check (category in ('explanation', 'similar-example', 'common-mistakes')),
    body text not null check (char_length(btrim(body)) between 1 and 4000),
    resource_url varchar(2000),
    status varchar(20) not null default 'pending' check (status in ('pending', 'approved', 'rejected')),
    reviewed_by uuid references app_user(id) on delete set null,
    reviewed_at timestamptz,
    rejection_reason varchar(300),
    created_at timestamptz not null default current_timestamp
);

create index if not exists classmate_help_resource_status_idx
    on classmate_help (resource_id, status, created_at desc);

create index if not exists classmate_help_author_idx
    on classmate_help (author_id, created_at desc);

create or replace function check_classmate_help_resource_kind() returns trigger
language plpgsql as $$
declare
    resource_kind resource.kind%type;
begin
    select kind into resource_kind from resource where id = new.resource_id for share;
    if resource_kind not in ('sheet', 'lab') then
        raise check_violation using message = 'Classmate help must be linked to a sheet or lab';
    end if;
    return new;
end;
$$;

drop trigger if exists classmate_help_check_kind on classmate_help;

create trigger classmate_help_check_kind
    before insert or update of resource_id on classmate_help
    for each row execute function check_classmate_help_resource_kind();

create table if not exists classmate_help_vote (
    help_id uuid not null references classmate_help(id) on delete cascade,
    user_id uuid not null references app_user(id) on delete cascade,
    created_at timestamptz not null default current_timestamp,
    primary key (help_id, user_id)
);

create index if not exists classmate_help_vote_user_idx
    on classmate_help_vote (user_id);

create or replace function check_user_resource_progress_kind() returns trigger
language plpgsql as $$
declare
    resource_kind resource.kind%type;
begin
    select kind into resource_kind from resource where id = new.resource_id for share;
    if new.submitted_at is not null and resource_kind not in ('sheet', 'lab') then
        raise check_violation using message = 'Submission tracking requires a sheet or lab resource';
    end if;
    if (new.current_problem is not null or new.total_problems is not null)
       and resource_kind not in ('sheet', 'lab') then
        raise check_violation using message = 'Problem tracking requires a sheet or lab resource';
    end if;
    if (new.current_page is not null or new.total_pages is not null or new.is_finished)
       and resource_kind not in ('lecture', 'sheet', 'lab') then
        raise check_violation using message = 'Page and completion tracking require a lecture, sheet, or lab resource';
    end if;
    return new;
end;
$$;

create or replace function check_resource_tracking_on_kind_change() returns trigger
language plpgsql as $$
begin
    if new.kind not in ('sheet', 'lab') and (
        exists (select 1 from resource_assignment where resource_id = old.id)
        or exists (
            select 1 from user_resource_progress
            where resource_id = old.id
              and (submitted_at is not null or current_problem is not null or total_problems is not null)
        )
        or exists (select 1 from classmate_help where resource_id = old.id)
    ) then
        raise check_violation using message = 'Resource has assignment, problem, or classmate help tracking';
    end if;
    if new.kind not in ('lecture', 'sheet', 'lab') and exists (
        select 1 from user_resource_progress
        where resource_id = old.id and (current_page is not null or total_pages is not null or is_finished)
    ) then
        raise check_violation using message = 'Resource has page or completion progress';
    end if;
    return new;
end;
$$;
