# Ludo-Hawk

[![Tests](https://github.com/weamatwa/Ludo-Hawk/actions/workflows/tests.yml/badge.svg?branch=main)](https://github.com/weamatwa/Ludo-Hawk/actions/workflows/tests.yml)

Ludo, built for the Software Engineering and Software Quality Assurance course at the University of Haifa.
Group HAWK: Mohammed Majdoub, Weam Atwa, Samir Elias, Fawzi Saied Ahmad.

<p align="center"><img src="src/View/skybound/art/logo/icon128.png" alt="The HAWK logo" width="96"></p>

HAWK is Ludo on a floating board above the clouds, with questions about software quality on the way home. Play with
friends, against computer players or online.

![A hawk carries a captured piece away, seen by the Hawk Cam](docs/readme/hawk_cam.gif)

## Play

1. Install Java 19 or newer.
2. From GitHub, run `build_skybound.bat` first (needs a JDK). The folder we submitted is already built.
3. Start the game:

Double-click **`LudoHawk-Skybound.jar`**, or `Play HAWK.bat` if the folder has a Hebrew name. The one jar is the whole
game, with everything it needs inside. Where the 3D screens can't run, it says why and opens the classic ones.

| On this computer | What opens |
|---|---|
| Windows, Linux or Mac with Java 19 or newer | HAWK Skybound, the 3D screens |
| the same, without a graphics card JavaFX can use | HAWK Skybound with a flat board |
| a computer JavaFX can't start on | the classic screens, with the same rules |
| no Java | a message that says where to get it |

The questions come from our online database. Without the internet the game uses saved or built-in ones.

## A look at the game

| | |
|---|---|
| ![The 3D board in a medium game](docs/readme/board.jpg) **The board.** Turn it, zoom it, or make it flat. | ![Hawk Vision shows a possible capture](docs/readme/hawk_vision.jpg) **Hawk Vision.** See what you can capture and what is in danger. |
| ![A question with four answers](docs/readme/question.jpg) **Questions.** A right answer moves your piece forward, a wrong one back. | ![Two choices compared in a replay](docs/readme/what_if.jpg) **What if?** See how another move would have changed your chance to win. |
| ![A finished game drawn as ribbons in the sky](docs/readme/sky_chronicle.jpg) **Sky Chronicle.** The whole game as a race in the sky. | ![Setting up a 2v2 game](docs/readme/modes.jpg) **Ways to play.** Classic, 2v2, Knockout, Quick and Ranked. |
| ![The board at night](docs/readme/night.jpg) **Night.** Day and night looks. | ![The classic screens](docs/acceptance/screenshots/04_game_four_players.png) **The classic screens.** The same rules in Swing. |

## One model, two views

HAWK has one set of rules and two sets of screens. Neither has rules of its own: both ask the same `Game` what is
allowed, and both show what it answers.

```
   classic screens (Swing)            HAWK Skybound (JavaFX)
   src/View                           src/View/skybound
          |                                  |
   GameController                     GameDirector + TurnFlow
   src/Controller                     src/Controller/skybound, flow
          \                                 /
           \_________  src/Model  _________/
              Game, Board, dice, questions,
              surprises, history, admin
```

- **Why two:** the classic screens were built in iterations 1 and 2 and run on plain Java 19 with nothing to install.
  Skybound came later. That it needed no second copy of the rules is what MVC is for.
- **What keeps it true:** `MvcBoundaryTest` and `SkyboundStructureTest` fail if the model imports a screen, or a screen
  imports a controller.
- **Status:** the classic screens get bug fixes only; new features go to Skybound.

Where every requirement is in the code, and the test that proves it: [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md).

## For graders

**Requirements:** Java 19 or newer (a JRE is enough to play; building and testing need a JDK). Windows, Linux or
Mac. The 3D screens were tried on Windows and Linux; we had no Mac to try them on.

**Before you start:** extract the zip to a folder whose path has English letters only, for example
`C:\SQAproject_HAWK`. Spaces are fine. On Windows the Java launcher can fail to open a jar whose full path has letters
outside the PC's code page (for example a Hebrew folder name on an English Windows).

**Start the classic screens** (any one of these):
1. Double-click `LudoHawk.jar`.
2. Double-click `run.bat` (Windows). It starts the jar from its own folder with a relative path, so it works even in a
   folder the launcher can't open by full path, and it says so if Java is missing.
3. From a terminal in the project folder: `java -jar LudoHawk.jar`

**Start Skybound**, the bonus version: double-click `run_skybound.bat` (Windows, Java 19 or newer). It says so if Java is
missing or too old. On Linux and Mac: `java -jar LudoHawk-Skybound.jar` in the project folder. All the bonuses, and where to see them, are in `docs/bonus/HAWK_bonus.md`.

**The internet:** the questions are kept online, in the team's Supabase database, and the game reads them for every new
game. When the database can't be reached, a medium or hard game starts with the questions last saved on this computer, or
with the 40 built into the game, and says so. This is the same in Skybound. Managing the questions always needs the
connection. `supabase.properties` next to the jars tells both
versions where the database is; it holds only the project's publishable key, which is meant to be shipped in an app.

**Admin login** (Manage Questions on the main menu; in Skybound, Questions): username `test`; the password is the one of
the team's Supabase admin account, given with the submission. The password is checked by Supabase Auth. There is one
administrator and no registration. After 5 wrong logins in a row, logging in is blocked for 60 seconds.

**Files the game creates**, always next to `LudoHawk.jar` (not in the folder Java was started from):
- `history.csv` - when the first game is finished; one row per finished game
- `questions_offline.csv` - the last questions of the online database, for playing without the internet
- Skybound also keeps its own `skybound_*` files, see below

If saving a finished game fails (for example while `history.csv` is open in Excel), the results screen says why and
offers Retry.

**Build and test** (JDK 19+ on PATH; JUnit and JavaFX are included in `lib/`):
```
build.bat       ./build.sh       (builds LudoHawk.jar)
test.bat        ./test.sh        (runs all tests; ends with "All tests passed.")
```

## HAWK Skybound (JavaFX front end)

A second front end on the same model and rules: a floating marble board above the clouds, Hawk Vision (exact capture
chances), the Hawk Dive capture moment, computer players (Sparrow, Falcon, Owl, Hawk), save and continue, replay, a
Hunt Report after each game, Fork in the Wind ("What if?" in a replay: how every other choice changes the chance to win), the Sky Chronicle
(a finished game as a 3D sculpture of ribbons), day/night themes and accessibility settings. The classic screens above are unchanged.

**Needs:** Java 19 or newer. JavaFX 21 is in `lib/javafx` and is built into the jar.

**Internet:** Skybound uses the same online question bank and the same admin login as the classic game, and
like it goes on with saved or built-in questions when they can't be reached.
Playing against people in other networks also goes through the internet.

- Build: `build_skybound.bat` (makes `LudoHawk-Skybound.jar`).
- Run: `Play HAWK.bat`, `run_skybound.bat`, or `java -jar LudoHawk-Skybound.jar`. Add `--classic`
  for the original screens.
- The game opens in full screen on a 3D board: drag to turn it, wheel to zoom, B flat or 3D board, C first view,
  F11 full screen or window. Both are also in Settings.
- Progress (main menu): right answers per course topic, practice by topic, and trophies. Step Away: a bird plays for
  you until you come back.
- Moving: click a lit piece once and it moves; point at it first to see where it lands. Settings > Move with one press
  brings back two clicks.
- Keys: Space roll or confirm, Tab next piece, V Hawk Vision, S skip animation, 1-4 answer, Esc pause, F3 frame rate,
  Ctrl+Shift+D demo scenarios.
- Extra files, next to the game: `skybound_save.txt` (a saved game), `skybound_stats.csv` (Hall of the Hawks),
  `skybound_leagues.txt`, `skybound_progress.txt`, `skybound_settings.properties`. `history.csv` keeps its format and gets a row only when a game ends.
- The game opens with a 15-second live 3D flight up to the menu. Any key or click skips it; Settings > Opening flight
  turns it off, and Reduced motion leaves it out.
- Sky Chronicle (Hunt Report > Watch the race in the sky): drag to look around, wheel to zoom, Left/Right
  for the moments, 0 for the whole view, Esc to close. "Watch" opens the replay at the chosen moment. It needs 3D graphics; without them the
  Hunt Report's chart shows the same numbers.
- Modes: Classic (the course's rules), 2v2, Knockout, Quick and Ranked. Only Classic games go into `history.csv`.
- Online: a room with a code, on the same Wi-Fi or through the game server in `server/` (see its README), and Find a Match.
- Players' accounts and coins are kept on this computer only, in `skybound_accounts.txt` and `skybound_coins*`; their
  passwords are stored as salted hashes. The administrator isn't one of them: that login is checked
  online. None of the `skybound_*` files belong in git.
- The Proof (Ctrl+Shift+D > The Proof): replays one finished game 100 times and compares every event and position, and
  rolls the dice a million times against the expected shares.
- Developer modes: `--perf` prints frame times, `--shots <folder>` saves screenshots of every screen, `--opening-shots <folder>`
  saves frames of the opening and checks that a key skips it, `--chronicle-shots <folder>` does the same for the Sky Chronicle,
  and `--proof-shots <folder>` for The Proof.

`test.bat` runs the Skybound tests too, with the JavaFX in `lib/javafx`.

**The folder to submit:** `package_release.bat` builds both jars and puts everything together in `release/SQAproject_HAWK`,
with JavaFX and without players' files. It warns when `supabase.properties` is missing. Run it from a terminal, so the
warning stays on the screen.

## Running it

`supabase.properties` isn't in the repository, so a fresh clone plays with the 40 built-in questions and has no admin login. For the online questions,
copy `supabase.properties.example` to `supabase.properties` next to the jar and fill in the project's address and
publishable key (ask the team, or use your own project: `supabase/README.md`). The submitted folder already has it.

You need JDK 19 or newer to build the classic game; for Skybound see the section above. To only play, see "For graders"
above.

Windows:
```
build.bat
java -jar LudoHawk.jar
```

Mac / Linux:
```
./build.sh
java -jar LudoHawk.jar
```

## Game history

Every finished game is added to `history.csv`, in the course's CSV format. The file is created next to
`LudoHawk.jar`, so each copy of the game keeps its own history. The results screen says which file the
game went into (hover for the full path). A game that is left before the end isn't saved.

Skybound writes to the same `history.csv`, but only Classic games go into it; the other modes have rules of their own.
Who is playing decides what else is kept:

| | Player with an account | Guest | Administrator |
|---|---|---|---|
| Finished Classic games in the history and the Hall of the Hawks | yes | yes | no |
| Ranks, trophies, progress and coins | yes | no | no |

## Question bank

Since 17.12.2026 the questions are kept online, in the table `questions` of the team's Supabase PostgreSQL database
(project `ludo-hawk`). It starts with the 40 questions from the course lectures (13 easy, 14 medium, 13 hard), imported
by `supabase/seed/questions_seed.sql`; `supabase/seed/questions_seed_40.csv` is the same bank as a backup, in the
format of iteration 2's `questions.csv`. The game reads the table again for every new game. When the database can't be
reached, the game takes the copy it saved the last time (`questions_offline.csv`) or, without one, its 40 built-in
questions, says which, and tries the database again for the next game. The copy is only read: nothing in it is ever sent
to the database. How the database is set up, and how
to recreate it, is in `supabase/README.md`. The lecture and slide behind each question are listed in
`docs/questions/question_sources.md`.

## Question management login

Manage Questions on the main menu asks for the administrator login. There is one administrator, and no way to
register another. The username `test` stands for the admin's Supabase Auth account (its email is set in
`supabase.properties`), and Supabase Auth checks the password; the game never stores it. Spaces typed around the
username are ignored, the password is used exactly as typed. After 5 wrong logins in a row, logging in is blocked for
60 seconds. The login gives a short-lived access token, kept in memory only and renewed while the screen is open;
leaving the management screen logs out and forgets it. Without a connection the login says so, and that doesn't count
as a wrong try. (Iteration 2 kept the account in `admin.txt`; that code is kept for the tests.)

## Managing questions

After logging in, the management screen lists every question with its level and correct answer. Select one to see
its four answers and edit it, or press New to add a question. A question needs text, a level, four different answers
and one marked as correct; otherwise it isn't saved and the screen says why. Delete asks first, and it is refused if
the bank would drop below 30 questions or lose its last question of a level. Every change is saved to the online
database at once and is used from the next game; a game already started keeps its questions. While a change is being
saved, the screen waits and says so; if it fails, it says that nothing was saved and keeps what was typed. Reload reads
the list again. Only the admin can change questions: the database's row level security refuses a change from anyone
else, whatever program sends it.

## Tests

The game rules are tested without the UI. The script runs two sets of tests: the TestKit checks from
iteration 1 (`test/RunTests.java`) and the JUnit 5 tests added in iteration 2 (`test/junit`). JUnit comes with
the project in `lib/`, so nothing has to be installed. It is only used for testing, not in `LudoHawk.jar`.

```
test.bat        (Windows)
./test.sh       (Mac / Linux)
```

The JUnit tests are in their own source folder, `test/junit`, one package per layer (`Model`, `Controller`,
`View`), and never in `src`: `build.bat` compiles `src` only, so `LudoHawk.jar` holds no test code and no JUnit.
`test/junit/Suites` has a suite per layer and one with every test (`AllJUnitTests`). After `test.bat` or
`test.sh` has compiled the tests into `out-test`, one suite or one class runs on its own:

```
java -jar lib/junit-platform-console-standalone-1.10.2.jar execute --class-path out-test --select-class Suites.ModelTestSuite
java -jar lib/junit-platform-console-standalone-1.10.2.jar execute --class-path out-test --select-class Model.DiceRulesTest
```

No unit test uses the real Supabase project: `FakeSupabase` and the stubs in the tests answer on this computer.

## Project layout

The code follows MVC, as the course requires:

- `src/Model` - game data and rules
- `src/View` - Swing screens, and the JavaFX screens in `src/View/skybound`; no game logic in here
- `src/Controller` - takes the user's actions, calls the model, updates the screens
- `test` - rule tests, run with `test.bat` / `test.sh`
- `supabase` - the online question database: migration, seed and admin scripts (see `supabase/README.md`)
