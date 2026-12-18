create table if not exists course_enrollment_request (
    id uuid primary key default gen_random_uuid(),
    course_id uuid not null references course(id) on delete cascade,
    user_id uuid not null references app_user(id) on delete cascade,
    status varchar(20) not null default 'pending',
    note varchar(500),
    reviewed_by uuid references app_user(id) on delete set null,
    reviewed_at timestamptz,
    rejection_reason varchar(300),
    created_at timestamptz not null default current_timestamp,
    updated_at timestamptz not null default current_timestamp,
    constraint course_enrollment_request_status_check
        check (status in ('pending', 'approved', 'rejected'))
);

create unique index if not exists uq_course_enrollment_request_pending
    on course_enrollment_request (course_id, user_id)
    where status = 'pending';

create index if not exists course_enrollment_request_user_idx
    on course_enrollment_request (user_id, status, created_at desc);

create index if not exists course_enrollment_request_course_idx
    on course_enrollment_request (course_id, status, created_at desc);
