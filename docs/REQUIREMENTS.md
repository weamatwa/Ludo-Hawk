# Requirements: where each one is, and what proves it

One row per requirement of the SRS: the code that does it and the tests that check it. The code is in `src/Model` unless
the name is a controller (`src/Controller`) or a screen (`src/View`). Test classes are under `test/`, and `test.bat` runs them all.

- Every single test method, its owner and its status: `docs/testing/T3.13_traceability.md`.
- What is checked by hand: `docs/acceptance/T2.14_Acceptance_Plan.md`.
- `RequirementsDocTest` fails when a class or method named here no longer exists, so this page can't go out of date
  in silence.

## Setup and board

| Req | What | Code | Tests |
|---|---|---|---|
| FR-01 | 2, 3 or 4 players and a level (Easy, Medium, Hard), fixed for the game | `GameSetup.validate`, `Difficulty` | `BigBoardViewTest`, `BigBoardGameTest`, `DiceRulesTest` |
| FR-02 | Name up to 30 characters, unique name and colour, message next to the field; not changed during the game | `GameSetup.validate`, `Player.cleanName` | `PostAuditGuiTest$PlainNames`, `LongNameLinesTest` |
| FR-03 | All pieces start in the castle, the clock starts, turns in entry order | `Game.start` | `DiceAndTurnsTest` |
| FR-04 | Board by level: 52-square track, plus 64 on Medium, plus 64 and 72 on Hard; a 6-square home path per colour | `BoardFactory.creatorFor`, `EasyBoard.walk`, `RingedBoard.perimeter` | `HomeFinishTest`, `BoardCreatorTest`, `BoardRouteTest` |
| FR-05 | Start and arrow squares fixed; protected, question and surprise squares drawn again each game, in the table's numbers | `Board.drawSpecialSquares`, `Board.getProtectedCount` | `SpecialSquaresTest`, `BoardCreatorTest`, `BigBoardViewTest`, `QuestionSquareTest` |
| FR-06 | Special squares only on normal shared-track squares: not on start, arrow, lane or another special | `Board.shuffledFreeSquares` | `SpecialSquaresTest`, `BoardCreatorTest` |

## Dice and turns

| Req | What | Code | Tests |
|---|---|---|---|
| FR-07 | Only the current player rolls and moves, no new roll before the move ends | `Game.canRoll`, `Game.canMove` | `DiceAndTurnsTest`, `QuestionSquareTest`, `GameObserverTest` |
| FR-08 | Step die 1 to 6, equal chance; the only die on Easy | `StepDie`, `StepOnlyDice.roll` | `DiceAndTurnsTest`, `DiceRulesTest` |
| FR-09 | Boost (1–3) on Medium, UltraBoost (1–6) on Hard; steps = step die × (multiplier − 1) | `MultiplierDice.roll`, `BoostDice`, `UltraBoostDice`, `DiceRoll.steps` | `DiceRulesTest`, `DiceInGameTest`, `GameObserverTest`, `GameEventsScreenTest` |
| FR-10 | A piece leaves the castle only on a 6 on the step die, multiplier not used; the player may move an active piece instead | `Game.findMoves`, `Piece.enterBoard` | `CastleAndSixesTest`, `MoveChoiceTest`, `DiceInGameTest`, `GameEventsScreenTest`, … |
| FR-11 | A 6 gives another roll, also with multiplier 1 or no legal move; a third 6 in a row ends the turn | `Game.roll`, `Game.endMove` | `CastleAndSixesTest`, `DiceInGameTest`, `MoveChoiceTest`, `QuestionSquareTest`, … |
| FR-12 | A capture or a piece reaching the finish gives no extra turn | `Game.endMove` | `CastleAndSixesTest`, `FinishHomeTest`, `CaptureAndBlockTest$Capture` |
| FR-13 | No legal move: the turn passes, except after a 6 | `Game.roll`, `Game.passTurn` | `CastleAndSixesTest`, `DiceInGameTest`, `CaptureAndBlockTest$StopBeforeBlock` |
| FR-14 | A legal move must be made, even if it breaks the player's own double block | `Game.getLegalMoves` | `CastleAndSixesTest`, `CaptureAndBlockTest$DoubleBlock` |

