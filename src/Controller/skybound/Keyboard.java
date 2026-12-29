package Controller.skybound;

import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/**
 * What the keys do on every screen. Esc always leaves what is on top: a sheet, a screen, or the game for the pause;
 * the keys of a running game are in {@link GameKey}.
 */
final class Keyboard {

    private final SkyboundApp app;

    Keyboard(SkyboundApp app) {
        this.app = app;
    }

    /** Every key of the window comes here first, before the control that has the focus. */
    void pressed(KeyEvent e) {
        KeyCode k = e.getCode();
        if (app.opening().isPlaying()) {
            // any key ends the opening; Alt, Ctrl and the like alone don't, so switching windows doesn't
            if (!k.isModifierKey()) {
                app.opening().skip();
            }
            e.consume();
            return;
        }
        if (k == KeyCode.F11) {
            app.changeFullScreen();
            e.consume();
            return;
        }
        if (k == KeyCode.F3) {
            app.gameScreen().toggleFps();
            e.consume();
            return;
        }
        if (k == KeyCode.D && e.isControlDown() && e.isShiftDown()) {
            if (app.isMeasuring() || !app.reception().isNobody()) { // first say who is playing
                app.openDemoDirector();
            }
            e.consume();
            return;
        }
        if (app.online().isWriting()) {
            return; // Esc there only leaves the chat's line
        }
        if (app.shell().hasSheet()) {
            if (k == KeyCode.ESCAPE) {
                var top = app.shell().topSheet();
                boolean last = app.shell().isLastSheet();
                app.shell().closeSheet(top);
                app.stopLoading(top);
                if (last || app.isPause(top)) {
                    app.director().setPaused(false);
                }
                e.consume();
            }
            return;
        }
        if (k == KeyCode.ESCAPE && app.shell().current() == app.store()) {
            app.store().stop();
            app.showMenu();
            e.consume();
            return;
        }
        if (k == KeyCode.ESCAPE && app.shell().current() == app.reception().questionsScreen()) {
            app.reception().questionsScreen().back();
            e.consume();
            return;
        }
        if (k == KeyCode.ESCAPE && app.shell().current() == app.reception().welcome()) {
            app.reception().welcome().back();
            e.consume();
            return;
        }
        if (k == KeyCode.ESCAPE && (app.shell().current() == app.playScreen() || app.shell().current() == app.setup())) {
            if (app.shell().current() == app.playScreen()) {
                app.playScreen().back();
            } else {
                app.setup().back();
            }
            e.consume();
            return;
        }
        if (app.chronicle() != null && app.shell().current() == app.chronicle().view()) {
            if (app.chronicle().key(k)) {
                e.consume();
            }
            return;
        }
        if (app.shell().current() != app.gameScreen() || app.director().flow() == null) {
            return;
        }
        if (app.theatre() != null && app.theatre().isAsking()) {
            // the fork's own buttons take the keys; Esc closes it
            if (k == KeyCode.ESCAPE) {
                app.theatre().leaveFork();
                e.consume();
            }
            return;
        }
        if (app.scene().getFocusOwner() instanceof TextInputControl) {
            return;
        }
        switch (GameKey.of(k)) {
            case PAUSE -> {
                app.showPause();
                e.consume();
            }
            case CONFIRM -> {
                if (app.gameScreen().board().isAnimating() || app.gameScreen().hasScene()) {
                    app.director().skip();
                } else {
                    app.director().primaryKey();
                }
                e.consume();
            }
            case NEXT_PIECE -> {
                app.gameScreen().board().focusNext(e.isShiftDown() ? -1 : 1);
                e.consume();
            }
            case PREVIOUS_PIECE -> {
                app.gameScreen().board().focusNext(-1);
                e.consume();
            }
            case VISION -> {
                app.director().toggleVision();
                e.consume();
            }
            case CHAT -> {
                if (app.online().write()) {
                    e.consume();
                }
            }
            case HELP -> {
                app.gameScreen().help();
                e.consume();
            }
            case FLAT_BOARD -> {
                app.changeView();
                e.consume();
            }
            case FIRST_VIEW -> {
                app.gameScreen().board().resetView();
                e.consume();
            }
            case SPEED -> {
                app.faster();
                e.consume();
            }
            case SKIP -> {
                app.director().skip();
                e.consume();
            }
            case ANSWER -> {
                if (app.gameScreen().answerKey(GameKey.answer(k))) {
                    e.consume();
                }
            }
            case NONE -> {
            }
        }
    }
}
