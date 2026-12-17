package Model;

import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * How the game reaches the team's Supabase project: the project's URL, its publishable key, and which Supabase Auth
 * account the admin username of the login screen stands for.
 * <p>
 * Read from environment variables first, then from {@value #FILE_NAME} next to the jar. The file isn't in the
 * repository; {@code supabase.properties.example} shows what goes in it. Only the publishable key belongs here: it is
 * meant to be shipped in an app, and the database's row level security decides what it may do. A secret or
 * service-role key, a database password or the admin's password must never be put in this file, and one that looks
 * like a secret key is refused.
 *
 * @param url the project URL, like https://itogfeqnmalrdorqsgla.supabase.co
 * @param publishableKey the project's publishable (or legacy anon) key
 * @param adminUsername the username typed on the admin login screen, like test
 * @param adminEmail the email of the Supabase Auth user that username logs in as
 */
public record SupabaseConfig(URI url, String publishableKey, String adminUsername, String adminEmail) {

    public static final String FILE_NAME = "supabase.properties";

    /** The environment variables, in the same order as the keys of the file. */
    static final Map<String, String> ENVIRONMENT = Map.of(
            "url", "LUDO_SUPABASE_URL",
            "publishable_key", "LUDO_SUPABASE_PUBLISHABLE_KEY",
            "admin_username", "LUDO_ADMIN_USERNAME",
            "admin_email", "LUDO_ADMIN_EMAIL");

    /** The configuration, or why there is none; exactly one of them is set. */
    public record Loaded(SupabaseConfig config, String problem) {

        public boolean ok() {
            return config != null;
        }
    }

    @Override
    public String toString() {
        // never print the key, even a publishable one, so it doesn't end up in a log or a screenshot
        return "SupabaseConfig[url=" + url + ", adminUsername=" + adminUsername + "]";
    }

    /** From the environment, then from {@value #FILE_NAME} next to the jar. */
    public static Loaded load() {
        return load(System.getenv(), CsvFileStore.besideTheJar(FILE_NAME));
    }

    /** Same as {@link #load()} with the environment and the file given; the tests use their own. */
    static Loaded load(Map<String, String> environment, Path file) {
        Properties values = new Properties();
        if (Files.isRegularFile(file)) {
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                values.load(in);
            } catch (IOException | IllegalArgumentException e) {
                return new Loaded(null, FILE_NAME + " next to the game can't be read");
            }
        }
        for (Map.Entry<String, String> name : ENVIRONMENT.entrySet()) {
            String fromEnvironment = environment.get(name.getValue());
            if (fromEnvironment != null && !fromEnvironment.isBlank()) {
                values.setProperty(name.getKey(), fromEnvironment);
            }
        }
        String url = value(values, "url");
        String key = value(values, "publishable_key");
        String username = value(values, "admin_username");
        String email = value(values, "admin_email");
        if (url == null && key == null) {
            return new Loaded(null, "the online question database isn't set up: " + FILE_NAME
                    + " is missing next to the game");
        }
        if (url == null || key == null || username == null || email == null) {
            return new Loaded(null, FILE_NAME + " needs url, publishable_key, admin_username and admin_email");
        }
        if (looksSecret(key)) {
            return new Loaded(null, FILE_NAME + " holds a secret key; only the publishable key may be used");
        }
        URI uri;
        try {
            uri = URI.create(url.endsWith("/") ? url.substring(0, url.length() - 1) : url);
        } catch (IllegalArgumentException e) {
            return new Loaded(null, "the url in " + FILE_NAME + " isn't a web address");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !isLocal(uri)) {
            return new Loaded(null, "the url in " + FILE_NAME + " must start with https://");
        }
        return new Loaded(new SupabaseConfig(uri, key, username, email), null);
    }

    private static String value(Properties values, String name) {
        String v = values.getProperty(name);
        return v == null || v.isBlank() ? null : v.trim();
    }

    /** A Supabase secret key (sb_secret_...) or a legacy JWT whose role is service_role. */
    static boolean looksSecret(String key) {
        String k = key.toLowerCase(Locale.ROOT);
        if (k.startsWith("sb_secret_")) {
            return true;
        }
        String[] parts = key.split("\\.");
        if (parts.length == 3) {
            try {
                String payload = new String(java.util.Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
                return payload.replace(" ", "").contains("\"role\":\"service_role\"");
            } catch (IllegalArgumentException e) {
                return false;
            }
        }
        return false;
    }

    /** The tests run a server on this computer, without https. */
    private static boolean isLocal(URI uri) {
        return "http".equalsIgnoreCase(uri.getScheme())
                && ("localhost".equals(uri.getHost()) || "127.0.0.1".equals(uri.getHost()));
    }
}
