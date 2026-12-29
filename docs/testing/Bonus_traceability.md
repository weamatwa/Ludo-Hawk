# Bonus Traceability: HAWK Skybound

HAWK Skybound is the bonus front end: JavaFX screens on the same `Model` as the classic Swing game. This table connects
every bonus feature that is in the code to the place where a player sees it, its main source files, the automated tests
that check it, and the manual case that a person runs.

- Style and words follow `docs/testing/T3.13_traceability.md`. Manual cases (`BA-..`) are in
  `docs/acceptance/bonus/Bonus_acceptance_plan.md`.
- Baseline: commit `ce9a14a` on branch `bonus/skybound-acceptance`, plus the four test classes listed under
  "Tests added with this table".
- Sources are under `src/`, tests under `test/junit/`. `A.b` means method `b` of class `A`. Only the most important
  methods of a class are named.
- An automated test here checks the rules, the numbers and the files. What a screen looks like is always a manual case.
- **Verify after merge**: this row describes the target. The work is done on another branch, so the tests and the manual
  case must be checked again on `main` when it is merged.

Status values: **Covered** (the logic has automated tests; the look is still a manual case) · **Partly covered** ·
**Manual only** · **Verify after merge**.

## 1. Start and accounts

| ID | Feature | Seen in the game | Main source files | Automated tests | Manual case | Status | Gap |
|---|---|---|---|---|---|---|---|
| BF-01 | Start with Skybound or, with `--classic`, the classic screens | `run_skybound.bat` | `Controller/skybound/SkyboundMain`, `SkyboundApp` | none | BA-01, BA-05 | Manual only | The scripts don't check the Java version (gap G-3) |
| BF-02 | Opening flight, skipped by any key or click | At the start; Settings > Opening flight | `View/skybound/app/Opening`, `AscentView`, `AscentPath`, `AscentRun` | `AscentPathTest.endsOnMenu`, `smooth`, `run`, `slowFrame`; `SettingsStoreTest.whenItPlays` | BA-02 | Covered | |
| BF-03 | Player account: sign up, sign in, change password, play as guest | "Who is playing?"; name at the top of the menu | `Analysis/account/*`, `Controller/skybound/Door`, `Reception`, `AccountStore`, `View/skybound/app/WelcomeScreen`, `SignForm`, `AccountSheet` | `AccountsTest.nameRules`, `passwordRules`, `lockout`, `change`, `lines`; `SessionTest.guest`, `player`, `signedOut`; `AccountDoorTest.player`, `twoWindows`; `AccountStoreTest.fromBackup`, `failure` | BA-03, BA-04 | Covered | |
| BF-04 | Administrator login at the same door and from Questions | "Who is playing?" > Sign In; menu > Questions | `Controller/AdminDesk`, `AdminController`, `Controller/skybound/Reception`, `Model/AdminSession` | `AccountDoorTest.admin`, `sameAnswers`; `AdminDeskTest`; `AdminSessionTest`; `AdminFlowTest` | BA-12, BA-13 | Verify after merge | At the baseline Skybound still uses the local `admin.txt`; the target is the online login |

## 2. Playing

