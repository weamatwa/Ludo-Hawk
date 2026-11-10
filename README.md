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

## Tests

The game rules are tested without the UI. No extra libraries needed.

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
