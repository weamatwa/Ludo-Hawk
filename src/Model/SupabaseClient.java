package Model;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * The game's only way to the team's Supabase project (17.12.2026): Supabase Auth for the admin login, and the REST API
 * (PostgREST) for the question bank. Every request has a timeout, so a missing network never leaves the game waiting,
 * and carries only the publishable key and, for the admin, the short-lived access token of the login. It must be called
 * away from the Swing event thread.
 * <p>
 * Error messages never hold the key, a token or a password.
 */
public class SupabaseClient {

    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    /** What a login gives: the access token for the requests, the token to renew it, and how long it lasts. */
    public record Tokens(String accessToken, String refreshToken, long expiresInSeconds) {

        @Override
        public String toString() {
            return "Tokens[expiresInSeconds=" + expiresInSeconds + "]";
        }
    }

    private final SupabaseConfig config;
    private final HttpClient http;
    private final Duration requestTimeout;

    public SupabaseClient(SupabaseConfig config) {
        this(config, REQUEST_TIMEOUT);
    }

    /** The tests use a short timeout against a server of their own that doesn't answer. */
    SupabaseClient(SupabaseConfig config, Duration requestTimeout) {
        this.config = config;
        this.requestTimeout = requestTimeout;
        this.http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    public SupabaseConfig config() {
        return config;
    }

    // ---- Supabase Auth

    /**
     * Logs in with an email and password (grant_type=password). The password is put straight into the request body
     * and that copy is wiped afterwards; the array passed in isn't changed.
     *
     * @throws SupabaseException {@link SupabaseException.Kind#WRONG_LOGIN} for a wrong email or password
     */
    public Tokens signIn(String email, char[] password) throws SupabaseException {
        byte[] body = loginBody(email, password);
        try {
            HttpResponse<String> answer = send(request("/auth/v1/token?grant_type=password", null)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body)));
            if (answer.statusCode() == 400 || answer.statusCode() == 401) {
                throw new SupabaseException(SupabaseException.Kind.WRONG_LOGIN, answer.statusCode(),
                        "wrong username or password");
            }
            return tokens(answer);
        } finally {
            Arrays.fill(body, (byte) 0);
        }
    }

    /** Renews the login with its refresh token (grant_type=refresh_token). */
    public Tokens refresh(String refreshToken) throws SupabaseException {
        String body = "{\"refresh_token\":" + Json.quote(refreshToken) + "}";
        HttpResponse<String> answer = send(request("/auth/v1/token?grant_type=refresh_token", null)
                .POST(HttpRequest.BodyPublishers.ofString(body)));
        if (answer.statusCode() == 400 || answer.statusCode() == 401) {
            throw new SupabaseException(SupabaseException.Kind.UNAUTHORIZED, answer.statusCode(),
                    "the admin login has ended; log in again");
        }
        return tokens(answer);
    }

    /** Ends the login on the server too, so its refresh token can't be used again. */
    public void signOut(String accessToken) throws SupabaseException {
        HttpResponse<String> answer = send(request("/auth/v1/logout", accessToken)
                .POST(HttpRequest.BodyPublishers.noBody()));
        if (answer.statusCode() >= 400 && answer.statusCode() != 401) {
            throw failure(answer);
        }
    }

    /** Whether the logged-in user is a listed question admin (public.am_i_question_admin). */
    public boolean isQuestionAdmin(String accessToken) throws SupabaseException {
        HttpResponse<String> answer = send(request("/rest/v1/rpc/am_i_question_admin", accessToken)
                .POST(HttpRequest.BodyPublishers.ofString("{}")));
        check(answer);
        return Boolean.TRUE.equals(parse(answer.body()));
    }

    // ---- the REST API

    /** Rows of a table, like {@code select("questions", "select=*&order=id.asc", null)}; anon when the token is null. */
    public List<Map<String, Object>> select(String table, String query, String accessToken) throws SupabaseException {
        return rows(send(request("/rest/v1/" + table + "?" + query, accessToken).GET()));
    }

    /** Adds one row and returns it as stored. */
    public List<Map<String, Object>> insert(String table, String json, String accessToken) throws SupabaseException {
        return rows(send(request("/rest/v1/" + table, accessToken).header("Prefer", "return=representation")
                .POST(HttpRequest.BodyPublishers.ofString(json))));
    }

    /** Changes the rows the filter picks, like {@code id=eq.4}, and returns them as stored: none if none was changed. */
    public List<Map<String, Object>> update(String table, String filter, String json, String accessToken)
            throws SupabaseException {
        return rows(send(request("/rest/v1/" + table + "?" + filter, accessToken)
                .header("Prefer", "return=representation")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(json))));
    }

    /** Deletes the rows the filter picks and returns them: none if none was deleted. */
    public List<Map<String, Object>> delete(String table, String filter, String accessToken) throws SupabaseException {
        return rows(send(request("/rest/v1/" + table + "?" + filter, accessToken)
                .header("Prefer", "return=representation").DELETE()));
    }

    /** A value for a filter, like {@code "eq." + encode("a b")}. */
    static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    // ---- the requests

    private HttpRequest.Builder request(String path, String accessToken) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(config.url() + path)).timeout(requestTimeout)
                .header("apikey", config.publishableKey())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json");
        if (accessToken != null) {
            b.header("Authorization", "Bearer " + accessToken);
        }
        return b;
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws SupabaseException {
        try {
            return http.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            throw new SupabaseException(SupabaseException.Kind.NETWORK, 0,
                    "the online question database didn't answer in time; check the internet connection");
        } catch (IOException e) {
            throw new SupabaseException(SupabaseException.Kind.NETWORK, 0,
                    "the online question database can't be reached; check the internet connection");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SupabaseException(SupabaseException.Kind.NETWORK, 0, "the request was stopped");
        }
    }

    private static List<Map<String, Object>> rows(HttpResponse<String> answer) throws SupabaseException {
        check(answer);
        Object value = parse(answer.body());
        if (!(value instanceof List<?> list)) {
            throw new SupabaseException(SupabaseException.Kind.SERVER, answer.statusCode(),
                    "the online question database gave an answer the game can't read");
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> typed = (List<Map<String, Object>>) list;
        for (Object row : list) {
            if (!(row instanceof Map)) {
                throw new SupabaseException(SupabaseException.Kind.SERVER, answer.statusCode(),
                        "the online question database gave an answer the game can't read");
            }
        }
        return typed;
    }

    private static Tokens tokens(HttpResponse<String> answer) throws SupabaseException {
        check(answer);
        if (parse(answer.body()) instanceof Map<?, ?> map && map.get("access_token") instanceof String access
                && map.get("refresh_token") instanceof String refresh && map.get("expires_in") instanceof Number in) {
            return new Tokens(access, refresh, in.longValue());
        }
        throw new SupabaseException(SupabaseException.Kind.SERVER, answer.statusCode(),
                "the login answer can't be read");
    }

    private static Object parse(String body) throws SupabaseException {
        try {
            return Json.parse(body == null || body.isBlank() ? "null" : body);
        } catch (IllegalArgumentException e) {
            throw new SupabaseException(SupabaseException.Kind.SERVER, 0,
                    "the online question database gave an answer the game can't read");
        }
    }

    private static void check(HttpResponse<String> answer) throws SupabaseException {
        if (answer.statusCode() >= 200 && answer.statusCode() < 300) {
            return;
        }
        throw failure(answer);
    }

    /** What went wrong, from the status and PostgREST's error code; only the database's own message is shown. */
    static SupabaseException failure(HttpResponse<String> answer) {
        int status = answer.statusCode();
        String code = null;
        String message = null;
        try {
            if (Json.parse(answer.body()) instanceof Map<?, ?> map) {
                code = map.get("code") instanceof String c ? c : null;
                message = map.get("message") instanceof String m ? m : null;
            }
        } catch (IllegalArgumentException | NullPointerException e) {
            // not JSON: the status is enough
        }
        if (status == 429) {
            return new SupabaseException(SupabaseException.Kind.RATE_LIMITED, status,
                    "too many requests in a short time; wait a minute and try again");
        }
        if ("P0001".equals(code) && message != null) {
            // raised by the database's own rules (the 30-question minimum, the last question of a level)
            return new SupabaseException(SupabaseException.Kind.REFUSED, status, message);
        }
        if ("23514".equals(code) || "23502".equals(code) || "22P02".equals(code)) {
            return new SupabaseException(SupabaseException.Kind.REFUSED, status,
                    "the database refused the question: a field is missing or not allowed");
        }
        if ("23505".equals(code)) {
            return new SupabaseException(SupabaseException.Kind.REFUSED, status,
                    "the database already has a question with that id");
        }
        if ("42501".equals(code) || status == 403) {
            return new SupabaseException(SupabaseException.Kind.FORBIDDEN, status,
                    "the database refused the change: only the question admin may change questions");
        }
        if (status == 401) {
            return new SupabaseException(SupabaseException.Kind.UNAUTHORIZED, status,
                    "the admin login has ended or isn't valid; log in again");
        }
        return new SupabaseException(SupabaseException.Kind.SERVER, status,
                "the online question database answered with an error (" + status + ")");
    }

    /** {"email":"...","password":"..."} as UTF-8, built without making a String of the password. */
    private static byte[] loginBody(String email, char[] password) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] head = ("{\"email\":" + Json.quote(email) + ",\"password\":\"").getBytes(StandardCharsets.UTF_8);
        out.writeBytes(head);
        char[] escaped = escape(password);
        ByteBuffer bytes = null;
        try {
            bytes = StandardCharsets.UTF_8.newEncoder().encode(CharBuffer.wrap(escaped));
            byte[] middle = new byte[bytes.remaining()];
            bytes.get(middle);
            out.writeBytes(middle);
            Arrays.fill(middle, (byte) 0);
        } catch (CharacterCodingException e) {
            // a lone half of a character pair: send what the encoder can't read as it is; the login just fails
        } finally {
            Arrays.fill(escaped, '\0');
            if (bytes != null && bytes.hasArray()) {
                Arrays.fill(bytes.array(), (byte) 0);
            }
        }
        out.writeBytes("\"}".getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }

    private static char[] escape(char[] password) {
        StringBuilder b = new StringBuilder();
        for (char c : password) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                default -> {
                    if (c < 0x20) {
                        b.append(String.format("\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
                }
            }
        }
        char[] out = new char[b.length()];
        b.getChars(0, b.length(), out, 0);
        b.setLength(0);
        for (int i = 0; i < out.length; i++) {
            b.append('\0');
        }
        return out;
    }
}
