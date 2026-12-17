package Model;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A stand-in for the team's Supabase project in the unit tests (17.12.2026), on this computer only: the tests never
 * touch the real database. It answers like Supabase Auth and PostgREST for what the game uses, and behaves like the
 * migration's row level security: anyone reads, only the listed admin writes, an anonymous write gets 401 with code
 * 42501, a logged-in non-admin's insert gets 403 and its update or delete changes no row. The 30-question minimum is
 * checked as the database trigger does (code P0001).
 */
final class FakeSupabase implements AutoCloseable {

    static final String KEY = "sb_publishable_test";
    static final String ADMIN_EMAIL = "admin@example.com";
    static final String ADMIN_PASSWORD = "test123";
    static final String OTHER_EMAIL = "player@example.com";
    static final String OTHER_PASSWORD = "other-pass";

    private final HttpServer server;
    final TreeMap<Integer, Map<String, Object>> rows = new TreeMap<>();
    private int nextId = 1;
    /** Valid access tokens and whose they are. */
    private final Map<String, String> accessTokens = new HashMap<>();
    private final Map<String, String> refreshTokens = new HashMap<>();
    private final AtomicInteger issued = new AtomicInteger();
    /** Every request, as "METHOD path?query" with the Authorization header's presence, for the tests to check. */
    final List<String> requests = new CopyOnWriteArrayList<>();
    final List<String> bodies = new CopyOnWriteArrayList<>();
    long expiresIn = 3600;
    /** When set, the server waits this long before answering, to test the timeouts. */
    volatile long delayMillis;
    /** When set, a refresh request counts down {@link #refreshArrived} and waits for this before it is answered. */
    volatile CountDownLatch holdRefresh;
    final CountDownLatch refreshArrived = new CountDownLatch(1);

    FakeSupabase() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    SupabaseConfig config() {
        return new SupabaseConfig(URI.create("http://127.0.0.1:" + server.getAddress().getPort()), KEY, "test",
                ADMIN_EMAIL);
    }

    /** Fills the table with the 40 built-in questions, ids 1 to 40, as the seed does. */
    FakeSupabase seeded() {
        for (Question q : BuiltInQuestions.all()) {
            rows.put(q.id(), row(q.id(), q.level().getCsvName(), q.text(), q.answers(), q.correctAnswer() + 1));
        }
        nextId = 41;
        return this;
    }

