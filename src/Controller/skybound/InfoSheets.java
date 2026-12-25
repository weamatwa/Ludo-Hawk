package Controller.skybound;

import View.skybound.app.SkyboundShell;
import View.skybound.app.Ui;
import javafx.geometry.VPos;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;

/** How to Play and Credits. */
final class InfoSheets {

    private InfoSheets() {
    }

    static void howTo(SkyboundShell shell) {
        String[][] parts = {
            {"Goal", "Bring your four pieces around the board and home."},
            {"Modes", "Classic: all four pieces home. 2v2: opposite corners together. Knockout: each round the last "
                + "player is out. Quick: two pieces home. Ranked: Classic or 2v2 for your league."},
            {"Rolling", "A 6 brings a piece out and rolls again. Three 6s in a row end the turn. On Medium and Hard a "
                + "second die multiplies the steps: first die × (second die − 1)."},
            {"Moving", "Point at a lit piece to see its way, and click it to move. For two clicks, one to see and one to "
                + "move, turn off Move with one press in Settings."},
            {"Capturing", "Land on a lone opponent to send it back. Two pieces together are a block. Start, star and "
                + "surprise squares are safe."},
            {"Questions", "Right moves you forward, wrong moves you back: 1, 2 or 3 squares by level. Missed "
                + "questions wait in Practice."},
            {"Surprises", "Six kinds, good and bad."},
            {"The hawk", "He sits in the middle and watches. He leans forward when a piece can be captured, dives when "
                + "it is, and celebrates with the winner. A crown marks who is ahead."},
            {"Hawk Vision", "Three times a game: your landing squares, capture chances and risks."},
            {"The four players", "Green is the diamond, orange the triangle, blue the circle, red the square: on the "
                + "islands, on the flat pieces, and as the head of the 3D pieces."},
            {"Practice", "In the main menu: the questions you got wrong, until you know them. The number is how many "
                + "wait."},
            {"Watch a Game", "Four computer players play and you only watch: Sparrow is a beginner, Falcon attacks, "
                + "Owl is careful, Hawk is the strongest. They can also take a seat in your own game."},
            {"Playing online", "In Play, choose the mode and then with whom. Open a room and give friends its code; "
                + "they can be anywhere. Or find a match with players from anywhere, in every mode; in Ranked they "
                + "are near your rank. Everyone has "
                + "60 seconds for a choice. Who drops out is played by the Owl and can come back with the same name and "
                + "code. The chat (T) is seen and heard; with strangers it has ready phrases "
                + "only."},
            {"Accounts", "Sign up with a name and a password, and your rank, trophies and coins are kept, on this "
                + "computer only. A forgotten password can't be recovered. A guest can play everything except Ranked. "
                + "Only finished Classic games are kept, in the history. The administrator manages the "
                + "questions, and those games are not recorded."},
            {"Leagues", "Only Ranked moves you: winning brings you up from Bronze to Silver, Gold, Diamond, Champion, "
                + "Legend and Unreal, losing takes you down, right answers help. The highest rank at the table makes "
                + "the lobby: its computer players, questions and clock. In the other modes a higher league gives you "
                + "more help."},
            {"Coins and store", "Finishing a game pays 100 coins, winning 500 (800 on Hard), a question right for the "
                + "first time 50, a capture 25. Without an opponent stronger than Sparrow or a player at another "
                + "computer, it is half, except in Ranked. A knockout pays once, at the end. The store has sets, "
                + "symbols for your pawns, capture and victory effects, name frames, titles and boards. They change "
                + "only how things look. Coins belong to an account: a guest earns none."},
            {"Progress", "Your right answers by course topic, a round on your weakest topic, and ten trophies."},
            {"Step Away", "Esc, then Step Away: the Owl plays for you, and tells you what happened when you are back."},
            {"3D board", "Drag to turn it, wheel to come nearer, C for the first view, B for the flat board. F11 is "
                + "full screen."},
            {"Help", "In Settings: Hebrew and Arabic, questions and chat read aloud, a turn clock, quiet music, colour-blind "
                + "marks and larger text."},
            {"Stopping", "Main menu and Exit game are at the top right and in the pause (Esc). Both ask whether to save."},
            {"Keys", "Space  roll      Tab  next piece      V  vision      H  help      T  chat      1–4  answer      S  skip      F  speed      Esc  pause"}
        };
        GridPane body = new GridPane();
        body.setHgap(24);
        body.setVgap(13);
        for (int i = 0; i < parts.length; i++) {
            Label h = Ui.label(parts[i][0], "h3");
            h.setMinWidth(Region.USE_PREF_SIZE);
            GridPane.setValignment(h, VPos.TOP);
            Label t = Ui.label(parts[i][1]);
            t.setWrapText(true);
            t.setMinHeight(Region.USE_PREF_SIZE);
            body.addRow(i, h, t);
        }
        Region[] s = new Region[1];
        s[0] = shell.sheet("How to Play", SkyboundShell.scroll(body, Math.min(400, shell.getHeight() - 200)), Ui.button("Close", "primary",
                () -> shell.closeSheet(s[0])));
    }

    static void credits(SkyboundShell shell) {
        Label t = Ui.label("HAWK Skybound is drawn and voiced entirely in code: every tile, gem, cloud and feather is "
                + "painted procedurally, the hawk is a keyframed vector illustration, and every sound is "
                + "synthesized when the game starts. No recordings or fonts were downloaded, and only the app icon "
                + "is a picture that wasn't drawn in code; the type is "
                + "Georgia and Segoe UI as shipped with Windows.\n\nBuilt by Team HAWK for the Software Engineering "
                + "and Quality Assurance course, on the same model, rules and tests as the classic version.", "muted");
        t.setWrapText(true);
        Region[] s = new Region[1];
        s[0] = shell.sheet("Credits", t, Ui.button("Close", "primary", () -> shell.closeSheet(s[0])));
    }
}