## Moving, capturing, blocks, finish

| Req | What | Code | Tests |
|---|---|---|---|
| FR-15 | One piece per roll, the whole count; steps can't be split | `Game.stepsFor`, `Game.move` | `MovementTest`, `MoveChoiceTest` |
| FR-16 | Only pieces with a legal move can be picked; every square on the way is checked; a bad pick changes nothing | `Game.findMoves`, `Game.makeMove` | `MovementTest`, `MoveChoiceTest`, `GameControllerTest` |
| FR-17 | Clockwise; a piece passing or landing on its own arrow goes to the next inner ring with the steps left | `Board.path`, `Board.stepsToArrow` | `MovementTest`, `BoardRouteTest`, `BoardCreatorTest`, `BigBoardGameTest`, … |
| FR-18 | Landing on an unprotected square with a lone opponent piece captures it; it goes back to its castle. Any move captures | `Game.land`, `Piece.sendToCastle` | `CaptureAndBlockTest$Capture`, `CaptureAndBlockTest$StopBeforeBlock`, `QuestionSquareTest`, `GameObserverTest`, … |
| FR-19 | No capture on protected, start, surprise and finish squares; a question square is not protected | `SquareType.isSafe` | `CaptureAndBlockTest$Capture`, `SpecialSquaresTest`, `MovementTest` |
| FR-20 | Two or more pieces of one player make a double block: opponents can't pass or land, forward or back | `Game.isBlockedFor`, `Game.ownerOf` | `CaptureAndBlockTest$DoubleBlock`, `CaptureAndBlockTest$MovingBack`, `QuestionSquareTest` |
| FR-21 | A blocked piece: move another piece that can make the whole move; only if none, stop before the block; else the turn passes | `Game.firstBlock` | `CaptureAndBlockTest$StopBeforeBlock`, `MovementTest` |
| FR-22 | A piece in the home lane moves by the step die only; the player chooses which piece | `Game.stepsFor`, `Board.isInLane` | `MoveChoiceTest`, `BigBoardGameTest`, `HomeFinishTest` |
| FR-23 | Exact roll into the finish; a smaller roll moves without entering; overshoot is not allowed | `Game.reachesFinish` | `FinishHomeTest`, `MoveChoiceTest`, `HomeFinishTest`, `BigBoardGameTest`, … |
| FR-24 | A finished piece stays there, never moves and doesn't affect others | `Piece.reachHome` | `FinishHomeTest`, `MoveChoiceTest`, `HomeFinishTest`, `BoardScreenTest` |
| FR-25 | A piece landing on a question or surprise square sets it off at once; a 0-step move is no landing | `Game.activateSquareOf` | `QuestionSquareTest`, `SurpriseSquareTest`, `SurpriseEffectsTest$BackThree`, `GameControllerSurpriseTest` |
| FR-26 | Moving back never passes the piece's start square; it stops there and doesn't go back to the castle | `Game.walkBack` | `CaptureAndBlockTest$MovingBack`, `QuestionSquareTest` |

## Questions

