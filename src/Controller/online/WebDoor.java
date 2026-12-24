package Controller.online;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * The host's connection to its room on the {@link Server}. All guests come through this one connection; each has a
 * {@link Line} of its own here. The server says "+id" when one comes, "-id" when one goes, and puts the id on the first
 * line of everything a guest sends.
 */
final class WebDoor {

    private final Map<String, Branch> guests = new ConcurrentHashMap<>();
    private final int longest;
    private final Consumer<Line> knock;
    private final Wire wire;

    /** @param gone runs when the server or the way to it is lost */
    WebDoor(String code, int longest, Consumer<Line> knock, Runnable gone) throws IOException {
        this.longest = longest;
        this.knock = knock;
        wire = new Wire("/host/" + code, this::received, () -> {
            guests.values().forEach(Branch::lost);
            gone.run();
        });
        wire.begin();
    }

    private void received(String text) {
        if (text.startsWith("+")) {
            Branch b = new Branch(text.substring(1));
            guests.put(b.id, b);
            knock.accept(b);
        } else if (text.startsWith("-")) {
            Branch b = guests.get(text.substring(1));
            if (b != null) {
                b.lost();
            }
        } else {
            int cut = text.indexOf('\n');
            Branch b = cut < 0 ? null : guests.get(text.substring(0, cut));
            if (b != null) {
                text.substring(cut + 1).lines().filter(s -> !s.isEmpty()).forEach(b::hear);
            }
        }
    }

    /** Sends what is waiting, then leaves; the server closes the room. */
    void finish() {
        wire.finish();
    }

    private final class Branch implements Line {
        private final String id;
        private Consumer<String> received = s -> { };
        private Runnable lost = () -> { };

        Branch(String id) {
            this.id = id;
        }

        @Override
        public void open(Consumer<String> received, Runnable lost) {
            this.received = received;
            this.lost = lost;
        }

        private void hear(String line) {
            if (!guests.containsKey(id)) {
                return;
            }
            if (line.length() > longest) {
                close();
            } else {
                received.accept(line);
            }
        }

        private void lost() {
            if (guests.remove(id) != null) {
                lost.run();
            }
        }

        @Override
        public void send(String line) {
            if (guests.containsKey(id)) {
                wire.send(id, line);
            }
        }

        @Override
        public void finish() {
            if (guests.containsKey(id)) {
                wire.send("-" + id, "-" + id);
                lost();
            }
        }

        @Override
        public void close() {
            finish();
        }
    }
}