    static Map<String, Object> row(int id, String level, String text, List<String> answers, int correct) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", (long) id);
        r.put("level", level);
        r.put("question", text);
        for (int i = 0; i < 4; i++) {
            r.put("answer_" + (i + 1), answers.get(i));
        }
        r.put("correct_answer", (long) correct);
        return r;
    }

    /** Makes every access token given so far invalid, as if it had expired on the server. */
    synchronized void expireAccessTokens() {
        accessTokens.clear();
    }

    /** Makes every refresh token given so far invalid, as when the login was ended elsewhere. */
    synchronized void forgetRefreshTokens() {
        refreshTokens.clear();
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private synchronized String newToken(String email) {
        String access = "access-" + issued.incrementAndGet();
        String refresh = "refresh-" + issued.get();
        accessTokens.put(access, email);
        refreshTokens.put(refresh, email);
        return "{\"access_token\":\"" + access + "\",\"refresh_token\":\"" + refresh + "\",\"expires_in\":" + expiresIn
                + ",\"token_type\":\"bearer\"}";
    }

    private void handle(HttpExchange ex) throws IOException {
        try {
            if (delayMillis > 0) {
                Thread.sleep(delayMillis);
            }
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String auth = ex.getRequestHeaders().getFirst("Authorization");
            URI uri = ex.getRequestURI();
            requests.add(ex.getRequestMethod() + " " + uri.getPath() + (uri.getRawQuery() == null ? "" : "?"
                    + uri.getRawQuery()) + (auth == null ? "" : " [auth]"));
            bodies.add(body);
            if (!KEY.equals(ex.getRequestHeaders().getFirst("apikey"))) {
                send(ex, 401, "{\"message\":\"No API key found in request\"}");
                return;
            }
            String token = auth != null && auth.startsWith("Bearer ") ? auth.substring(7) : null;
            CountDownLatch hold = holdRefresh;
            if (hold != null && "grant_type=refresh_token".equals(uri.getRawQuery())) {
                refreshArrived.countDown();
                hold.await();
            }
            synchronized (this) {
                route(ex, uri, body, token);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            send(ex, 500, "{\"message\":\"fake server error\"}");
        }
    }

    private void route(HttpExchange ex, URI uri, String body, String token) throws IOException {
        String path = uri.getPath();
        String query = uri.getRawQuery() == null ? "" : uri.getRawQuery();
        if (token != null && !accessTokens.containsKey(token) && !path.startsWith("/auth/v1/token")) {
            send(ex, 401, "{\"code\":\"PGRST301\",\"message\":\"JWT expired\"}");
            return;
        }
        String user = token == null ? null : accessTokens.get(token);
        boolean admin = ADMIN_EMAIL.equals(user);
        switch (path) {
            case "/auth/v1/token" -> {
                @SuppressWarnings("unchecked")
                Map<String, Object> in = (Map<String, Object>) Json.parse(body);
                if (query.contains("grant_type=password")) {
                    String email = (String) in.get("email");
                    String password = (String) in.get("password");
                    boolean ok = ADMIN_EMAIL.equals(email) && ADMIN_PASSWORD.equals(password)
                            || OTHER_EMAIL.equals(email) && OTHER_PASSWORD.equals(password);
                    if (!ok) {
                        send(ex, 400, "{\"error\":\"invalid_grant\",\"error_description\":\"Invalid login credentials\"}");
                    } else {
                        send(ex, 200, newToken(email));
                    }
                } else {
                    String email = refreshTokens.remove((String) in.get("refresh_token"));
                    if (email == null) {
                        send(ex, 400, "{\"error\":\"invalid_grant\"}");
                    } else {
                        send(ex, 200, newToken(email));
                    }
                }
            }
            case "/auth/v1/logout" -> {
                if (token != null) {
                    String email = accessTokens.remove(token);
                    refreshTokens.values().removeIf(e -> e.equals(email));
                }
                send(ex, 204, "");
            }
            case "/rest/v1/rpc/am_i_question_admin" -> {
                if (user == null) {
                    send(ex, 401, "{\"code\":\"42501\",\"message\":\"permission denied for function\"}");
                } else {
                    send(ex, 200, admin ? "true" : "false");
                }
            }
            case "/rest/v1/questions" -> questions(ex, query, body, user, admin);
            default -> send(ex, 404, "{\"message\":\"not found\"}");
        }
    }

    private void questions(HttpExchange ex, String query, String body, String user, boolean admin) throws IOException {
        Map<String, String> params = new HashMap<>();
        for (String part : query.split("&")) {
            int eq = part.indexOf('=');
            if (eq > 0) {
                params.put(part.substring(0, eq), URLDecoder.decode(part.substring(eq + 1), StandardCharsets.UTF_8));
            }
        }
        Integer id = params.containsKey("id") ? Integer.valueOf(params.get("id").substring(3)) : null;
        String method = ex.getRequestMethod();
        if (method.equals("GET")) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map<String, Object> r : rows.values()) {
                if (id == null || ((Number) r.get("id")).intValue() == id) {
                    out.add(r);
                }
            }
            send(ex, 200, toJson(out));
            return;
        }
        if (user == null) {
            send(ex, 401, "{\"code\":\"42501\",\"message\":\"permission denied for table questions\"}");
            return;
        }
        switch (method) {
            case "POST" -> {
                if (!admin) {
                    send(ex, 403, "{\"code\":\"42501\",\"message\":\"new row violates row-level security policy\"}");
                    return;
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> in = (Map<String, Object>) Json.parse(body);
                if (in.containsKey("id")) {
                    send(ex, 403, "{\"code\":\"42501\",\"message\":\"permission denied for column id\"}");
                    return;
                }
                Object correct = in.get("correct_answer");
                if (!(correct instanceof Long c) || c < 1 || c > 4 || !List.of("easy", "medium", "hard")
                        .contains(in.get("level"))) {
                    send(ex, 400, "{\"code\":\"23514\",\"message\":\"new row violates check constraint\"}");
                    return;
                }
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("id", (long) nextId++);
                r.putAll(in);
                rows.put(((Number) r.get("id")).intValue(), r);
                send(ex, 201, toJson(List.of(r)));
            }
            case "PATCH" -> {
                if (!admin || id == null || !rows.containsKey(id)) {
                    send(ex, 200, "[]"); // RLS hides the row: nothing is updated, no error
                    return;
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> in = (Map<String, Object>) Json.parse(body);
                Map<String, Object> r = rows.get(id);
                r.putAll(in);
                send(ex, 200, toJson(List.of(r)));
            }
            case "DELETE" -> {
                if (!admin || id == null || !rows.containsKey(id)) {
                    send(ex, 200, "[]");
                    return;
                }
                if (rows.size() - 1 < 30) {
                    send(ex, 400, "{\"code\":\"P0001\",\"message\":\"The question wasn't deleted: the bank must keep "
                            + "at least 30 questions, and it has " + rows.size() + ".\"}");
                    return;
                }
                Map<String, Object> r = rows.remove(id);
                send(ex, 200, toJson(List.of(r)));
            }
            default -> send(ex, 405, "{}");
        }
    }

    private static String toJson(List<Map<String, Object>> list) {
        StringBuilder b = new StringBuilder("[");
        for (Map<String, Object> r : list) {
            if (b.length() > 1) {
                b.append(',');
            }
            b.append('{');
            boolean first = true;
            for (Map.Entry<String, Object> e : r.entrySet()) {
                if (!first) {
                    b.append(',');
                }
                first = false;
                b.append(Json.quote(e.getKey())).append(':');
                Object v = e.getValue();
                b.append(v instanceof String s ? Json.quote(s) : String.valueOf(v));
            }
            b.append('}');
        }
        return b.append(']').toString();
    }

    private static void send(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(status, status == 204 ? -1 : bytes.length);
        if (status != 204) {
            try (OutputStream out = ex.getResponseBody()) {
                out.write(bytes);
            }
        }
        ex.close();
    }
}
