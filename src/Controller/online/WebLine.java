package Controller.online;

import java.io.IOException;
import java.util.function.Consumer;

/** A guest's connection to a room on the {@link Server}. */
final class WebLine implements Line {

    private final String code;
    private Wire wire;

    WebLine(String code) {
        this.code = code;
    }

    @Override
    public void open(Consumer<String> received, Runnable lost) throws IOException {
        wire = new Wire("/join/" + code, text -> text.lines().filter(s -> !s.isEmpty()).forEach(received), lost);
        wire.begin();
    }

    @Override
    public void send(String line) {
        wire.send("", line);
    }

    @Override
    public void finish() {
        wire.finish();
    }

    @Override
    public void close() {
        wire.close();
    }
}
