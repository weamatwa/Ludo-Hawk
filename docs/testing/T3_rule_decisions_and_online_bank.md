# Iteration 3: rule decisions and the online question bank (17.12.2026)

What changed on branch `iteration3/final-supabase-rules`, where each decision comes from, and which tests cover it.
`T3.13_traceability.md` (PR #51) isn't changed here; the rows below are for whoever updates it after review.

## Rule decisions

| # | Question | Source | What the game does now | Tests |
|---|---|---|---|---|
| D1 | A piece moved onto a question or surprise square by another player's surprise: does the square act? | Team decision, supported by ANSWERS.xlsx Sheet1 B29, B63, B68 (a square acts however the piece got there); B60 (capture first, then the question); B82 (zero steps, nothing acts) | Yes. The piece's owner answers the question or takes the surprise, then the turn goes back to the player whose surprise moved it, with that player's extra roll and run of sixes kept. Chains (a pushed piece's surprise pushing another piece) are handled one at a time on a stack, so every square acts once. The screen names the owner: "Noy - Answer the medium question (piece pushed in Mor's turn)". | `ForcedSquareTest` D1-01 to D1-10, `ForcedSquareScreenTest` D1-S1 |
| D5 | Lose a Turn right after a 6 | **Team decision (option B), not the TA's answer.** ANSWERS.xlsx Sheet1 B57 and B95 say the extra roll is cancelled. | The player still has the extra roll of the 6, then misses their next turn, once. The message says both. The other reading is one constant away: `Game.LOSE_TURN_AFTER_SIX = LoseTurnAfterSix.CANCEL_EXTRA_ROLL` (JU-W02 checks that reading). | `LoseTurnAfterSixTest` D5-01 to D5-08, `ForcedSquareScreenTest` D5-S1, `GameTest` JU-W02 |
| D2 | After a 6, does a non-6 UltraBoost roll keep the extra roll of the 6? | Not settled by the TA; B28 says the special roll neither counts in nor resets the run of sixes, B46 that the three-sixes rule always applies | Unchanged: yes, the extra roll is kept (`KEEPS_EXTRA_ROLL_AFTER_ULTRA_BOOST`). The special roll isn't counted in the run of sixes, so 6, special 6, 6 isn't a third 6, but 6, special 6, 6, 6 is. | `GameTest` JU-W14 to JU-W20, `GameControllerSurpriseTest` JU-S13 to JU-S15 |
| Step die | A 6 on the step die rolled for Move Opponent Back: another roll? | No TA answer; FR-11 (a 6 gives another roll) speaks of the player's own roll | Unchanged: no. The step die only says how far the opponent's piece goes back. | `ForcedSquareTest` D1-11 |

Still open with the TA: D2 and the step die. D5 differs from the TA's written answer on purpose; if the TA confirms
B57/B95, change the constant above and update `LoseTurnAfterSixTest`.

## The online question bank

| Requirement | What the game does | Tests |
|---|---|---|
| FR-27, Exercise 6 (questions in a database) | The questions are in the Supabase table `public.questions`, read for every new game; 40 approved questions (13 / 14 / 13) imported once by `supabase/seed/questions_seed.sql` | `SeedFilesTest` SB-S01 to SB-S03, `SupabaseQuestionStoreTest` SB-Q01, SB-Q02, SB-W11 |
| FR-43, NFR-05, NFR-06 | Admin login: username `test` stands for the admin's Supabase Auth email; Supabase checks the password; spaces around the username ignored, password as typed; 5 wrong tries lock it for 60 s; logging out forgets the token | `SupabaseQuestionStoreTest` SB-A01 to SB-A09 |
| FR-44 to FR-48 | List, add, edit, delete through the database, with the same validation, 30-question minimum and changed-meanwhile check as before | `SupabaseQuestionStoreTest` SB-W01 to SB-W07, `OnlineQuestionsTest` SB-M01 to SB-M06 |
| Security | Row level security: everyone reads, only users in `private.admins` write; a write with only the publishable key, or by another account, is refused by the database | `SupabaseQuestionStoreTest` SB-W08, SB-W09 (against a local stand-in); `supabase/README.md` has the live check |
| Online only (team decision) | No connection: a medium or hard game doesn't start (Retry / Cancel), the management screen says nothing was saved and offers Reload; no local file is used. Requests have timeouts and run off the event thread | `SupabaseQuestionStoreTest` SB-Q04, SB-Q05, SB-A05; `OnlineQuestionsTest` SB-G01 to SB-G06; `SupabaseConfigTest` SB-C01 to SB-C08 |
| FR-40, DATA-01, DATA-02 | History unchanged: `history.csv` in the course format | existing history tests, all passing |

All of these run against stand-ins on the test computer (`FakeSupabase`, an in-memory store); no test touches the
real project. The SQL has not yet been run on the real project at the time of writing; `supabase/admin/verify.sql`
lists what to check once it is.
