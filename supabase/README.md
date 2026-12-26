# The online question database

From 17.12.2026 the game keeps its questions in the Supabase project `ludo-hawk` (ref `itogfeqnmalrdorqsgla`,
`https://itogfeqnmalrdorqsgla.supabase.co`). Game history stays in `history.csv`, in the course's format.

| Folder | What |
|---|---|
| `migrations/20261217120000_questions.sql` | the table `public.questions`, its checks, row level security, the admin list |
| `seed/questions_seed.sql` | imports the 40 approved questions (ids 1 - 40) once |
| `seed/questions_seed_40.csv` | the same 40 questions as a backup, in the format of `questions.csv` |
| `admin/add_admin.sql` | makes the admin's Supabase Auth account the question admin |
| `admin/verify.sql` | checks to run afterwards |

## Who may do what

| Who | Read questions | Add, edit, delete |
|---|---|---|
| The game, with the publishable key (role `anon`) | yes | no: refused by the database |
| A logged-in Supabase user not in `private.admins` | yes | no: refused by row level security |
| The admin account listed in `private.admins` | yes | yes |

The admin list is in the schema `private`, which the REST API doesn't expose, so it can only be changed by the
project owner in the SQL Editor. It holds user ids from Supabase Auth, not anything a user can edit about themselves.
No key, password or email is in these files or in the game's code.

The database also refuses, by itself: a level other than easy, medium or hard; a blank question or answer; two equal
answers; a correct answer outside 1 - 4; setting an id; deleting below 30 questions or the last question of a level.

## Setting it up (once, by the project owner)

In the Supabase dashboard, open the project `ludo-hawk`, then **SQL Editor** > **New query**:

1. Paste the whole of `migrations/20261217120000_questions.sql` and press **Run**. Expected: "Success. No rows
   returned". It is safe to run again.
2. New query: paste `seed/questions_seed.sql`, **Run**. Expected: "Success", with one row from `setval` (40). Running
   it again changes nothing (it says the seed was applied before), so it never brings back a question the admin
   deleted or undoes an edit.
3. **Authentication** > **Users**: the admin user already exists. Copy its email.
4. New query: paste `admin/add_admin.sql`, replace `REPLACE_WITH_ADMIN_EMAIL` with that email (don't save the edited
   file in the repository), **Run**. Expected: one row with the user id and email.
5. New query: paste `admin/verify.sql`, **Run**. Expected: easy 13, hard 13, medium 14; total 40 (ids 1 - 40);
   ids 37 - 40 with correct answers 2, 3, 4, 2; `relrowsecurity` true; four policies (`questions_read` for SELECT,
   `questions_admin_insert`, `questions_admin_update`, `questions_admin_delete`); `anon` has only SELECT; one row in
   `seed_log`; one admin.

## Connecting the game

Copy `supabase.properties.example` (in the project folder) to `supabase.properties` next to `LudoHawk.jar` and fill
in the publishable key (**Project Settings** > **API Keys** > publishable key, `sb_publishable_...`) and the admin's
email. The file isn't committed (`.gitignore`). The same values can be given as the environment variables
`LUDO_SUPABASE_URL`, `LUDO_SUPABASE_PUBLISHABLE_KEY`, `LUDO_ADMIN_USERNAME` and `LUDO_ADMIN_EMAIL`.

Never put the secret key, a service-role key or the database password in it: the game refuses a secret key, and it
needs none. Every request has a timeout (5 s to connect, 10 s per request).

Skybound (`LudoHawk-Skybound.jar`) reads the same file from the same folder, and uses the same questions and the same
admin login. Without the file, or without a connection:

- every game still starts; a medium or hard one says what is wrong and asks the questions last saved on that computer, or
  the 40 built-in ones;
- players' accounts still work, because they are kept on the computer; nobody can sign in as the admin;
- nobody can sign up as `test`, the usual admin name.

`package_release.bat` puts the file into the folder to submit, and warns when it is missing or not filled in.

## Checking that a stranger can't write

With only the publishable key (replace `KEY`), this must fail with 401 and code 42501, and add nothing:

```
curl -i -X POST "https://itogfeqnmalrdorqsgla.supabase.co/rest/v1/questions" ^
  -H "apikey: KEY" -H "Content-Type: application/json" ^
  -d "{\"level\":\"easy\",\"question\":\"rls check\",\"answer_1\":\"a\",\"answer_2\":\"b\",\"answer_3\":\"c\",\"answer_4\":\"d\",\"correct_answer\":1}"
```

Reading must work: `curl "https://itogfeqnmalrdorqsgla.supabase.co/rest/v1/questions?select=id&order=id" -H "apikey: KEY"`.

## Recreating the bank

On a new project, run steps 1 - 5. To go back to the 40 approved questions on the existing project, delete the rows
in the Table Editor first (the 30-question rule is checked per row, so use `truncate public.questions;` in the SQL
Editor), then `delete from private.seed_log where name = 'questions_v1_40';` and run the seed again.
