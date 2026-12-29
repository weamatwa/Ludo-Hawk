# HAWK: the bonuses

Group HAWK: Mohammed Majdoub, Weam Atwa, Samir Elias, Fawzi Saied Ahmad.
Software Engineering and Software Quality Assurance, University of Haifa.

## In short

The submission has two versions of our Ludo game, on the same model and the same rules:

- **The classic game** (`run.bat`, Java 19 or newer) is the game the assignment asks for, with Swing screens.
- **HAWK Skybound** (`run_skybound.bat`, Java 19 or newer) is the bonus: a second set of screens in JavaFX, with a 3D
  board, computer players, game analysis, online play, accounts and a store.

In Skybound, the mode **Classic** is the course's game. The other modes change only when a game is won, not what happens
in a turn.

**A quick tour.** Start Skybound and press Ctrl+Shift+D after choosing who plays (a guest is enough). The Demo Director
opens. It has a button for a capture, Hawk Vision, a question, every surprise, a victory, a replay and most of the
analysis below, so nothing has to be played to the end first.

In the tables, "Where" is what to press in Skybound, starting from the main menu unless it says something else. Source
folders are under `src/`.

## 1. Gameplay

| What we added | Where to see it | Source |
|---|---|---|
| **Computer players.** Sparrow (beginner), Falcon (attacks), Owl (careful) and Hawk (the strongest, looks one roll ahead). They choose only from the legal moves the model gives. | Play > a mode > This computer: the arrows beside a seat change who plays it | `Analysis/flock` |
| **Watch a Game.** Four computer players play and you only watch. | Watch a Game | `Controller/skybound` |
| **More modes.** 2v2 (opposite corners together), Knockout (after each round the player furthest behind is out), Quick (first with two pieces home) and Ranked. | Play > "What do you want to play?" | `Controller/record/Mode.java`, `Analysis/league` |
| **Leagues.** Ranked games move a player up or down from Bronze to Unreal. In the other modes a higher league gives some help, such as Lucky Hint and Hawk's Advice. | Play > Ranked. The help is the button "League abilities" / "Fair game" on the New Game screen | `Analysis/league` |
| **Save and continue.** Leaving a game asks whether to save it. It goes on later from the same place. | In a game: Main menu or Exit game. Then: Continue | `Controller/record/SaveFile.java` |
| **Step Away.** The Owl plays for you until you come back, and then you read what happened. Not in Ranked. | In a game: Esc > Step Away | `Analysis/progress/AwayStory.java` |
| **Turn clock and game speed.** A limit of 30 or 60 seconds, and speed x1, x2 or x3. | Settings > Playing. Speed also with the key F | `Controller/skybound` |
| **One press moves a piece.** Pointing at a piece shows where it lands, and one press moves it. | Any game. Settings > Playing brings back two presses | `PawnPress.java` in `View/skybound/app` |
| **Practice.** The questions a player got wrong, until they are known. | Practice | `Analysis/academy` |
| **Hawk's Insight.** After a person answers one of the 40 built-in questions, the game explains the right answer and names the lecture and slides. | Answer a question in a game | `Analysis/academy/Insight.java`, text in `docs/questions/insights.md` |

## 2. Looks and sound

