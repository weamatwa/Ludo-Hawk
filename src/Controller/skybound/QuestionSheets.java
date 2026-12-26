package Controller.skybound;

import View.skybound.app.SkyboundShell;
import View.skybound.app.Ui;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;

import java.util.function.Supplier;

/** The waiting and the failure of {@link QuestionDesk}, as sheets like every other. */
final class QuestionSheets implements QuestionDesk.Screen {

    private final Supplier<SkyboundShell> shell;
    private final Runnable menu;
    /** The sheet that waits for the questions or says why there are none, or null. */
    private Region open;

    QuestionSheets(Supplier<SkyboundShell> shell, Runnable menu) {
        this.shell = shell;
        this.menu = menu;
    }

    /** Whether {@code sheet} is the one of the questions. */
    boolean isOpen(Object sheet) {
        return open != null && sheet == open;
    }

    @Override
    public void loading(Runnable stop) {
        Label text = Ui.label("Loading the questions…", "muted");
        put(shell.get().sheet("Questions", text, Ui.button("Cancel", "quiet", stop)), stop);
    }

    @Override
    public void done() {
        if (open != null) {
            shell.get().closeSheet(open);
            open = null;
        }
    }

    @Override
    public void failed(String problem, Runnable retry, Runnable stop) {
        shell.get().confirm("Questions", problem + "\nThe questions are kept online. Check the internet connection, then "
                + "choose Retry.", "Retry", "Back to menu", retry, () -> {
                    stop.run();
                    menu.run();
                });
        put((Region) shell.get().topSheet(), stop);
    }

    /** However the sheet goes away, nobody waits any more; {@code stop} does nothing once the answer was used. */
    private void put(Region sheet, Runnable stop) {
        open = sheet;
        sheet.addEventHandler(MouseEvent.MOUSE_CLICKED, e -> {
            if (e.getTarget() == sheet) {
                stop.run();
            }
        });
        sheet.sceneProperty().addListener((o, was, is) -> {
            if (is == null) {
                stop.run();
            }
        });
    }
}