| Req | What | Code | Tests |
|---|---|---|---|
| FR-27 | At least 30 multiple-choice questions from the course, three levels, 4 answers and one correct | `BuiltInQuestions`, `Question.problem`; without the internet `GameQuestions` | `BuiltInQuestionsTest`, `GameQuestionsTest`, `QuestionTest`, `QuestionDatabaseTest` |
| FR-28 | A question square shows a random question of its level: green easy, yellow medium, red hard; a question may repeat | `Game.askQuestionAt` | `QuestionSquareTest`, `GameObserverTest`, `PostAuditGuiTest$BandContrast` |
| FR-29 | A lone opponent on the question square is captured first, then the question; the answer doesn't undo it | `Game.land`, `Game.askQuestionAt` | `QuestionSquareTest`, `GameObserverTest`, `GameEventsScreenTest` |
| FR-30 | Everyone sees the question, only the lander answers, one confirmed answer, no time limit; then right/wrong and the correct answer | `Game.canAnswer`, `Game.answer` | `QuestionSquareTest`, `QuestionFlowTest`, `QuestionWindowTest` |
| FR-31 | A right answer moves the piece 1 / 2 / 3 squares forward (easy / medium / hard); a wrong one the same back | `Game.questionSteps` | `QuestionSquareTest`, `QuestionFlowTest` |
| FR-32 | No question of the level: an error message, no question from another level, the piece stays | `Game.getMissingQuestionLevel` | `QuestionSquareTest`, `GameObserverTest`, `QuestionFlowTest` |

## Surprises

| Req | What | Code | Tests |
|---|---|---|---|
| FR-33 | A surprise square draws one event by the table's odds and shows it; the player must carry it out | `Surprise.forDraw`, `Game.drawSurpriseAt` | `SurpriseTest`, `SurpriseSquareTest`, `SurpriseEffectsTest$Castle`, `SurpriseEffectsTest$BackThree`, … |
| FR-34 | "Move to the finish": the piece goes to the finish without an exact roll, even past a block | `Game.goToFinish` | `SurpriseEffectsTest$Finish`, `GameControllerSurpriseTest` |
| FR-35 | "Move an opponent": pick an opponent's active piece; it goes back half the roll, rounded up | `Surprise.halfOf`, `Game.moveOpponentBack` | `SurpriseTest`, `SurpriseEffectsTest$MoveOpponent`, `GameControllerSurpriseTest` |
| FR-36 | "Lose a turn": the player skips the next turn; after a 6, the extra roll is the one lost | `Game.loseTurn` | `GameTest`, `GameControllerSurpriseTest` |
| FR-37 | UltraBoost event: an extra step die and UltraBoost roll, not counted in the run of sixes | `Game.applySurprise`, `Game.setUltraBoostDie` | `GameTest`, `GameControllerSurpriseTest` |

## End, history, administrator

| Req | What | Code | Tests |
|---|---|---|---|
| FR-38 | Four pieces home: next free place, no more turns | `Game.passTurn`, `Player.isFinished` | `GameEndTest`, `DiceAndTurnsTest`, `GameObserverTest`, `HomeFinishTest`, … |
| FR-39 | The game ends when one player is left; that player is last, the clock stops, results shown | `Game.finish`, `Game.getStandings` | `GameEndTest`, `GameControllerTest`, `ResultsScreenTest`, `BigBoardGameTest`, … |
| FR-40 | One history row per finished game; an unfinished game is not saved | `HistoryFile.save` | `HistoryFileTest`, `HistoryControllerTest`, `AppHistoryFlowTest`, `GameLifecycleTest` |
| FR-41 | History from the main menu, including earlier runs, with a message when empty | `HistoryController.load`, `HistoryFile.load` | `HistoryScreenTest`, `HistoryScreenFlowTest`, `PostAuditGuiTest$PlainNames` |
| FR-42 | A failed save shows a message, keeps the result and can be retried without a duplicate row | `AppController.retrySave` | `HistoryControllerTest`, `HistorySaveTest` |
| FR-43 | Questions management needs the admin username and password; without it no screen and no answers | `AdminAuth.logIn`, `SupabaseAdminVerifier`, `AdminController.requireAdmin` | `SupabaseQuestionStoreTest`, `AdminFlowTest`, `AdminAuthTest$LoggingIn`, `QuestionManagementTest`, `UsernameTrimTest$AdminLogin` |
| FR-44 | The admin sees every question with its level, four answers and the correct one | `AdminController.shownQuestions` | `QuestionManagementTest` |
| FR-45 | The admin adds a question; one without text, four answers, a correct answer or a valid level isn't saved, with the reason | `SupabaseQuestionStore.add`, `Question.problem` | `SupabaseQuestionStoreTest`, `OnlineQuestionsTest`, `QuestionManagementTest`, `QuestionTest` |
| FR-46 | The admin edits a question; an invalid edit leaves the original unchanged | `SupabaseQuestionStore.update` | `SupabaseQuestionStoreTest`, `OnlineQuestionsTest`, `QuestionManagementTest` |
| FR-47 | Delete after confirmation; refused if it leaves fewer than 30 questions or a level empty | `SupabaseQuestionStore.delete`, `QuestionBankFile.deleteRefusal` | `SupabaseQuestionStoreTest`, `QuestionManagementTest`, `QuestionBankEditTest` |
| FR-48 | Changes are saved in the online question bank and used from the next game; leaving management ends the login | `SupabaseQuestionStore`, `AdminController.endSession` | `SupabaseQuestionStoreTest`, `OnlineQuestionsTest`, `QuestionManagementTest`, `AdminFlowTest`, `QuestionFlowTest` |