| ID | Feature | Seen in the game | Main source files | Automated tests | Manual case | Status | Gap |
|---|---|---|---|---|---|---|---|
| BF-05 | Turn flow: one prompt at a time, extra clicks ignored, results only from the model | Every game | `Controller/flow/TurnFlow`, `Beat`, `Prompt`, `Stage` | `TurnFlowTest.wholeGameEnds`, `flowMatchesDirectModel`, `inputDuringAnimation`, `diceMatchModel`; `WholeGameRulesTest.matchesPlainModel` | BA-06, BA-07, BA-08 | Covered | |
| BF-06 | Pushed piece sets off its square and its owner plays it (D1) | Question card with the owner's name | `Controller/flow/TurnFlow`, `Model/Game` | `TurnFlowTest.ownerOfPushedPieceIsAsked`; `WholeGameRulesTest.matchesPlainModel`, `lostTurnsInWholeGames`; `ResumeMidTurnTest.pushedPieceQuestion` | BA-08 | Covered | |
| BF-07 | Lose a turn after a 6 takes only the extra roll (D5) | Line "The extra roll for the 6 is lost" | `Controller/flow/TurnFlow`, `SurpriseText`, `Model/Game` | `WholeGameRulesTest.lostTurnsInWholeGames` | BA-08 | Covered | |
| BF-08 | 3D board and flat board; turn, zoom, first view | Game screen; B, C, drag, wheel | `View/skybound/app/BoardWorld`, `BoardCanvas`, `OrbitCamera`, `IslandStage3D`, `View/skybound/art/BoardLayout` | `BoardWorldTest.clickFindsTheSquare`, `tiles`; `BoardLayoutTest.routesMapOnScreen`; `IslandProjectionTest`; `OrbitArrivalTest.arrives` | BA-09 | Covered | |
| BF-09 | 3D dice that stop on the model's roll | Game screen | `View/skybound/app/DiceStage3D`, `DiceThrow`, `View/skybound/art/DieShape` | `DiceThrowTest.topFaceIsTheRoll`, `noSpoiler`, `staysOnTheTable`; `TurnFlowTest.diceMatchModel` | BA-07 | Covered | |
| BF-10 | Hawk Dive (capture) and Hawk Cam (revenge) | A capture | `View/skybound/app/CapturePath`, `HawkActor`, `HawkCam`, `HawkCamPath`, `HawkVoice`, `Analysis/Revenge`, `Analysis/Leader` | `CapturePathTest`; `HawkCamPathTest`; `HawkActorTest`; `HawkVoiceTest`; `ImpactTest`; `RevengeTest.once`, `last`; `LeaderTest.wholeGame` | BA-10 | Covered | |
| BF-11 | Hawk Vision: landing squares and exact capture chances | Hawk Vision button or V, three times a game | `Analysis/HawkVision`, `Controller/skybound/GameDirector`, `View/skybound/app/VisionView`, `LabelPlacer` | `HawkVisionTest.matchesBruteForce`, `readOnly`, `optionsAreLegalMoves`; `SkyboundStructureTest.visionLabels`; `LabelPlacerTest` | BA-11 | Covered | The count of uses is manual only |
| BF-12 | Question card in the game: keys 1-4, right-to-left Hebrew | A question square | `View/skybound/app/GameScreen`, `AnswerList`, `Controller/skybound/GameDirector` | `TurnFlowTest.wholeGameEnds`; the rules in `QuestionSquareTest` | BA-08 | Partly covered | The card itself has no automated test |
| BF-13 | Questions read from the online bank for every new game; when it can't be reached, the saved or built-in questions with a clear message | Start on New Game | `Controller/skybound/SkyboundApp`, `Model/GameQuestions`, `OnlineQuestionBank`, `SupabaseQuestionStore` | `GameQuestionsTest`; `QuestionDeskTest`; classic screens: `OnlineQuestionsTest.loadsBeforeStart`, `offlineStartsWithBuiltIn`, `offlineStartsWithCopy`, `easyStartsOffline`, `nextGameUsesChanges` | BA-14, BA-15, BA-16 | Verify after merge | At the baseline Skybound reads the local `questions.csv`; its own tests come with that branch |
| BF-14 | Question management from the Skybound menu | Menu > Questions | `Controller/AdminDesk`, `AdminController`, `View/skybound/app/QuestionsScreen` | `AdminDeskTest`; `QuestionsScreenTest`; `QuestionManagementTest`; `OnlineQuestionsTest.addOnline`, `editAndDelete`, `saveOffline` | BA-12, BA-13 | Verify after merge | |
| BF-15 | Computer players Sparrow, Falcon, Owl, Hawk; Watch a Game | New Game seats; menu > Watch a Game | `Analysis/flock/*`, `Controller/skybound/GameDirector` | `FlockTest.botsPlayOnlyLegalMoves` | BA-17 | Partly covered | No test says that Hawk is stronger than Sparrow |
| BF-16 | Modes Classic, 2v2, Knockout, Quick | Play > What do you want to play? | `Controller/record/Mode`, `TableSetup`, `SkyboundApp` | `ModeTest.ends`, `shortModes`, `teams`, `sparesPartners`, `classicUntouched`, `saved`; `ModeRulesTest.shortModesStopInTime`, `surpriseSparesPartner`, `offeredMoves`; `DoorTest.modes` | BA-18, BA-19 | Covered | The next knockout round is started by the screen code: manual only |
| BF-17 | Ranked, leagues and league abilities (Lucky Hint, Hawk's Advice) | Play > Ranked; name at the top; New Game | `Analysis/league/*`, `Controller/skybound/RankedTable`, `CareerStore`, `LeagueRow` | `LeagueTest.change`, `stakes`, `perks`, `hint`; `RankedTableTest.duoSeats`, `names`; `SaveFileTest.rankedTable`; `ProgressStoresTest.comeBack` | BA-20 | Covered | |
| BF-18 | Step Away: the Owl plays, and tells what happened | Pause > Step Away | `Analysis/progress/AwayStory`, `Controller/skybound/GameDirector` | `ProgressTest.story`, `helpedIsSaved` | BA-21 | Partly covered | The change of hands in `GameDirector` is manual only |
| BF-19 | Turn clock 30 s or 60 s | Settings > Turn clock | `Controller/skybound/GameDirector`, `SettingsSheet` | none for the clock itself | BA-22 | Manual only | |

## 3. Saving, looking back and learning

| ID | Feature | Seen in the game | Main source files | Automated tests | Manual case | Status | Gap |
|---|---|---|---|---|---|---|---|
| BF-20 | Save and continue, also in the middle of a turn | Main menu or Exit game > Save; menu > Continue | `Controller/record/SaveFile`, `Recording`, `Decision`, `SkyboundApp` | `SaveFileTest.roundTrip`, `damaged`, `kept`, `extras`; `ResumeMidTurnTest.samePromptEverywhere`, `pushedPieceQuestion` | BA-23, BA-24, BA-25 | Partly covered | **G-1**: the game time started again at 0 after Continue; fix to verify after merge |
| BF-21 | Replay with step forward and back | Victory > Replay | `Controller/skybound/ReplayTheatre`, `ReplayBot`, `Controller/record/Recording` | `TurnFlowTest.replayIsExact`; `SkyboundStructureTest.replayBotsReproduce` | BA-26 | Covered | The buttons are manual only |
| BF-22 | Hunt Report, saved as a picture; Hall of the Hawks | Victory > Hunt Report; menu > History | `Analysis/HuntReport`, `Controller/skybound/HuntReportView`, `HistorySheet` | `SkyboundStructureTest.huntReportMatchesEvents` | BA-26, BA-27 | Partly covered | Reading and writing `skybound_stats.csv` has no automated test |
| BF-23 | Fork in the Wind ("What if?") | Replay or Hunt Report > What if? | `Analysis/fork/*`, `Controller/skybound/ForkDesk`, `View/skybound/app/ForkPanel` | `ForkTest.optionsAreLegal`, `originalUnchanged`, `repeatable`, `branch`; `OddsTest.tooClose` | BA-28 | Covered | |
| BF-24 | Sky Chronicle: the race as 3D ribbons | Hunt Report > Watch the race in the sky | `Controller/skybound/SkyChronicle`, `View/skybound/app/ChronicleView`, `RibbonPath`, `RibbonMesh` | `SkyChronicleTest.ribbonsMatchReport`, `capturesAreReal`, `watchStartsAtTheRoll`; `RibbonPathTest` | BA-29 | Covered | |
| BF-25 | Demo Director: prepared moments for a presentation | Ctrl+Shift+D | `Controller/skybound/DemoDirector`, `DemoScenarios` | `SkyboundStructureTest.scenariosRepeatable`, `scenarioReachesMoment`, `demoFork` | BA-30 | Verify after merge | `demoFork` is a known failing test at the baseline; it is being fixed on another branch |
| BF-26 | The Proof: 100 replays and a million rolls | Ctrl+Shift+D > The Proof | `Analysis/proof/*`, `Controller/skybound/ProofSheet`, `View/skybound/app/ProofPanel` | `ProofTest.identical`, `fingerprintNotices`, `expectedShares`, `loadedDieIsCaught` | BA-31 | Covered | |
| BF-27 | Practice with the questions answered wrong | Menu > Practice | `Analysis/academy/Nest`, `Insight`, `Controller/skybound/NestSheet`, `NestStore` | `AcademyTest.nest`, `gone`, `allCovered`; `ProgressStoresTest.comeBack` | BA-32 | Verify after merge | Where Practice gets its questions changes with the online bank |
| BF-28 | Progress by course topic, and ten trophies | Menu > Progress | `Analysis/progress/*`, `Controller/skybound/ProgressSheet`, `LogbookStore` | `ProgressTest.answers`, `weakest`, `ofGame`, `everyTopic`; `ProgressStoresTest.comeBack`, `missingOrDamaged` | BA-33 | Covered | |
| BF-29 | Coins and store: looks only, no game advantage | Menu > Store | `Analysis/store/*`, `Controller/skybound/WalletStore`, `View/skybound/app/StoreScreen`, `StoreShelf` | `WalletTest.full`, `once`, `buy`, `equip`; `EarningsTest`; `WalletStoreTest.fromBackup`, `damagedCoins`; `StoreShelfTest.offers`; `PawnSkinTest`; `DieSkinsTest`; `BoardThemeTest` | BA-34 | Covered | |

## 4. Online

| ID | Feature | Seen in the game | Main source files | Automated tests | Manual case | Status | Gap |
|---|---|---|---|---|---|---|---|
| BF-30 | Room with a code on the same Wi-Fi | Play > Friends, by room code | `Controller/online/RoomHost`, `RoomGuest`, `RoomCode`, `SocketLine`, `Wire` | `RoomTest.codes`, `sameGame`, `comesBack`, `refusals`, `nonsense` | BA-35 | Covered | |
| BF-31 | Room through the game server | The same, code of six signs | `Controller/online/Server`, `WebDoor`, `WebLine`, `WebCode`, `server/src/index.js` | `WebRoomTest.room`, `refusals`, `leftAtTheDoor` (need a local server) | BA-36, BA-37, BA-38 | Covered | `test.bat` leaves the server tests out; they are run by hand (see "Runs") |
| BF-32 | Find a match, computer players after 30 seconds | Play > Find a match | `Controller/online/MatchSearch`, `server/src/match.js` | `WebRoomTest.fourMeet`, `friendsMeetOthers`, `moving`, `alone` (need a local server); `server/test/match.test.js` | BA-39 | Covered | `test.bat` doesn't run the server's own tests |
| BF-33 | Chat in a room | Room and online game; T | `Controller/online/ChatText`, `View/skybound/app/ChatPanel` | `RoomTest.chat`, `chatLimits` | BA-37 | Covered | |

## 5. Settings and access

| ID | Feature | Seen in the game | Main source files | Automated tests | Manual case | Status | Gap |
|---|---|---|---|---|---|---|---|
| BF-34 | Settings are kept | Settings | `Controller/skybound/SettingsStore`, `SettingsSheet`, `View/skybound/app/ViewSettings` | `SettingsStoreTest.roundTrip`, `olderFile` | BA-40 | Covered | |
| BF-35 | English, Hebrew, Arabic | Settings > Language | `View/skybound/app/Words`, `WordList` | `WordsTest.list`, `sentences`, `complete`; `StoreWordsTest`; `AccountWordsTest` | BA-41 | Covered | A person who reads the language must check the wording |
| BF-36 | Reduced motion, colour-blind marks, high contrast, interface size, reading aloud | Settings > Reading and seeing | `View/skybound/app/ViewSettings`, `Styles`, `Controller/skybound/Reader`, `View/skybound/art/SkyboundArt` | `HawkActorTest.reducedMotion`; `TrailPoolTest.none`; `BoardThemeTest.contrast` | BA-42 | Partly covered | Reading aloud is manual only |
| BF-37 | Day and night, board themes, sound and music | Settings; Store | `View/skybound/art/ThemeArt`, `View/skybound/app/Daylight`, `SoundBank`, `SoundMixer` | `BoardThemeTest.dayAndNight`; `DaylightTest`; `ImpactTest.mix`, `limit` | BA-40 | Covered | |
| BF-38 | Keyboard control and full screen | Everywhere; F11 | `Controller/skybound/SkyboundApp`, `View/skybound/app/WindowButtons` | none for the keys | BA-43, BA-44 | Manual only | |

Not tied to one feature: Windows scaling 125% (BA-45), Java 19 (BA-46), build from a clean copy (BA-47), clean folder
(BA-48), second computer (BA-49) and the jar alone (BA-50).

## Mandatory behaviour is preserved

The bonus must not change the course's game. These tests check that.

| What must stay | How it is kept | Automated tests | Manual case |
|---|---|---|---|
| Classic screens | `LudoHawk.jar` starts `Controller.Main`; Skybound also opens them with `--classic` | `GameControllerTest`, `GameLifecycleTest`, `GameEventsScreenTest`, `QuestionFlowTest`, `WindowFitTest` | BA-05 |
| Game rules | Skybound calls the same `Model.Game`; the flow only orders what is shown | `TurnFlowTest.flowMatchesDirectModel`; `WholeGameRulesTest.matchesPlainModel`; `ModeTest.classicUntouched`; all rule tests in `T3.13_traceability.md` | BA-07, BA-08 |
| D1 and D5 | Decided only in `Model.Game` | `ForcedSquareTest`; `GameTest.testLoseTurnAfterSixCancelsExtraRoll`; `ForcedSquareScreenTest.loseTurnAfterSixCancelsMessage`; `WholeGameRulesTest.lostTurnsInWholeGames` | BA-08 |
| `history.csv` format | Skybound saves through the same `Model.HistoryFile`, Classic games only | `CsvFileStoreTest`; `CsvTest`; `HistoryFileProblemsTest`; `HistorySaveTest` | BA-27 |
| MVC boundary | `Model` knows no screen; `View/skybound` knows no controller; `Analysis`, `Controller/flow` and `Controller/record` know no view and no JavaFX | `SkyboundStructureTest.boundaries`; `MvcBoundaryTest.modelStandsAlone`, `viewsDoNotUseControllers` | none |

## Open gaps

| ID | Gap | What it means | Next step |
|---|---|---|---|
| G-1 | **Bug: game time is lost by Continue.** Fixed on branch `bonus/fix-continue-clock` (`ResumeClock`, `ResumeClockTest`); verify after merge. Found on commit `ce9a14a`: `SkyboundApp.startGame` moves the clock back by the saved time before it replays the game. The start time is then moved back too, so the elapsed time begins at 0. | After Continue the clock on screen starts at 00:00:00, and a Classic game gets too short a duration in `history.csv`. Saving again also loses the earlier time. | Fix in `SkyboundApp` or `Recording.replay`, then add a test and run BA-24 |
| G-2 | **To decide:** a guest's Classic game and an administrator's are not written to `history.csv` in Skybound (`SkyboundApp.isKept`), unless a signed-in player plays along. | In the classic screens every finished game is written (FR-40). The guest screen says that nothing is kept; the README doesn't mention it. | The team decides: write it, or say it in the README |
| G-3 | Closed: JavaFX 21 is inside the jar now, so Java 19 is enough, and the start scripts check it. Before: Skybound needed Java 21, because the classes of JavaFX 23 are built for it. README named Java 19 or newer without this difference, and `run_skybound.bat` didn't check. | With Java 19 or 20 the program can end without a message, because `javaw` shows none. | Run BA-46 on Java 19 |
| G-4 | Ranks, progress and missed questions have no backup file; accounts and coins do. | A file with unreadable letters starts empty, and the next save replaces it. | Accept, or use the way of `WalletStore` |
| G-5 | The rest of the "Gap" columns above: Hall of the Hawks file, turn clock, Step Away, keys, next knockout round, reading aloud. | Only a person sees a mistake there. | The manual cases named in the row |

## Tests added with this table

| Class | Tests | What it adds to the existing tests |
|---|---|---|
| `Controller/flow/WholeGameRulesTest` | 4 | 90 whole games (3 levels, 2 to 4 players) against a plain loop on the model, every event compared in full; D1 and D5 followed from outside through 80 games |
| `Controller/flow/ResumeMidTurnTest` | 4 | A save at prompts all along a game asks the same again; a save during a pushed piece's question ends in the same game |
| `Controller/record/ModeRulesTest` | 7 | Short modes on all levels and table sizes, surprises between partners, and moves offered in every mode |
| `Controller/skybound/ProgressStoresTest` | 3 | The files for ranks, progress and missed questions: round trip, damaged, not writable |

## Runs made while writing this table

On 24 and 25.12.2026, Windows 11, Java 23.0.2. The whole suite was **not** run for this table.

| What | Result |
|---|---|
| The four new classes | 18 found, 18 passed |
| `WebRoomTest` against the server of `server/` on the same computer (wrangler 4.177.0) | 8 found, 8 passed, 0 skipped |
| `node --test` in `server/` | 10 passed |
