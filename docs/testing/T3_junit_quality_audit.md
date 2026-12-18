# T3.11 JUnit quality audit and edge cases

Samir Elias, 17.12.2026, branch `iteration3/samir-junit-quality`, from `main` at `b1f6ed5`.

The audit applies the TA's JUnit slides (Practice 5) to the project's JUnit 5 tests:
- small tests that each check one thing (slides 10-12, 34-35)
- tests that run in any order (40-41)
- fixtures with `@BeforeEach` and `@AfterEach` (20-25)
- expected exceptions and timeouts (29-30)
- suites (31-32)
- the right assert for each check (34)
- stubs and drivers (47-50)
- tests in their own source folder (7, 42)

The slides use JUnit 4, and the project keeps JUnit 5, with these equivalents:

| JUnit 4 (slides) | JUnit 5 (project) |
|---|---|
| `@Before` and `@After` | `@BeforeEach` and `@AfterEach` |
| `@Test(expected=...)` | `assertThrows` |
| `@Test(timeout=...)` | `assertTimeoutPreemptively` |
| `@RunWith(Suite.class)` | `@Suite` |

## 1. Where the tests are

Nothing had to move:
- **Production code** is only in `src/Controller`, `src/Model` and `src/View`.
- **JUnit tests** are in their own source folder, `test/junit/{Model,Controller,View}`. They use the same packages, so they can reach package-private code.
- **The TestKit checks from iteration 1** are in `test/` (`test/RunTests.java`).
- **New:** `test/junit/Suites`, which holds one suite per layer plus `AllJUnitTests`.

How the build and the scripts handle the tests:
- `build.bat` and `build.sh` compile `src` only, so `LudoHawk.jar` holds no test class, no `FakeSupabase` and no JUnit.
- `test.bat` and `test.sh` compile `src` and `test`, then run TestKit and the JUnit scan.
- The scan now leaves out the suite engine. The suites hold the same tests, so without this every test would run twice.

## 2. Tests that checked several cases in one method

Each of these is now one test per case, or a parameterized test with one reported invocation per input. The inputs and the expected results are unchanged.

| Before | After |
|---|---|
| `MoveChoiceTest.kindOfEdgeCases` | 7 tests: before start, lane boundary, 4 moves not given (parameterized), other player, null, classified moves, wrong length |
| `DiceRulesTest.multiplierOutsideItsFacesIsRefused` | 4 parameterized tests: Boost and UltraBoost faces, refused and accepted |
| `UsernameTrimTest.trimmed`, `bothSides` | parameterized, one invocation per typed name |
| `QuestionSquareTest.onlyTheCorrectIndexIsRight` | parameterized over answer index 0-3 |
| `GameEventsScreenTest.diceOfEveryLevel` | `diceOnEasy`, `diceOnMedium`, `diceOnHard`, each stopping its controller in `finally` |
| `QuestionManagementTest.listAndForm` | `listShowsEachQuestion`, `selectingFillsTheForm`, `newClearsTheForm` |
| SB-A04 `authRules` | SB-A04a (username trimmed), SB-A04b (lockout after 5 wrong tries) |
| SB-W04 `invalidNotSent` | SB-W04a (blank answer), SB-W04b (same answers) |
| SB-W07 `anonymousRefused` | SB-W07a/b/c (add, edit, delete without a login) |
| SB-C06 `incomplete` | SB-C06a (each missing field, parameterized, exact message), SB-C06b (plain http) |
| SB-J03 `refuses` | parameterized over 18 inputs that aren't JSON |

**Loops that were kept.** The audit script found 156 tests with a loop, and most were kept. They check one property across every color or every level, such as "every route is continuous". They also include seeded simulations, such as 135 seeded games, and walking a piece square by square. Each of these is a single scenario with a single meaning, so splitting it would only add noise.

## 3. Assertions

- **`CloseDuringSaveTest`:** two tests caught the expected error in a `try`/`catch` with an empty body, so they passed even when no error was thrown. They now use `assertThrows` and fail if the error stops reaching the handler.
- **The wrong assert (slide 34):** these were replaced with the assert that names the check, so a failure says what was expected:
  - `assertTrue(x != null)` became `assertNotNull`
  - `assertTrue(x == null)` became `assertNull`
  - `assertTrue(!x)` became `assertFalse`
  - `assertEquals(null, x)` became `assertNull`

  The files changed were `AdminFlowTest`, `GameEventsScreenTest`, `HomeFinishTest`, `QuestionWindowTest`, `FileHardeningTest`, `SeedFilesTest`, `MvcBoundaryTest` and `JsonTest`.
