-- HAWK Ludo: checks to run in the SQL Editor after the migration, the seed and add_admin.sql.

-- 1. 40 questions after the seed: 13 easy, 14 medium, 13 hard (more or fewer once the admin has changed the bank)
select level, count(*) from public.questions group by level order by level;
select count(*) as total, min(id), max(id) from public.questions;

-- 2. the four questions written in iteration 3, with their correct answers 2, 3, 4, 2
select id, level, correct_answer, left(question, 60) as question from public.questions where id between 37 and 40 order by id;

-- 3. row level security is on, with one read policy and three admin write policies
select relname, relrowsecurity from pg_class where oid = 'public.questions'::regclass;
select policyname, cmd, roles from pg_policies where schemaname = 'public' and tablename = 'questions' order by policyname;

-- 4. anon may only read: expect SELECT only
select grantee, privilege_type from information_schema.role_table_grants
where table_schema = 'public' and table_name = 'questions' and grantee in ('anon', 'authenticated')
order by grantee, privilege_type;

-- 5. the seed ran once
select * from private.seed_log;

-- 6. exactly one admin
select count(*) as admins from private.admins;
