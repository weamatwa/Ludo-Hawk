# Bonus Acceptance Plan: HAWK Skybound

Manual cases for the bonus version. The automated tests check rules, numbers and files (see
`docs/testing/Bonus_traceability.md`); this plan checks what only a person can see: that the program starts on a real
computer, looks right, and can be used from start to end.

Build under test: commit `________` · file `LudoHawk-Skybound.jar` · built on `________`

## Rules for the tester

1. The columns **Result**, **Tester** and **Date** are empty on purpose. The person who ran the case fills them in,
   after running it. Nobody fills them in for somebody else.
2. Result is `Pass`, `Fail` or `Blocked`. For `Fail`, write the case, what was seen and a screenshot name in the table
   "Problems found".
3. Nobody tests only their own work: another member runs the case.
4. Use a copy of the game folder, so your own files stay as they are. The game writes `history.csv` and `skybound_*`
   files next to the jar.
5. Never write a password in this file or show it in a screenshot. The administrator's password is given separately.
6. **After merge** in the "Needs" column: the behaviour comes from another branch (online question bank, administrator
   login, Demo Director). Run the case on `main` after that branch is merged.

## What is needed

- Computer 1 and computer 2, with Windows 10 or 11 and Java 21 or newer (`java -version`).
- A clean folder with the game: `LudoHawk-Skybound.jar`, `run_skybound.bat`, `supabase.properties` and
  `lib\javafx-sdk`. No `history.csv` and no `skybound_*` files.
- An internet connection that can be switched off.

## A. Start

| ID | Case | Needs | Steps | Expected result | Result | Tester | Date |
|---|---|---|---|---|---|---|---|
| BA-01 | First start in a clean folder | | 1. Write down the output of `java -version`. 2. Double-click `run_skybound.bat`. | The game opens in full screen, with no error window. "Who is playing?" is asked before the menu can be used. | | | |
| BA-02 | Opening flight | | 1. Start the game and don't touch anything. 2. Close it, start again and press Space during the flight. 3. Turn Settings > Opening flight off and start again. | 1. The flight takes about 15 seconds and ends on the menu or the sign-in. 2. The key ends it at once. 3. There is no flight. | | | |
| BA-03 | Play as guest | | 1. Choose Play as Guest. 2. Choose Play, then Ranked. | The menu shows "Guest". Ranked asks to sign in; the other modes can be played. | | | |
| BA-04 | Account | | 1. Sign Up with a new name and a password of 6 characters or more. 2. Close and start again. 3. Sign out. 4. Sign in with a wrong password five times. 5. Wait a minute and use the right one. | 2. The same player is still signed in. 4. "The name or the password is wrong."; after the fifth try the game says how many seconds to wait. 5. Signing in works. `skybound_accounts.txt` doesn't contain the password. | | | |
| BA-05 | Classic screens | | 1. In a terminal in the game folder run `run_skybound.bat --classic`. 2. Play an Easy game for a few turns. 3. Do the same with `LudoHawk.jar`. | Both times the original Swing screens open, and they look and work as in Iteration 3. | | | |

## B. Playing

| ID | Case | Needs | Steps | Expected result | Result | Tester | Date |
|---|---|---|---|---|---|---|---|
| BA-06 | Whole Easy game | | 1. Play > Classic > This computer, two people, Easy. 2. Play to the end. While the dice roll, click Roll and press Space many times. | One roll at a time; a piece leaves its castle only on a 6; nothing happens twice. At the end the winner is shown with Hunt Report, Replay, New Game and Main Menu. | | | |
| BA-07 | Dice and movement on Medium and Hard | | 1. Start a Medium and then a Hard game. 2. For ten rolls of each, compare both dice, the text beside them and the squares the piece walks. | Steps = step die × (second die − 1). The dice on the board, the text and the walk agree. | | | |
| BA-08 | Questions and surprises | | 1. Play a Hard game until there were three questions and three surprises. 2. Answer once with the mouse and once with keys 1-4. 3. Watch for a "Move opponent back" that puts a piece on a question square, and for "Lose a turn" after a 6. | Hebrew is written right to left and complete. A right answer moves forward, a wrong one back. The **owner** of the pushed piece is asked, then the other player's turn goes on. After a 6 only the extra roll is lost. If step 3 didn't happen, write that down. | | | |
| BA-09 | Board views | | 1. In a game drag the board, use the wheel, then press C. 2. Press B twice. 3. In both views click a piece that may move. | The board turns and zooms; C goes back to the first view; B changes between 3D and flat. The clicked piece is the one that moves. | | | |
| BA-10 | Capture | | 1. Capture a piece at speed ×1. 2. Capture another and press S during the scene. 3. Take a piece from the player who captured yours. | The hawk carries the piece to its own castle. S ends the scene, and the board is right. The revenge is shown from behind the hawk. | | | |
| BA-11 | Hawk Vision | | 1. Sign in with a new account (Bronze). 2. Press V on your turn, before and after a roll. 3. Open the "i". 4. Use it until none is left. | Landing squares and one plain sentence are shown; the "i" shows the exact numbers. The number of uses goes down from 3 to 0, and then it can't be used. | | | |

