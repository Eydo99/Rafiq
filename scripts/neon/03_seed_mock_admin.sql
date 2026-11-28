-- Run on a Neon development branch after the app migrations.
-- Sign in with mock-admin@example.test and RafiqMockAdmin-2026!
begin;

with new_admin as (
    insert into app_user (id, username, original_email, canonical_email)
    values (
        '9dbf23ad-d993-4439-ba85-fe0d81aa20c4',
        'mock_admin',
        'mock-admin@gmail.com',
        'mock-admin@gmail.com'
    )
    on conflict (id) do nothing
    returning id
), new_credential as (
    insert into password_credential (user_id, password_hash)
    select id, '{bcrypt}$2y$10$Xmu3bJnTDTpRwabF8ZK2W.Ft/ut0FxcnKOQ9F0L8wF5.Pjtolpefe'
    from new_admin
    returning user_id
)
insert into app_user_role (user_id, role_code)
select user_id, 'ADMIN'
from new_credential;

commit;
