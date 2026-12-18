create table if not exists admin_audit_log (
    id uuid primary key default gen_random_uuid(),
    actor_id uuid references app_user(id) on delete set null,
    action varchar(60) not null check (btrim(action) <> ''),
    target_type varchar(40) not null check (btrim(target_type) <> ''),
    target_id uuid,
    summary varchar(300) not null check (btrim(summary) <> ''),
    reason varchar(500),
    created_at timestamptz not null default current_timestamp
);

create index if not exists admin_audit_log_created_idx
    on admin_audit_log (created_at desc);

create index if not exists admin_audit_log_action_idx
    on admin_audit_log (action, created_at desc);
