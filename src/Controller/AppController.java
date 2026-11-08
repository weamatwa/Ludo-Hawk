package Controller;

import View.MainFrame;

/** Owns the main window and moves the user between screens. */
public class AppController {

    private final MainFrame frame = new MainFrame();

    public void start() {
        frame.setVisible(true);
    }
}