## Quality

| Req | What | Code | Tests |
|---|---|---|---|
| NFR-01 | Choosing a piece or confirming an answer updates the board within 1 s for at least 95 % of the actions (Hard, four players; 100 actions measured; no animation or waiting time) | `Game.makeMove`, `Game.answer` | `PerformanceTest` |
| NFR-02 | A new board is ready within 3 s of confirming the settings (20 boards per level) | `BoardFactory.create` | `PerformanceTest` |
| NFR-03 | Four players with 16 pieces, a full question bank, and 1,000 history games shown within 2 s | `CsvFileStore.read` | `CsvFileStoreTest`, `QuestionBankFileTest`, `HistoryScreenTest`, `BigBoardViewTest` |
| NFR-04 | Bad input, a damaged file or no write access don't crash; a message and back to the last good state | `CsvFileStore.withWriteLock`, `Csv.record` | `HistoryFileTest`, `QuestionBankFileTest`, `QuestionBankEditTest`, `AdminAccountFileTest`, … |
| NFR-05 | Every admin action is checked in the controller; the password is never kept in the game: Supabase Auth checks it (in iteration 2 it was a salted hash) | `AdminController.requireAdmin`, `SupabaseAdminVerifier`, `AdminCredential.derive` | `QuestionManagementTest`, `AdminFlowTest`, `AdminCredentialTest`, `AdminAccountFileTest` |
| NFR-06 | 5 failed logins in a row lock the login for 60 s; the message doesn't say which field was wrong | `AdminAuth.locked` | `AdminAuthTest$Lockout`, `AdminAuthTest$LoggingIn`, `AdminFlowTest` |
| NFR-07 | The whole board shows clearly at 1366×768 and above, nothing cut off | `BoardView`, `GamePanel` | `BigBoardViewTest` + by hand |
| NFR-08 | The current player is shown by name and colour; square types also have a symbol; every error says how to fix it | `BoardView`, `PlayerRow` | `BigBoardViewTest`, `NewsContrastTest`, `QuestionManagementTest` |
| NFR-09 | The same jar runs on two different computers with Java 19, no fixed paths | `CsvFileStore.besideTheJar` | `QuestionBankFileTest`, `AdminAccountFileTest` + by hand |
| NFR-10 | Game rules are tested apart from the screens, with dice that can be fixed for edge cases; unit tests for every rule | `DiceStrategy`, `Game.setDice`, `Game.setStepDie` | all `test/junit/Model` tests |

## Constraints

