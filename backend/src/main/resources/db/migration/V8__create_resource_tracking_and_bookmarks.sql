create table resource_assignment (
    resource_id uuid primary key references resource(id) on delete cascade,
    due_at timestamptz
);

create index resource_assignment_due_at_idx on resource_assignment (due_at)
    where due_at is not null;

create table user_resource_progress (
    user_id uuid not null references app_user(id) on delete cascade,
    resource_id uuid not null references resource(id) on delete cascade,
    submitted_at timestamptz,
    current_page integer,
    is_finished boolean not null default false,
    updated_at timestamptz not null default current_timestamp,
    primary key (user_id, resource_id),
    constraint user_resource_progress_current_page_check check (current_page >= 1)
);

create index user_resource_progress_resource_idx on user_resource_progress (resource_id);

create table bookmark_folder (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references app_user(id) on delete cascade,
    name varchar(80) not null check (btrim(name) <> ''),
    created_at timestamptz not null default current_timestamp,
    unique (user_id, name),
    unique (id, user_id)
);

create table resource_bookmark (
    user_id uuid not null references app_user(id) on delete cascade,
    resource_id uuid not null references resource(id) on delete cascade,
    folder_id uuid,
    created_at timestamptz not null default current_timestamp,
    primary key (user_id, resource_id),
    constraint resource_bookmark_folder_owner_fk
        foreign key (folder_id, user_id) references bookmark_folder(id, user_id)
        on delete set null (folder_id)
);

create index resource_bookmark_resource_idx on resource_bookmark (resource_id);
create index resource_bookmark_folder_owner_idx on resource_bookmark (folder_id, user_id)
    where folder_id is not null;
create index resource_bookmark_user_created_idx on resource_bookmark (user_id, created_at desc);

-- Lock the resource against reclassification while validating dependent writes.
create function check_resource_assignment_kind() returns trigger
language plpgsql as $$
declare
    resource_kind resource.kind%type;
begin
    select kind into resource_kind from resource where id = new.resource_id for share;
    if resource_kind not in ('sheet', 'lab') then
        raise check_violation using message = 'Assignments require a sheet or lab resource';
    end if;
    return new;
end;
$$;

create trigger resource_assignment_check_kind
    before insert or update of resource_id on resource_assignment
    for each row execute function check_resource_assignment_kind();

create function check_user_resource_progress_kind() returns trigger
language plpgsql as $$
declare
    resource_kind resource.kind%type;
begin
    select kind into resource_kind from resource where id = new.resource_id for share;
    if new.submitted_at is not null and resource_kind not in ('sheet', 'lab') then
        raise check_violation using message = 'Submission tracking requires a sheet or lab resource';
    end if;
    if (new.current_page is not null or new.is_finished) and resource_kind <> 'lecture' then
        raise check_violation using message = 'Page and completion tracking require a lecture resource';
    end if;
    return new;
end;
$$;

create trigger user_resource_progress_check_kind
    before insert or update on user_resource_progress
    for each row execute function check_user_resource_progress_kind();

-- Guard changes from the resource side too so existing tracking stays valid.
create function check_resource_tracking_on_kind_change() returns trigger
language plpgsql as $$
begin
    if new.kind not in ('sheet', 'lab') and (
        exists (select 1 from resource_assignment where resource_id = old.id)
        or exists (
            select 1 from user_resource_progress
            where resource_id = old.id and submitted_at is not null
        )
    ) then
        raise check_violation using message = 'Resource has assignment or submission tracking';
    end if;
    if new.kind <> 'lecture' and exists (
        select 1 from user_resource_progress
        where resource_id = old.id and (current_page is not null or is_finished)
    ) then
        raise check_violation using message = 'Resource has lecture progress';
    end if;
    return new;
end;
$$;

create trigger resource_check_tracking_on_kind_change
    before update of kind on resource
    for each row when (old.kind is distinct from new.kind)
    execute function check_resource_tracking_on_kind_change();
