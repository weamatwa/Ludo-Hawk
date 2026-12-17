-- HAWK Ludo: make one Supabase Auth user the question admin. Run it in the SQL Editor as the project owner, after the
-- migration. Replace the email between the quotes with the email of the admin user you created under
-- Authentication > Users (the same email as admin_email in supabase.properties). Don't commit the edited file.
--
-- Only users listed in private.admins can add, edit or delete questions; any other account, logged in or not, is
-- refused by row level security.

insert into private.admins (user_id)
select id from auth.users where email = 'REPLACE_WITH_ADMIN_EMAIL'
on conflict (user_id) do nothing;

-- must show exactly one row
select a.user_id, u.email, a.added_at
from private.admins a join auth.users u on u.id = a.user_id;