| Req | What | Code | Tests |
|---|---|---|---|
| CON-01 | Written in Java 19, as the course guide asks | `build.bat`, `build_skybound.bat` (`--release 19`) | all tests + by hand |
| CON-02 | MVC: game rules and data apart from the view and the controller, so a change of level or rule doesn't touch the whole system | `src/Model`, `src/View`, `src/Controller` | `MvcBoundaryTest`, all `test/junit/Model` tests |
| CON-03 | The system uses design patterns, and the choice is explained in the documents | Factory Method `BoardCreator`; Strategy `DiceStrategy`; Observer `GameListener` | `BoardCreatorTest`, `DiceRulesTest`, `GameObserverTest`, `GameEventsScreenTest` |
| CON-04 | Code kept on GitHub; every member takes part every week | - | Process, not a code test |
| CON-05 | Every code submission has a working runnable file, checked on more than one computer | `package_release.bat`, `Play HAWK.bat` | By hand: T2.14 plan |
| CON-06 | Game history in a CSV file by the course template; fields may be added, existing ones not changed or removed | `HistoryRecord.toFields` | `HistoryFileTest`, `CsvFileStoreTest` |

## Data

| Req | What | Code | Tests |
|---|---|---|---|
| DATA-01 | UTF-8 with one header line; a value with a comma is quoted; a missing file is created with the template header | `HistoryFile.header`, `Csv.quote` | `HistoryFileTest`, `QuestionBankFileTest`, `CsvTest` |
| DATA-02 | Each finished game is appended; id, level, date and names are checked first; new id = highest + 1 | `HistoryFile.save`, `CsvFileStore.highestId` | `HistoryFileTest`, `CsvFileStoreTest` |
| DATA-03 | A file with the wrong header isn't overwritten and shows an error; a broken row is hidden and the file isn't changed | `CsvFileStore.headerMatches`, `CsvFileStore.skippedRows` | `HistoryFileTest`, `HistoryScreenFlowTest`, `QuestionBankFileTest` |
| DATA-04 | The question bank and admin data are kept apart from the history | `HistoryFile` (on this computer), `SupabaseQuestionStore`, `SupabaseAdminVerifier` (online) | `CsvFileStoreTest`, `QuestionBankFileTest`, `AdminAccountFileTest` |

## Beyond the SRS: HAWK Skybound

The rules above are used as they are; these only show, choose or explain.

| Feature | Code | Tests |
|---|---|---|
| One rule set for both front ends | `src/Controller/flow/TurnFlow.java` | `TurnFlowTest`, `SkyboundStructureTest`, `MvcBoundaryTest` |
| One press moves a pawn | `src/View/skybound/app/PawnPress.java` | `PawnPressTest` |
| The hawk watches from the middle and reacts | `src/View/skybound/app/HawkActor.java` | `HawkActorTest` |
| Hawk Vision, exact capture chances | `src/Analysis/HawkVision.java` | `HawkVisionTest` |
| Four computer players | `src/Analysis/flock/FlockBot.java` | `FlockTest` |
| Fork in the Wind, "What if?" | `src/Analysis/fork/Fork.java` | `ForkTest`, `OddsTest` |
| Save, continue, replay | `src/Controller/record/SaveFile.java` | `SaveFileTest`, `ProofTest` |
| Practice, topics, trophies | `src/Analysis/academy/Nest.java` | `AcademyTest`, `ProgressTest` |
| Leagues, coins, store | `src/Analysis/store/Wallet.java` | `LeagueTest`, `WalletTest`, `EarningsTest` |
| Accounts on this computer | `src/Analysis/account/Accounts.java` | `AccountsTest`, `AccountStoreTest` |
| Online rooms | `src/Controller/online/RoomHost.java` | `RoomTest`, `WebRoomTest` |
| English, Hebrew, Arabic | `src/View/skybound/app/WordList.java` | `WordsTest`, `AccountWordsTest`, `StoreWordsTest` |
| Rider scenes: draw, capture, podium | `src/View/skybound/app/CutScene.java` | `CutSceneTest`, `SkyDrawTest`, `StrikeTimingTest`, `SkyPodiumTest` |
| Classic screens where 3D can't run | `src/Controller/skybound/SkyboundMain.java` | `SkyboundMainTest` |
