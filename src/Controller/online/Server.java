package Controller.online;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.time.Duration;
import java.util.concurrent.CompletionException;

/**
 * The game server on the internet, where computers in different networks meet. It only passes lines on and finds
 * opponents (its code is in the folder "server"); the game runs on the host's computer as in a room on the same Wi-Fi.
 */
public final class Server {

    /** Where the server of the folder "server" runs; without an address the game has only rooms on the same Wi-Fi. */
    private static final String HOME = "wss://hawk-skybound.hawk-skybound-server.workers.dev";
    private static final Duration CONNECT = Duration.ofSeconds(8);

    /** The server answered, but said no: there is no such room, or the code is taken. */
    public static final class Refused extends IOException {
        public final int status;

        Refused(int status) {
            super("the server answered " + status);
            this.status = status;
        }
    }

    private static HttpClient client;

    private Server() {
    }

    /** The server's address; {@code -Dskybound.server=ws://localhost:8787} uses another one for trying things out. */
    static String address() {
        return System.getProperty("skybound.server", HOME);
    }

    /** Whether this version of the game knows a server at all. */
    public static boolean isKnown() {
        return !address().isEmpty();
    }

    private static synchronized HttpClient client() {
        if (client == null) {
            client = HttpClient.newBuilder().connectTimeout(CONNECT).build();
        }
        return client;
    }

    /** Connects; takes a moment, so not on the screen's thread. */
    static WebSocket connect(String path, WebSocket.Listener listener) throws IOException {
        if (!isKnown()) {
            throw new IOException("no server");
        }
        try {
            return client().newWebSocketBuilder().connectTimeout(CONNECT).buildAsync(URI.create(address() + path),
                    listener).join();
        } catch (CompletionException | IllegalArgumentException e) {
            if (e.getCause() instanceof WebSocketHandshakeException no) {
                throw new Refused(no.getResponse().statusCode());
            }
            throw new IOException(e.getCause() == null ? e : e.getCause());
        }
    }
}
