-- Run on a Neon development branch after the app migrations.
-- Sign in with mock-student@example.test and RafiqMockStudent-2026!
begin;

with new_student as (
    insert into app_user (id, username, original_email, canonical_email)
    values (
        'a7990795-ade7-403f-9409-7c7db3229b6a',
        'mock_student',
        'mock-student@gmail.com',
        'mock-student@gmail.com'
    )
    on conflict (id) do nothing
    returning id
), new_credential as (
    insert into password_credential (user_id, password_hash)
    select id, '{bcrypt}$2y$10$1MSs1qfZFyDx4Sbz27kMzeoZkNU4MOSJQMmtS8eaPlINNLSb8S5Ge'
    from new_student
    returning user_id
)
insert into app_user_role (user_id, role_code)
select user_id, 'STUDENT'
from new_credential;

commit;
