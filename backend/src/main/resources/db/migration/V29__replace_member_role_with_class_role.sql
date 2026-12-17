delete from app_user_role
where role_code in ('CLASS_LEADER', 'MODERATOR');

delete from app_role
where role_code in ('CLASS_LEADER', 'MODERATOR');

create table if not exists class_role (
    role_code varchar(30) primary key
);

insert into class_role (role_code)
values ('STUDENT'), ('LEADER'), ('CO_LEADER'), ('MODERATOR')
on conflict (role_code) do nothing;

alter table student_course
    add column if not exists class_role varchar(30) not null default 'STUDENT'
        references class_role(role_code);

do $$
begin
    if exists (
        select 1
        from information_schema.columns
        where table_schema = current_schema()
          and table_name = 'student_course'
          and column_name = 'member_role'
    ) then
        update student_course
        set class_role = case member_role
            when 'CLASS_LEADER' then 'LEADER'
            when 'MODERATOR' then 'MODERATOR'
            else 'STUDENT'
        end;
    end if;
end;
$$;

alter table student_course
    drop constraint if exists student_course_member_role_check;

alter table student_course
    drop column if exists member_role;
