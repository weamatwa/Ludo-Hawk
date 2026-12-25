package Controller.online;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;
import java.util.Locale;

/**
 * What a player tells the others so they can join: where the room is (an IPv4 address and one of eight ports) and a
 * small secret, so nobody gets in by guessing the address. Nine letters and digits, without 0/O and 1/I/L mix-ups.
 */
public record RoomCode(int address, int door, int secret) {

    /** The first of the eight ports a room may use. */
    public static final int FIRST_PORT = 47_810;
    public static final int DOORS = 8;
    static final int SECRETS = 1024;
    private static final String LETTERS = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";

    public RoomCode {
        if (door < 0 || door >= DOORS || secret < 0 || secret >= SECRETS) {
            throw new IllegalArgumentException("not a room code");
        }
    }

    static RoomCode of(InetAddress at, int port, int secret) {
        byte[] b = at.getAddress();
        if (b.length != 4) {
            throw new IllegalArgumentException("not an IPv4 address");
        }
        return new RoomCode((b[0] & 255) << 24 | (b[1] & 255) << 16 | (b[2] & 255) << 8 | b[3] & 255,
                port - FIRST_PORT, secret);
    }

    public int port() {
        return FIRST_PORT + door;
    }

    public String host() {
        return (address >>> 24) + "." + (address >>> 16 & 255) + "." + (address >>> 8 & 255) + "." + (address & 255);
    }

    /** For example "R1M-04R-3KD". */
    @Override
    public String toString() {
        long v = (address & 0xFFFFFFFFL) << 13 | (long) door << 10 | secret;
        StringBuilder s = new StringBuilder();
        for (int i = 8; i >= 0; i--) {
            s.append(LETTERS.charAt((int) (v >>> 5 * i & 31)));
            if (i == 6 || i == 3) {
                s.append('-');
            }
        }
        return s.toString();
    }

    /** The code in {@code text}, however it was typed (small letters, spaces, O for 0), or null if it isn't one. */
    public static RoomCode parse(String text) {
        String t = text == null ? "" : text.toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "").replace('O', '0')
                .replace('I', '1').replace('L', '1');
        if (t.length() != 9) {
            return null;
        }
        long v = 0;
        for (char c : t.toCharArray()) {
            int d = LETTERS.indexOf(c);
            if (d < 0) {
                return null;
            }
            v = v << 5 | d;
        }
        return new RoomCode((int) (v >>> 13), (int) (v >>> 10 & 7), (int) (v & 1023));
    }

    /** This computer's address in its network. */
    static InetAddress ownAddress() {
        // choosing a route sends nothing; it only tells which network card would be used
        try (DatagramSocket s = new DatagramSocket()) {
            s.connect(InetAddress.getByAddress(new byte[]{8, 8, 8, 8}), 53);
            InetAddress a = s.getLocalAddress();
            if (a.getAddress().length == 4 && !a.isAnyLocalAddress()) {
                return a;
            }
        } catch (Exception ignored) {
            // no way out of this network: look at the cards themselves
        }
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    if (n.isUp() && !n.isLoopback() && a.isSiteLocalAddress() && a.getAddress().length == 4) {
                        return a;
                    }
                }
            }
        } catch (Exception ignored) {
            // no network at all
        }
        return InetAddress.getLoopbackAddress();
    }
}