## C. Question bank and administrator

| ID | Case | Needs | Steps | Expected result | Result | Tester | Date |
|---|---|---|---|---|---|---|---|
| BA-12 | Administrator login | After merge | 1. Menu > Questions. 2. Log in with user `test` and a wrong password. 3. Log in with the right one. 4. Close the window and open Questions again. | 2. It is refused with a clear message. 3. The list of questions opens. 4. The login is asked for again, unless the administrator is signed in as the player. | | | |
| BA-13 | Login without internet | After merge | 1. Switch the internet off. 2. Menu > Questions, log in with the right password. 3. Switch it on and try again. | 2. The message says there is no connection, not that the password is wrong. 3. The login works. | | | |
| BA-14 | An edit is seen in the next game | After merge | 1. Start a Medium game and leave it at the first turn with Save. 2. As administrator add one question with a text you will recognise, and change the text of another. 3. Continue the saved game. 4. Start new Medium games until one of the two questions comes, or look for them in Practice > Any questions. 5. Delete the added question and undo the change. | 2. The list shows both changes. 3. The saved game keeps the questions it started with. 4. The new game has the new texts. 5. The bank is as it was before. | | | |
| BA-15 | Question bank can't be reached, then Retry | After merge | 1. Start the game, then switch the internet off. 2. Start a Medium game. 3. Press Retry. 4. Switch the internet on and press Retry. | 2 and 3. A clear message with Retry; the window doesn't freeze and no game without questions starts. 4. The game starts. | | | |
| BA-16 | Start without internet | After merge | 1. Switch the internet off. 2. Start the program. 3. Play an Easy game to the end. 4. Look at History. | The menu opens. The Easy game starts at once and ends normally; it is in the history if a signed-in player played. | | | |

## D. Computer players and modes

| ID | Case | Needs | Steps | Expected result | Result | Tester | Date |
|---|---|---|---|---|---|---|---|
| BA-17 | Computer players | | 1. Menu > Watch a Game, Easy, speed ×3, to the end. 2. New Game with one person and three computer players. | 1. Sparrow, Falcon, Owl and Hawk play by themselves to the end. 2. They play only their own turns; you play yours. | | | |
| BA-18 | Quick and 2v2 | | 1. Play Quick to the end. 2. Try to start 2v2 with three players. 3. Play 2v2 with four. | 1. It ends when the first player has two pieces home. 2. The game says that four players are needed. 3. Opposite corners are partners; it ends when all eight pieces of a team are home, and both partners are first. | | | |
| BA-19 | Knockout | | 1. Try to start it with two players. 2. Play it with four to the final. | 1. Three or more are needed. 2. A round ends with the first piece home, the player furthest behind is out, and the next round starts with the others. The last one is the winner. | | | |
| BA-20 | Ranked and leagues | | 1. Sign in and look at your rank. 2. Play a Ranked game to the end. 3. Start another one and leave it without saving. | The points after the game fit the place. Leaving warns first and counts as a loss. Abilities are off in Ranked. | | | |
| BA-21 | Step Away | | 1. In a game against computer players press Esc > Step Away. 2. Wait for three turns of yours. 3. Press Esc > Step Away > I'm back. | The Owl plays for you. When you are back, the game tells what happened, and you play again. | | | |
| BA-22 | Turn clock | | 1. Settings > Turn clock > 30 s. 2. Start a game and don't play. | The seconds count down, and when they are over the game goes on without you. Set to Off, it waits. | | | |

