# Ludo-Hawk

Ludo, built for the Software Engineering and Software Quality Assurance course at the University of Haifa.
Group HAWK: Mohammed Majdoub, Weam Atwa, Samir Elias, Fawzi Saied Ahmad.

## Running it

You need JDK 19 or newer.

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

## Question management login

Manage Questions on the main menu asks for the administrator login. There is one predefined administrator,
and no way to register another. Its account is kept in `admin.txt` next to `LudoHawk.jar`, created the first
time someone tries to log in. The file holds only a salted PBKDF2-HMAC-SHA256 hash of the password, never the
password. If the file is damaged, logging in is refused until it is fixed; it is never silently replaced.
After 5 wrong logins in a row, logging in is blocked for 60 seconds. Leaving the management screen logs out.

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
