create table app_role(
    role_code varchar(30) primary key
);

create table app_user_role(
    user_id uuid not null references app_user(id) on delete cascade,
    role_code varchar(30) not null references  app_role(role_code),
    primary key (user_id,role_code)
);

insert into app_role values ('STUDENT'),('ADMIN');