| What we added | Where to see it | Source |
|---|---|---|
| **3D board** of marble above the clouds, with four floating islands. Drag to turn it, use the wheel to zoom. | Any game. B changes between flat and 3D, C goes back to the first view | `View/skybound/app`, `View/skybound/art` |
| **3D pieces and dice.** Each player has a sign as well as a colour: diamond, triangle, circle, square. | Any game | `Pawn3D.java`, `DiceStage3D.java` in `View/skybound/app` |
| **The Hawk Dive and the Hawk Cam.** A hawk takes the captured piece. For a revenge, or a piece that was close to home, the camera flies with the hawk. | Ctrl+Shift+D > The Hawk Dive, The Hawk Cam | `HawkStage3D.java`, `HawkCam.java` in `View/skybound/app` |
| **The riders.** Every colour has a bird with its own face: peacock, hoopoe, kingfisher and cardinal. It reacts to the game. | New Game screen, and the players' list in a game | `View/skybound/art/rider`, `RiderFace.java` in `View/skybound/app` |
| **Sky Draw.** A real draw: every player has the same chance to start, and their birds and dice show who does. | At the start of a new game. Settings > Playing > Short scenes turns this one, the Strike Cut-in and the podium off | `SkyDraw.java` in `View/skybound/app` |
| **Strike Cut-in.** The two birds of a capture meet before the hawk dives. | Any capture in a game | `StrikeCutIn.java` in `View/skybound/app` |
| **The hawk in the middle.** It sits in the middle of the board and reacts, and the pieces that are home gather around it. | Any game | `HawkActor.java` in `View/skybound/app` |
| **Sky Podium.** At the end every bird stands on an island as high as its place. | After a game | `SkyPodium.java` in `View/skybound/app` |
| **Opening flight** to the menu. Any key skips it. | When the game starts. Settings > Sound > Opening flight turns it off | `Opening.java`, `AscentView.java` in `View/skybound/app` |
| **Day and night**, and a sky that follows the race from morning to gold. | Settings > Look > Theme | `Daylight.java` in `View/skybound/app` |
| **Sound and music made in code**, without audio files. | Settings > Sound | `SoundBank.java`, `CalmMusic.java`, `HawkVoice.java` in `View/skybound/app` |
| **Three languages** for the interface: English, Hebrew and Arabic. | Settings > Language | `Words.java`, `WordList.java` in `View/skybound/app` |
| **Easier to read and see.** Colour-blind marks, high-contrast text, reduced motion, interface size from 90% to 140%, and questions and chat read aloud. | Settings > Reading and seeing | `SettingsSheet.java`, `Reader.java` in `Controller/skybound` |

## 3. Analysis

| What we added | Where to see it | Source |
|---|---|---|
| **Hawk Vision.** Where the next roll can take your pieces and the chance of a capture. The game counts every face of the dice on a private copy, so these chances are exact. The danger to your own pieces is an estimate. Three uses in a game. | In a game: the button Hawk Vision, or V | `Analysis/HawkVision.java` |
| **Hunt Report.** The race of a finished game, its key moments and its awards. "Save picture" saves it as an image. | After a game by the Classic rules: Hunt Report | `Analysis/HuntReport.java` |
| **Replay.** The whole game again, with pause and steps back and forward. | After a game: Replay | `Controller/record`, `ReplayTheatre.java` in `Controller/skybound` |
| **Fork in the Wind.** What would have happened after another choice. The game plays many simulated games for each choice and compares the chances. The numbers are estimates, and it says "Too close to call" when they don't differ clearly. | Hunt Report or Replay: What if? | `Analysis/fork` |
| **Sky Chronicle.** A finished game as ribbons in a 3D sky. | Hunt Report > Watch the race in the sky | `ChronicleView.java` in `View/skybound/app` |
| **Progress and trophies.** Right answers by course topic, practice on the weakest topic, and ten trophies. | Progress | `Analysis/progress` |
| **Hall of the Hawks.** Wins, games, captures and right answers by name. | History, under the list of games | `HallOfHawks.java` in `Controller/skybound` |

## 4. Online

| What we added | Where to see it | Source |
|---|---|---|
| **Play with friends.** One player opens a room and the others type its code. It works on the same Wi-Fi, or between networks through our game server. | Play > a mode > Friends, by room code. To join: the code field and Join on the Play screen | `Controller/online`, `server/` |
| **Find a match** with players from anywhere. In Ranked they are near your rank. Computer players take the seats that stay empty after 30 seconds. | Play > a mode > Find a match | `Controller/online/MatchSearch.java`, `server/src/match.js` |
| **Coming back.** The Owl plays for a player who drops out. The player can return with the same name and code. | Leave a room during a game and join again | `Controller/online` |
| **Chat.** Friends write freely. Strangers have only ready phrases. | In an online game: T | `ChatPanel.java` in `View/skybound/app` |
| **Online question bank.** The questions are in a Supabase PostgreSQL database. Everyone can read them, only the administrator can change them, and the database itself checks this. | Any medium or hard game in both versions. To change them: Manage Questions in the classic game; in Skybound, Questions opens a screen in the game's own look | `Model/SupabaseQuestionStore.java`, `Model/SupabaseClient.java`, `supabase/` |

