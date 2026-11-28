-- Seed the workspace for the mock student in the Neon development database.
-- Run 01_seed_resource_catalog.sql and 04_seed_mock_student.sql first.
begin;

create temporary table rafiq_seed_student on commit drop as
select id, username
from app_user
where id = 'a7990795-ade7-403f-9409-7c7db3229b6a'::uuid
  and username = 'mock_student';

do $$
begin
    if not exists (select 1 from rafiq_seed_student) then
        raise exception 'Mock student not found. Run 04_seed_mock_student.sql first';
    end if;
    if not exists (
        select 1 from resource
        where id = md5('rafiq-neon-demo:resource:CSE321:sheet:1')::uuid
    ) then
        raise exception 'Run 01_seed_resource_catalog.sql first';
    end if;
end;
$$;

-- The two Level 4 courses are available in the catalog but are left unenrolled.
create temporary table rafiq_seed_enrollments (code text primary key) on commit drop;
insert into rafiq_seed_enrollments values
    ('CSE321'), ('CSE334'), ('CSE322'), ('CSE351'), ('CSE371'), ('BUS342');

insert into student_course (user_id, course_id, group_number)
select s.id, md5('rafiq-neon-demo:course:' || c.code)::uuid, 1
from rafiq_seed_student s cross join rafiq_seed_enrollments c
on conflict (user_id, course_id) do nothing;

insert into user_resource_progress (user_id, resource_id, submitted_at, current_page, is_finished, updated_at)
select s.id,
       md5('rafiq-neon-demo:resource:' || c.code || ':' || p.kind || ':' || p.ordinal)::uuid,
       case when p.kind in ('sheet', 'lab') then now() - interval '1 day' end,
       p.current_page, p.is_finished, now() - p.ordinal * interval '1 hour'
from rafiq_seed_student s
cross join rafiq_seed_enrollments c
cross join (values ('sheet', 2, null::integer, false), ('lab', 1, null::integer, false),
                   ('lecture', 1, 4, true), ('lecture', 2, 7, false),
                   ('lecture', 3, 12, false)) as p(kind, ordinal, current_page, is_finished)
on conflict (user_id, resource_id) do nothing;

insert into bookmark_folder (id, user_id, name)
select md5('rafiq-neon-demo:folder:' || s.id || ':' || f.name)::uuid, s.id, f.name
from rafiq_seed_student s
cross join (values ('Demo exam prep'), ('Demo reading list')) as f(name)
on conflict (user_id, name) do nothing;

insert into resource_bookmark (user_id, resource_id, folder_id)
select s.id,
       md5('rafiq-neon-demo:resource:' || c.code || ':' || b.kind || ':1')::uuid,
       f.id
from rafiq_seed_student s
cross join rafiq_seed_enrollments c
cross join (values ('sheet', 'Demo exam prep'), ('past-paper', 'Demo exam prep'),
                   ('lecture', 'Demo reading list'), ('reference', 'Demo reading list'),
                   ('exam', null), ('lab', null)) as b(kind, folder_name)
left join bookmark_folder f on f.user_id = s.id and f.name = b.folder_name
on conflict (user_id, resource_id) do nothing;

select id as student_id, username from rafiq_seed_student;

commit;
