package Controller.online;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * A {@link Line} straight to another computer on the same network. Reading and writing have a thread each, so a slow network never
 * holds the screen. A quiet connection is kept alive with empty lines; one that stays silent counts as lost.
 */
final class SocketLine implements Line {

    private static final int BEAT_SECONDS = 4;
    private static final int LOST_MILLIS = 15_000;

    private final Socket socket;
    private final int longest;
    private final LinkedBlockingQueue<String> out = new LinkedBlockingQueue<>();
    private volatile boolean closed;

    /** @param longest the longest line that is accepted, in bytes; a longer one closes the connection */
    SocketLine(Socket socket, int longest) {
        this.socket = socket;
        this.longest = longest;
    }

    /** Starts both threads. */
    @Override
    public void open(Consumer<String> received, Runnable lost) throws IOException {
        socket.setTcpNoDelay(true);
        socket.setSoTimeout(LOST_MILLIS);
        thread("room writer", this::write);
        thread("room reader", () -> {
            try {
                InputStream in = new BufferedInputStream(socket.getInputStream());
                for (String s = read(in); s != null && !closed; s = read(in)) {
                    if (!s.isEmpty()) {
                        received.accept(s);
                    }
                }
            } catch (IOException | RuntimeException e) {
                // a lost connection and one that sends nonsense end the same way
            } finally {
                close();
                lost.run();
            }
        });
    }

    private static void thread(String name, Runnable run) {
        Thread t = new Thread(run, name);
        t.setDaemon(true);
        t.start();
    }

    private String read(InputStream in) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        for (int b = in.read(); b != '\n'; b = in.read()) {
            if (b < 0) {
                return null;
            }
            if (line.size() >= longest) {
                throw new IOException("line too long");
            }
            line.write(b);
        }
        return line.toString(StandardCharsets.UTF_8);
    }

    private void write() {
        try {
            OutputStream to = new BufferedOutputStream(socket.getOutputStream());
            while (!closed || !out.isEmpty()) {
                String s = out.poll(BEAT_SECONDS, TimeUnit.SECONDS);
                if (s == LAST) {
                    break;
                }
                to.write(((s == null ? "" : s) + "\n").getBytes(StandardCharsets.UTF_8));
                if (out.isEmpty()) {
                    to.flush();
                }
            }
            to.flush();
        } catch (IOException | InterruptedException e) {
            // the reader notices too and reports it
        } finally {
            close();
        }
    }

    private static final String LAST = new String("last");

    @Override
    public void send(String line) {
        out.add(line);
    }

    @Override
    public void finish() {
        out.add(LAST);
    }

    @Override
    public void close() {
        closed = true;
        try {
            socket.close();
        } catch (IOException ignored) {
            // it is closed either way
        }
    }
}
