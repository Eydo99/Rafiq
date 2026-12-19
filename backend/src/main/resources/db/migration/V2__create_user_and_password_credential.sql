create table app_user(
    id UUID primary key ,
    original_email varchar(254) not null,
    canonical_email varchar(254) not null,
    created_at TIMESTAMPTZ not null default current_timestamp,

    constraint unique_user_canonical_email unique (canonical_email)
);

create table password_credential(
    user_id UUID primary key
                                references  app_user(id) on delete cascade,
    password_hash varchar(255) not null,
    created_at TIMESTAMPTZ not null default current_timestamp
);
