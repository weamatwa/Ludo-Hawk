# JavaFX 21.0.13 for Windows, Linux and Mac

The screens library of HAWK Skybound, from Maven Central (`org.openjfx`). It runs on Java 17 and newer, so the game runs
on Java 19. `build_skybound.bat` puts it inside `LudoHawk-Skybound.jar`.

| File | What it is |
|---|---|
| `javafx.base.jar`, `javafx.graphics.jar`, `javafx.controls.jar`, `javafx.media.jar` | the Windows files (classifier `win`), unchanged |
| `javafx.other-systems.jar` | what the Linux and Mac files have and the Windows ones don't |

`OtherSystems.java` made the last one from the files `javafx-graphics` and `javafx-media` with the classifiers `linux`,
`mac` and `mac-aarch64`. It is needed again only for a newer JavaFX:

```
java lib/javafx/OtherSystems.java FOLDER_WITH_THE_SIX_FILES
```

License: GPL v2 with the Classpath Exception, https://openjdk.org/legal/gplv2+ce.html
