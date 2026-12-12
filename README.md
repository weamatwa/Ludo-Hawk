# Ludo-Hawk

Ludo, built for the Software Engineering and Software Quality Assurance course at the University of Haifa.
Group HAWK: Mohammed Majdoub, Weam Atwa, Samir Elias, Fawzi Saied Ahmad.

## For graders

**Requirements:** Java 19 or newer (a JRE is enough to play; building and testing need a JDK). Windows, Mac or Linux.

**Before you start:** extract the zip to a folder whose path has English letters only, for example
`C:\iteration2_HAWK`. Spaces are fine. On Windows the Java launcher can fail to open a jar whose full path has letters
outside the PC's code page (for example a Hebrew folder name on an English Windows).

**Start the game** (any one of these):
1. Double-click `LudoHawk.jar`.
2. Double-click `run.bat` (Windows). It starts the jar from its own folder with a relative path, so it works even in a
   folder the launcher can't open by full path, and it says so if Java is missing.
3. From a terminal in the project folder: `java -jar LudoHawk.jar`

**Admin login** (Manage Questions on the main menu): username `test`, password `test123`. There is one predefined
administrator and no registration. After 5 wrong logins in a row, logging in is blocked for 60 seconds.

**Files the game creates**, always next to `LudoHawk.jar` (not in the folder Java was started from):
- `questions.csv` - when the first game starts, filled with the 40 built-in questions if it isn't there yet
- `history.csv` - when the first game is finished; one row per finished game
- `admin.txt` - at the first admin login attempt; holds only a salted hash of the password

If saving a finished game fails (for example while `history.csv` is open in Excel), the results screen says why and
offers Retry.

**Build and test** (JDK 19+ on PATH; JUnit is included in `lib/`):
```
build.bat       ./build.sh       (builds LudoHawk.jar)
test.bat        ./test.sh        (runs all tests; ends with "All tests passed.")
```

## Running it

You need JDK 19 or newer to build. To only play, see "For graders" above.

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

## Question bank

The questions asked on question squares are kept in `questions.csv` next to `LudoHawk.jar`, in UTF-8. If the file
isn't there when a game starts, it is created with the 40 built-in questions from the course lectures (13 easy,
14 medium, 13 hard);
an existing file is never replaced. The file is read again for every new game. If it can't be read, the game says so
when it starts. When editing it in Excel, keep every question on one line and save it as "CSV UTF-8". The lecture and
slide behind each built-in question are listed in `docs/questions/question_sources.md`.

## Question management login

Manage Questions on the main menu asks for the administrator login. There is one predefined administrator,
and no way to register another. Its account is kept in `admin.txt` next to `LudoHawk.jar`, created the first
time someone tries to log in. The file holds only a salted PBKDF2-HMAC-SHA256 hash of the password, never the
password. If the file is damaged, logging in is refused until it is fixed; it is never silently replaced.
After 5 wrong logins in a row, logging in is blocked for 60 seconds. Leaving the management screen logs out.

## Managing questions

After logging in, the management screen lists every question with its level and correct answer. Select one to see
its four answers and edit it, or press New to add a question. A question needs text, a level, four different answers
and one marked as correct; otherwise it isn't saved and the screen says why. Delete asks first, and it is refused if
the bank would drop below 30 questions or lose its last question of a level. Every change is saved to `questions.csv`
at once (the previous version is kept as `questions.csv.bak`) and is used from the next game; a game already started
keeps its questions.

## Tests

The game rules are tested without the UI. The script runs two sets of tests: the TestKit checks from
iteration 1 (`test/RunTests.java`) and the JUnit 5 tests added in iteration 2 (`test/junit`). JUnit comes with
the project in `lib/`, so nothing has to be installed. It is only used for testing, not in `LudoHawk.jar`.

```
test.bat        (Windows)
./test.sh       (Mac / Linux)
```

## Project layout

The code follows MVC, as the course requires:

- `src/Model` - game data and rules
- `src/View` - Swing screens, no game logic in here
- `src/Controller` - takes the user's actions, calls the model, updates the screens
- `test` - rule tests, run with `test.bat` / `test.sh`
