-- One row per resource whose PDF has been downloaded from its Google link.
-- The file itself lives on disk (see rafiq.resources.file-cache.directory);
-- this table only records where it came from and how big it is.
create table resource_file_cache (
    resource_id uuid primary key references resource(id) on delete cascade,
    source_url varchar(2000) not null,
    stored_name varchar(100) not null,
    size_bytes bigint not null,
    fetched_at timestamptz not null default current_timestamp
);
