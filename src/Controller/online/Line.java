package Controller.online;

import java.io.IOException;
import java.util.function.Consumer;

/** One connection that carries lines of text both ways: straight to the other computer, or through the game server. */
interface Line {

    /** Starts it. {@code lost} runs once, when the connection ends for any reason. */
    void open(Consumer<String> received, Runnable lost) throws IOException;

    void send(String line);

    /** Sends what is waiting, then ends the connection. */
    void finish();

    void close();
}