## E. Save, look back, learn

| ID | Case | Needs | Steps | Expected result | Result | Tester | Date |
|---|---|---|---|---|---|---|---|
| BA-23 | Save and continue | | 1. In a Medium game write down where all pieces are and whose turn it is. 2. Exit game > Save and exit. 3. Start again > Continue. | Everything is where it was: pieces, turn, seats, uses of Hawk Vision. | | | |
| BA-24 | Save during a question, and the game time | | 1. Play for at least five minutes, until a question is open. 2. Write down the question and the time. 3. Save and exit, start again, Continue. 4. Play to the end and look at the time in History. | The same player is asked the same question. The time goes on from where it was, and the history has the whole time. (Known problem G-1 at commit `ce9a14a`: the time starts again at 0.) | | | |
| BA-25 | Damaged save | | 1. Save a game. 2. Change some lines of `skybound_save.txt` in Notepad. 3. Continue. | A clear message with "Delete it" and "Keep it". The game doesn't close. | | | |
| BA-26 | Hunt Report and Replay | | 1. Finish a Classic game and open Hunt Report. 2. Press Save picture. 3. Open Replay, step forward and back, then close. | The captures and answers are the ones of your game. A PNG file is next to the jar. The replay shows the same game. | | | |
| BA-27 | History | | 1. Signed in, finish one Classic and one Quick game. 2. Open History in Skybound. 3. Open it in the classic screens. 4. Open `history.csv` in Notepad. | The Classic game has one new row, the Quick game none. Both screens show the same row. The columns are the same as in Iteration 3. | | | |
| BA-28 | What if? | | 1. In a Replay press What if? at a choice. 2. Wait for the numbers. 3. Watch another choice, then press Real game. | Every choice has a chance to win. The other game is marked "What if", and Real game goes back to the true one. | | | |
| BA-29 | Sky Chronicle | | 1. Hunt Report > Watch the race in the sky. 2. Drag, use the wheel, Left, Right and 0. 3. Press Watch at a moment, then Esc. | One ribbon for each player; the moments are right. Watch opens the replay there. Esc closes it. | | | |
| BA-30 | Demo Director | After merge | 1. Press Ctrl+Shift+D. 2. Open every item once: moments, six surprises, stories. | Every item starts the scene it names. Nothing of it is written to the history, coins or ranks. | | | |
| BA-31 | The Proof | | 1. Ctrl+Shift+D > The Proof. 2. Wait until it ends. 3. Run it again and close it in the middle. | All 100 replays are the same game; the dice are near the expected shares. Closing stops it, and the game still works. | | | |
| BA-32 | Practice | After merge | 1. Answer a question wrong in a game. 2. Menu > Practice, answer it right in two rounds. | The question waits in Practice. After two right answers in a row it is gone. | | | |
| BA-33 | Progress and trophies | | 1. Signed in, finish a game with questions. 2. Menu > Progress. 3. Start the program again and look once more. | The answers are counted at the right course topic. The trophies of the game are there, also after a new start. | | | |
| BA-34 | Coins and store | | 1. Write down your coins, finish a game, compare. 2. Try to buy something too expensive. 3. Buy something, wear it and play. 4. Look at the store as a guest. | The result screen says what the coins are for, and the sum fits. 2. It can't be bought. 3. Coins go down once; the look is on the board and changes no rule. 4. A guest is asked to sign up. | | | |

## F. Online, on two computers

| ID | Case | Needs | Steps | Expected result | Result | Tester | Date |
|---|---|---|---|---|---|---|---|
| BA-35 | Room on the same Wi-Fi | Two computers, game server not reachable (block it, or use a build without a server address) | 1. Computer 1: Play > Friends, by room code > Open a Room. 2. Computer 2: type the code > Join. 3. Play ten turns. | The room says it is only for the same Wi-Fi, with a code of nine signs. If Windows asks about the firewall, allow it. Both screens show the same dice and pieces. | | | |
| BA-36 | Room through the server | Two computers in two networks, for example Wi-Fi and a phone hotspot | 1. Open a room; the code has six signs. 2. Join from the other computer. 3. Play a Medium game to the end. | Both see the same game, questions, surprises and winner. Only the player whose turn it is can act. | | | |
| BA-37 | Chat | As BA-36 | 1. Write in the room, and with T in the game. 2. Write in Hebrew. | Both see every message under the right name. Typing doesn't roll the dice. | | | |
| BA-38 | Lost connection | As BA-36 | 1. Switch off computer 2's network for a minute during a game. 2. Join again with the same name and code. 3. The host leaves the game. | 1. The Owl plays for the missing player. 2. The player gets the seat and the running game back. 3. The other computer gets a message and can finish the game there. | | | |
| BA-39 | Find a match | Two computers | 1. Choose the same mode on both and press Find a match at the same time. 2. Try it with one computer only. | 1. They get into one game. 2. After about 30 seconds computer players take the seats. | | | |