- **What the audit found clean:** no test without an assertion, no test that verifies by printing, and no test with a vague name such as `test1`.

## 4. Independence

The following were run on the final branch:

| Check | Result |
|---|---|
| Full JUnit scan | 1,162 tests, 0 failed, 0 skipped, 0 aborted |
| Random class and method order, seed 12345 | 1,162 passed |
| Random class and method order, seed 987654321 | 1,162 passed |
| Each of the 72 test classes alone, in its own JVM | all passed |
| The new token tests (SB-T), three times in a row | all passed |

How the tests are kept independent:
- **Fresh fixtures.** Fields hold no state from one test to the next: JUnit makes a new instance per test, and `@BeforeEach` builds each fixture again.
- **Files.** Every file test uses `@TempDir`. The real `questions.csv` and `history.csv` are never touched.
- **Network.** Online tests use `FakeSupabase`, or a stub, on 127.0.0.1. They never use the real project.
- **The logout race.** SB-T07 used to depend on timing. It is now deterministic: `FakeSupabase` holds the refresh request on a latch instead of the test sleeping.
- **The `Thread.sleep` calls that are left** are in controller tests that check that nothing happens during a walk or a pause, such as "no surprise appears after leaving". An absence can't be awaited, so a bounded wait is the only way to check it. The waits for a condition all have a 5-second limit.

## 5. Coverage, measured

**How it was measured:**
- **Tool:** JaCoCo 0.8.8. Its agent comes with the IntelliJ IDEA install on the development computer and was not added to the project.
- **Compiling:** JaCoCo 0.8.8 can't read Java 19 class files. For the measurement only, `src` was compiled with `--release 17`; it compiles unchanged. The tests were compiled with `--release 19`.
- **Same method both times:** the same production classes were measured with the tests of `main` (`b1f6ed5`) and with the tests of this branch.

**JUnit only:**

| Package | Lines, main | Lines, branch | Branches, main | Branches, branch |
|---|---|---|---|---|
| Controller | 85.5% | 87.1% | 74.5% | 76.6% |
| Model | 92.3% | 95.1% | 85.0% | 91.2% |
| View | 88.6% | 89.1% | 74.9% | 75.5% |
| **All** | **89.6%** | **91.3%** | **80.7%** | **84.8%** |

**JUnit and TestKit together, on the branch:** 92.3% of lines and 86.8% of branches.

**The classes the new tests aimed at** (branches covered of total):

| Class | main | branch |
|---|---|---|
| `SupabaseClient` | 42/75 | 64/75 |
| `SupabaseQuestionStore` | 41/69 | 64/69 |
| `SupabaseConfig` | 31/42 | 42/42 |
| `Json` | 55/71 | 69/71 |
| `AdminSession` | 9/14 | 13/14 |
| `GameSetup` | 16/24 | 24/24 |
| `HistoryRecord` | 38/46 | 45/46 |
| `SetupController` | 3/14 | 12/14 |

**Still low, and why:** `AdminController`, `BoardView`, `GameController` and `HistoryPanel` are at 68-76% of branches. What is left there is mostly:
- Swing painting
- `JOptionPane` dialogs
- error paths of background threads that only a failing disk or JVM reaches

`SurpriseWindow` is a modal dialog: the controller tests replace it with a stub prompt, and the dialog itself is checked by hand (T3.17).

## 6. New tests

| File | IDs | What they cover |
|---|---|---|
| `DiceRulesTest` | (no IDs, as in the file) | one roll: step 0, 1, 6, 7, -1; multiplier -1, 0, 1, 6, 7 |
| `SupabaseFailureTest` | SB-E01 - SB-E18 | each HTTP error and database code; bodies that aren't JSON; unreadable rows and logins; refresh and logout errors; a redirect isn't followed |
| `SupabaseRowMappingTest` | SB-R01 - SB-R18 | `correct_answer` 0, 1, 4, 5 and 2.5; ids 0, 1, 1.5 and "7"; missing or null columns; levels; blank texts; Hebrew, quotes and emoji round trip; no id sent |
| `LoseTurnAfterSixTest` | D5-09 | the extra roll after "lose a turn" lands on an UltraBoost roll; the turn is still lost exactly once |
| `AdminSessionTest` | SB-T01 - SB-T08 | the 60-second renewal margin on both sides; a refused renewal; a network failure; logout during a renewal; logout doesn't wait for the network |
| `SupabaseConfigTest` | SB-C09 - SB-C19 | blank and padded values; an unreadable file; a bad url; http only for this computer; environment only; secret keys in any case |
| `JsonTest` | SB-J04 - SB-J09 | escapes; control characters; the long boundary; decimals; empty containers; key order |
| `SupabaseStoreEdgeTest` | SB-X01 - SB-X17 | null arguments; a question deleted or changed meanwhile (FR-46); the last question of a level (FR-47); a non-admin login; network failure and an expired login during a save |
| `GameSetupTest` | JU-S16 - JU-S33 | FR-01 to FR-03: 0-5 players; every level; names of 1, 30 and 31 characters; empty and repeated names; missing and repeated colors; turn order |
| `HistoryRecordTest` | HR-01 - HR-20 | DATA-01 to DATA-03: each row check; HH:MM:SS with 59 and 60 and past 24 hours; impossible dates and 29/02/2028; bad ids; too few columns |
| `SetupControllerTest` | JU-S34 - JU-S38 | the setup screen shows each problem at its field and starts one game (FR-01, FR-02) |
| `Suites/*` | | one suite per layer, and `AllJUnitTests` |

