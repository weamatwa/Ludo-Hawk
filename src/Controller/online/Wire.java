package Controller.online;

import java.io.IOException;
import java.net.http.WebSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * One connection to the {@link Server}. Lines that wait together travel in one message, which keeps a whole game to a
 * few messages. A "ping" every ten seconds shows both sides that the other one is there.
 */
final class Wire {

    private static final long BEAT_MILLIS = 10_000;
    private static final long LOST_MILLIS = 28_000;
    private static final int ENOUGH = 30_000;
    private static final int LONGEST = 400_000;

    /** A line for one guest ("to"), or for the only one there is (""); a null line ends the connection. */
    private record Out(String to, String line) { }

    private final LinkedBlockingQueue<Out> out = new LinkedBlockingQueue<>();
    private final Consumer<String> received;
    private final Runnable lost;
    private final WebSocket socket;
    private volatile long heard = System.nanoTime();
    private volatile boolean closed;
    private boolean told;

    /**
     * Connects. After {@link #begin} every message runs through {@code received}, one after the other; {@code lost}
     * runs once at the end.
     */
    Wire(String path, Consumer<String> received, Runnable lost) throws IOException {
        this.received = received;
        this.lost = lost;
        socket = Server.connect(path, new Ears());
        Thread t = new Thread(this::write, "server writer");
        t.setDaemon(true);
        t.start();
    }

    /** Lets the messages in, once the caller is ready for them. */
    void begin() {
        socket.request(1);
    }

    private final class Ears implements WebSocket.Listener {
        private final StringBuilder part = new StringBuilder();

        @Override
        public void onOpen(WebSocket s) {
            // nothing is asked for before begin()
        }

        @Override
        public CompletionStage<?> onText(WebSocket s, CharSequence data, boolean last) {
            heard = System.nanoTime();
            part.append(data);
            if (part.length() > LONGEST) {
                end(s);
                return null;
            }
            if (last) {
                String all = part.toString();
                part.setLength(0);
                if (!all.equals("pong") && !closed) {
                    try {
                        received.accept(all);
                    } catch (RuntimeException nonsense) {
                        end(s);
                        return null;
                    }
                }
            }
            s.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket s, int status, String why) {
            end(s);
            return null;
        }

        @Override
        public void onError(WebSocket s, Throwable error) {
            end(s);
        }
    }

    private void end(WebSocket s) {
        closed = true;
        s.abort();
        synchronized (this) {
            if (told) {
                return;
            }
            told = true;
        }
        lost.run();
    }

    void send(String to, String line) {
        out.add(new Out(to, line));
    }

    /** Sends what is waiting, then ends the connection. */
    void finish() {
        out.add(new Out("", null));
    }

    void close() {
        end(socket);
    }

    private static long millis(long since) {
        return (System.nanoTime() - since) / 1_000_000;
    }

    private void write() {
        long beat = System.nanoTime();
        try {
            Out next = null;
            while (!closed) {
                Out o = next != null ? next : out.poll(Math.max(1, BEAT_MILLIS - millis(beat)), TimeUnit.MILLISECONDS);
                next = null;
                if (millis(beat) >= BEAT_MILLIS) {
                    beat = System.nanoTime();
                    put("ping");
                }
                if (millis(heard) > LOST_MILLIS) {
                    break;
                }
                if (o == null) {
                    continue;
                }
                if (o.line() == null) {
                    socket.sendClose(WebSocket.NORMAL_CLOSURE, "").orTimeout(5, TimeUnit.SECONDS).join();
                    break;
                }
                List<String> lines = new ArrayList<>(List.of(o.line()));
                int size = o.line().length();
                for (next = out.poll(); next != null && next.line() != null && next.to().equals(o.to()) && size < ENOUGH;
                     next = out.poll()) {
                    lines.add(next.line());
                    size += next.line().length();
                }
                String text = String.join("\n", lines);
                put(o.to().isEmpty() || o.line().startsWith("-") ? text : o.to() + "\n" + text);
            }
        } catch (InterruptedException | RuntimeException e) {
            // the connection is gone
        } finally {
            end(socket);
        }
    }

    private void put(String text) {
        socket.sendText(text, true).orTimeout(20, TimeUnit.SECONDS).join();
    }
}