## G. Settings, screen sizes and keys

| ID | Case | Needs | Steps | Expected result | Result | Tester | Date |
|---|---|---|---|---|---|---|---|
| BA-40 | Settings are kept | | 1. Change theme, graphics, board, speed, sound and music. 2. Start the program again. | Every change is seen or heard at once, and is still there after the new start. | | | |
| BA-41 | Languages | | 1. Change to Hebrew, then Arabic. 2. Go through menu, New Game, a game, store and settings. | No English line is left except names. The text is right to left, complete, and correct for a person who reads it. | | | |
| BA-42 | Seeing and hearing | | 1. Turn on reduced motion, colour-blind marks and high contrast. 2. Interface size 140%. 3. Turn on reading aloud, if it is offered, and open a question. | No flights; players can be told apart by their signs; text is easy to read, and nothing is cut off. The question is read, or a message says there is no voice for the language. | | | |
| BA-43 | Window sizes | | 1. Press F11. 2. Make the window as small as it goes (about 1024 × 640), then 1366 × 768, then maximised. 3. At each size look at menu, New Game with four players, a game with an open question, store and Settings. | Every button can be reached, long lists scroll, nothing lies over something else. | | | |
| BA-44 | Keyboard only | | 1. Without a mouse play five turns: Space, Tab, V, 1-4, S, F, B, C, Esc. | Every key does what How to Play says. | | | |
| BA-45 | Windows scaling 125% | | 1. Windows Settings > Display > Scale 125%. 2. Start the game and repeat BA-43. 3. Click pieces and squares in the flat and the 3D board. | The same as BA-43. Text is sharp, and a click hits what is under the pointer. | | | |

## H. Delivery

| ID | Case | Needs | Steps | Expected result | Result | Tester | Date |
|---|---|---|---|---|---|---|---|
| BA-46 | Java 21 is needed | A computer or folder with Java 21, and one with Java 19 or 20 | 1. With Java 21 run `run_skybound.bat` and play five turns. 2. With the older Java run the same file, then `java -jar LudoHawk-Skybound.jar` in a terminal. 3. With the older Java start `LudoHawk.jar`. | 1. It works. 2. Skybound can't start; write down what the user sees. The README must say that Java 21 is needed. 3. The classic game works with Java 19. | | | |
| BA-47 | Build from a clean copy | JDK 21 or newer | 1. Get a fresh copy of the project into a new folder. 2. Put the JavaFX SDK into `lib\javafx-sdk`. 3. Run `build.bat`, `build_skybound.bat` and `test.bat`. | Both jars are made. The tests end with "All tests passed." | | | |
| BA-48 | Clean folder | | 1. Copy only the delivered files into a new folder with a space in its name. 2. Start, play an Easy game to the end, close. | It starts. New files are only in this folder. No name, coins or history of the team is in the delivered files. | | | |
| BA-49 | Second computer | A computer where the project was never built | 1. Do BA-48 there. 2. Then BA-07 and BA-15 (after merge). | The same as on the first computer. | | | |
| BA-50 | JavaFX is missing | | 1. In a copy rename `lib\javafx-sdk`. 2. Run `run_skybound.bat`. 3. Start `LudoHawk.jar`. | 2. The window says that JavaFX was not found. 3. The classic game works without it. | | | |

## Problems found

| Case | What was seen | Screenshot | Reported to | Fixed in |
|---|---|---|---|---|
| | | | | |

## Decision

The team fills this in after the run.

| Question | Answer |
|---|---|
| Cases passed, failed, blocked | |
| Open problems the team accepts | |
| Decision, name and date | |