**One check of what the tests catch:** the logout guard in `AdminSession.accessToken` was removed for one run, and SB-T07 failed. The guard was then put back.

**Production code:** none was changed.

## 7. Requirement to test

| Requirement | Component | Tests before | Added | Left for manual or other testing |
|---|---|---|---|---|
| FR-01, FR-02, FR-03 setup | `GameSetup`, `SetupController` | through other tests only (UsernameTrimTest, flows) | JU-S16 - JU-S38 | the look of the error labels |
| FR-09 dice | `DiceRoll`, `BoostDice`, `UltraBoostDice` | DiceRulesTest, DiceInGameTest | roll boundaries | |
| FR-10 to FR-23 movement, capture, blocks, finish | `Game` | MoveChoiceTest, CaptureAndBlockTest, HomeFinishTest | MoveChoiceTest split | |
| FR-25 to FR-32 questions on the board | `Game` | QuestionSquareTest, FullGameWithQuestionsTest | parameterized answer index | |
| FR-33 to FR-38 surprises, D1, D2, D5 | `Game`, `GameController` | SurpriseTest, SurpriseEffectsTest, ForcedSquareTest, LoseTurnAfterSixTest, GameTest | D5-09 | SurpriseWindow by hand |
| FR-40, FR-41 history, DATA-01 to DATA-03 | `HistoryFile`, `HistoryRecord` | CsvFileStoreTest, HistorySaveTest, HistoryFileProblemsTest, TestKit | HR-01 - HR-20 | |
| FR-43, FR-48, NFR-05, NFR-06 admin login | `AdminAuth`, `SupabaseAdminVerifier`, `AdminSession` | AdminAuthTest, UsernameTrimTest, SB-A | SB-A04a/b, SB-T01 - SB-T08 | the live login by hand, done 17.12 |
| FR-44 to FR-47 question management | `SupabaseQuestionStore`, `AdminController` | QuestionManagementTest, SB-W | SB-W04a/b, SB-W07a/b/c, SB-X01 - SB-X17 | |
| The online bank's errors and settings | `SupabaseClient`, `SupabaseConfig`, `Json` | SB-Q, SB-C, SB-J | SB-E, SB-R, SB-C09 - SB-C19, SB-J04 - SB-J09 | |
| NFR-01, NFR-02 timing | controllers | PerformanceTest | | |

## 8. Open points (not changed)

1. **Two "lose a turn" surprises before the turn is skipped.** The penalty is a set (`Game.losingTurn`), so a player who gets two penalties before their next turn loses one turn, not two. No requirement or staff answer says which is right. No test was written, so neither reading is locked in. This is a question for the team or the TA.
2. **D5.** At the time of this audit the team's reading was that the extra roll is kept and the next turn skipped once, which differed from the staff's answers 57 and 95 in ANSWERS.xlsx. This audit didn't change the rule. On 18.12.2026 the game was switched to the staff's answers (branch `iteration3/final-d5-ta-alignment`), with new tests D5-10 to D5-15 and D5-S2.
3. **Leading zeros in JSON.** `Json` reads `01` as 1, which strict JSON doesn't allow. Supabase never sends it, so it was left as it is, and no test locks it in.
4. **What the live RLS check proves.** It sent anonymous updates and deletes of id 999999, a row that doesn't exist. A 401 there shows the anonymous role has no write grant. It doesn't show what row level security does with existing rows: that is shown by the migration's policies and by `FakeSupabase` (SB-W08, SB-X12 - SB-X14). An isolated test project would be needed to test it against PostgreSQL with real writes.