## 5. Accounts and store

| What we added | Where to see it | Source |
|---|---|---|
| **Player accounts.** They keep a player's rank, trophies and coins. The password is saved only as a salted hash. Several people at one computer can each sign in at their own seat. A guest can play everything except Ranked. The files have backups, so a damaged one doesn't lose the ranks and coins. | The welcome screen, the account button on the main menu, or Sign In beside a seat on the New Game screen | `Analysis/account`, `Reception.java` in `Controller/skybound` |
| **Coins** for finishing and winning games, captures and right answers. | The main menu shows them. The store lists what pays | `Analysis/store/Earnings.java`, `Wallet.java` |
| **Store.** Six sets of dice, trail and pawns, and also symbols, capture and victory effects, name frames, titles and three boards. They change only how things look, never the rules. | Store | `Analysis/store`, `StoreScreen.java` in `View/skybound/app` |

## 6. Quality assurance beyond the requirement

| What we added | Where to see it | Source |
|---|---|---|
| **The Proof.** Replays one finished game 100 times and compares every event and position. It also rolls the dice a million times and compares them with the expected shares (chi-square test). | Ctrl+Shift+D > The Proof | `Analysis/proof` |
| **Demo Director.** The same prepared moments every time, for demonstrations and manual tests. | Ctrl+Shift+D | `DemoDirector.java`, `DemoScenarios.java` in `Controller/skybound` |
| **Tests for the bonus code too:** computer players, analysis, accounts, store, save files, online rooms and screens. | `test.bat` | `test/junit` |
| **Tests of the structure.** They read the source and fail when a part breaks the MVC boundaries. | `test.bat` | `SkyboundStructureTest.java` in `test/junit/Controller/skybound`, `MvcBoundaryTest.java` in `test/junit/Model` |
| **Tools for checking the screens.** They save pictures of the screens, or measure the time of each frame. | `run_skybound.bat --shots <folder>`, or `java -jar LudoHawk-Skybound.jar --perf` in a terminal. F3 shows the frame rate in a game | `ShotScript.java`, `PerfRun.java` in `Controller/skybound` |

## 7. Code quality

- **One model for both versions.** The rules are only in `src/Model`. Both sets of screens use it.
- **MVC in the bonus too.** The screens are in `View/skybound`, what connects them to the game is in `Controller`, and the
  calculations are in `Analysis`.
- **Design patterns with a reason.** Strategy for the modes (`Mode`) and the dice (`DiceStrategy`). Memento for the
  recording of a game (`Recording`): the seed of the dice and every decision. Save, Replay, Hawk Vision, Fork in the Wind and
  The Proof all use this one recording.
- **The classic game doesn't need the bonus.** `build.bat` builds it without JavaFX.
- **One command for the submission.** `package_release.bat` builds both versions and puts the folder together.

## 8. Known limits

- The 3D screens were tried on Windows and Linux. The jar has the parts for a Mac too, but we had no Mac to try them on.
  Without a graphics card that JavaFX can use, the board is flat; where JavaFX can't start, the classic screens open.
- Without the internet, medium and hard games ask the questions last saved on the computer, or the built-in ones. The
  administrator can sign in and change questions only online.
- Playing between different networks needs our game server. It runs on a free plan with a daily limit. When it can't be
  reached, there are only rooms on the same Wi-Fi.
- Accounts, coins and ranks are kept on one computer. A forgotten password can't be recovered. Each computer reports its
  own player's rank, so someone who changes the files could cheat.
- Only finished games by the Classic rules are written to `history.csv` and have a Hunt Report. The administrator's
  games are not recorded.
- The Sky Chronicle needs 3D graphics. Without them the Hunt Report shows the same race as a chart.
- Questions and answers stay in the language they were written in. Only the interface is translated.
- Reading aloud works only on Windows, with a voice installed for the language.
- Hawk's Insight explains only the 40 built-in questions, not questions that were added or changed later.
