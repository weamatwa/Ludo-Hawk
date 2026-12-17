package Model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.net.ssl.SSLSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * T3.11 (Samir): what the game does with each kind of error answer from Supabase. {@link FakeSupabase} answers like a
 * healthy project; these tests use a stub answer and a server that sends one scripted answer, so the error branches
 * of {@link SupabaseClient} are reached without the real project.
 */
@DisplayName("Supabase error answers (SB-E)")
class SupabaseFailureTest {

    /** A stub HTTP answer with a status and a body, for {@link SupabaseClient#failure}. */
    private static HttpResponse<String> answer(int status, String body) {
        return new HttpResponse<>() {
            @Override
            public int statusCode() {
                return status;
            }

            @Override
            public HttpRequest request() {
                return HttpRequest.newBuilder(URI.create("http://127.0.0.1/")).build();
            }

            @Override
            public Optional<HttpResponse<String>> previousResponse() {
                return Optional.empty();
            }

            @Override
            public HttpHeaders headers() {
                return HttpHeaders.of(Map.of(), (a, b) -> true);
            }

            @Override
            public String body() {
                return body;
            }

            @Override
            public Optional<SSLSession> sslSession() {
                return Optional.empty();
            }

            @Override
            public URI uri() {
                return URI.create("http://127.0.0.1/");
            }

            @Override
            public HttpClient.Version version() {
                return HttpClient.Version.HTTP_1_1;
            }
        };
    }

    @Nested
    @DisplayName("classifying an error answer (stub answers)")
    class Classifying {

        @ParameterizedTest(name = "HTTP {0} with body {1} is {2}")
        @CsvSource(delimiter = '|', value = {
                "401 | {\"code\":\"PGRST301\",\"message\":\"JWT expired\"}                     | UNAUTHORIZED",
                "401 | {\"code\":\"42501\",\"message\":\"permission denied for table\"}       | FORBIDDEN",
                "403 | {\"code\":\"42501\",\"message\":\"new row violates row-level security\"} | FORBIDDEN",
                "403 | ''                                                                   | FORBIDDEN",
                "404 | {\"code\":\"PGRST205\",\"message\":\"no such table\"}                  | SERVER",
                "409 | {\"code\":\"23505\",\"message\":\"duplicate key\"}                     | REFUSED",
                "400 | {\"code\":\"23514\",\"message\":\"check constraint\"}                  | REFUSED",
                "400 | {\"code\":\"23502\",\"message\":\"null value\"}                        | REFUSED",
                "400 | {\"code\":\"22P02\",\"message\":\"invalid input syntax\"}              | REFUSED",
                "429 | ''                                                                   | RATE_LIMITED",
                "500 | {\"message\":\"internal error\"}                                       | SERVER",
                "503 | <html>Service Unavailable</html>                                     | SERVER"})
        @DisplayName("SB-E01: each error answer gets the kind the screens act on")
        void errorKind(int status, String body, SupabaseException.Kind expected) {
            SupabaseException e = SupabaseClient.failure(answer(status, body));
            assertEquals(expected, e.kind());
            assertEquals(status, e.status());
        }

        @Test
        @DisplayName("SB-E02: the database's own rule (code P0001) is shown with the database's own sentence")
        void databaseRuleKeepsItsMessage() {
            String sentence = "The question wasn't deleted: the bank must keep at least 30 questions.";
            SupabaseException e = SupabaseClient.failure(answer(400, "{\"code\":\"P0001\",\"message\":\""
                    + sentence + "\"}"));
            assertEquals(SupabaseException.Kind.REFUSED, e.kind());
            assertEquals(sentence, e.getMessage());
        }

        @Test
        @DisplayName("SB-E03: P0001 without a message isn't shown as an empty refusal; it is a server error")
        void databaseRuleWithoutMessage() {
            SupabaseException e = SupabaseClient.failure(answer(400, "{\"code\":\"P0001\"}"));
            assertEquals(SupabaseException.Kind.SERVER, e.kind());
            assertTrue(e.getMessage().contains("400"), e.getMessage());
        }

        @Test
        @DisplayName("SB-E04: a duplicate id is told as such")
        void duplicateIdMessage() {
            SupabaseException e = SupabaseClient.failure(
                    answer(409, "{\"code\":\"23505\",\"message\":\"duplicate key\"}"));
            assertEquals("the database already has a question with that id", e.getMessage());
        }

        @Test
        @DisplayName("SB-E05: the database's message is not shown for other errors, only the status")
        void otherMessagesAreNotShown() {
            SupabaseException e = SupabaseClient.failure(answer(500, "{\"message\":\"secret internal detail\"}"));
            assertFalse(e.getMessage().contains("secret internal detail"), e.getMessage());
            assertTrue(e.getMessage().contains("500"), e.getMessage());
        }

        @ParameterizedTest(name = "body {0}")
        @ValueSource(strings = {"", "not json", "[1, 2]", "{\"code\":"})
        @DisplayName("SB-E06: an error body that isn't a JSON object is classified by its status alone")
        void unreadableErrorBody(String body) {
            assertEquals(SupabaseException.Kind.FORBIDDEN, SupabaseClient.failure(answer(403, body)).kind());
        }

        @Test
        @DisplayName("SB-E07: an error answer without a body is classified by its status")
        void nullErrorBody() {
            assertEquals(SupabaseException.Kind.UNAUTHORIZED, SupabaseClient.failure(answer(401, null)).kind());
        }

    }

    @Nested
    @DisplayName("answers a real request gets (a server with one scripted answer)")
    class Requests {

        private HttpServer server;
        private volatile int status;
        private volatile String body;
        private volatile String location;
        private SupabaseClient client;

        @BeforeEach
        void startServer() throws IOException {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", ex -> {
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                if (location != null) {
                    ex.getResponseHeaders().add("Location", location);
                }
                ex.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
                if (bytes.length > 0) {
                    try (OutputStream out = ex.getResponseBody()) {
                        out.write(bytes);
                    }
                }
                ex.close();
            });
            server.start();
            URI url = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
            client = new SupabaseClient(new SupabaseConfig(url,
                    FakeSupabase.KEY, "test", FakeSupabase.ADMIN_EMAIL));
        }

        @AfterEach
        void stopServer() {
            server.stop(0);
        }

        private void answers(int status, String body) {
            this.status = status;
            this.body = body;
        }

        @ParameterizedTest(name = "body {0}")
        @ValueSource(strings = {"{\"id\":1}", "\"text\"", "[1, 2]", "[{\"id\":1}, 3]", "not json", "[{\"id\":"})
        @DisplayName("SB-E08: rows that aren't a JSON array of objects are refused as unreadable, not half read")
        void unreadableRows(String rows) {
            answers(200, rows);
            SupabaseException e = assertThrows(SupabaseException.class,
                    () -> client.select("questions", "select=*", null));
            assertEquals(SupabaseException.Kind.SERVER, e.kind());
            assertTrue(e.getMessage().contains("can't read"), e.getMessage());
        }

        @Test
        @DisplayName("SB-E09: an empty array is no rows, not an error")
        void emptyRows() throws SupabaseException {
            answers(200, "[]");
            assertEquals(List.of(), client.select("questions", "select=*", null));
        }

        @ParameterizedTest(name = "login answer {0}")
        @ValueSource(strings = {"{}", "{\"access_token\":\"a\",\"refresh_token\":\"r\"}",
                "{\"access_token\":1,\"refresh_token\":\"r\",\"expires_in\":3600}", "not json"})
        @DisplayName("SB-E10: a login answer without both tokens and their lifetime isn't taken as a login")
        void unreadableLogin(String login) {
            answers(200, login);
            SupabaseException e = assertThrows(SupabaseException.class,
                    () -> client.signIn(FakeSupabase.ADMIN_EMAIL, "pw".toCharArray()));
            assertEquals(SupabaseException.Kind.SERVER, e.kind());
        }

        @ParameterizedTest(name = "HTTP {0}")
        @ValueSource(ints = {400, 401})
        @DisplayName("SB-E11: a login refused with 400 or 401 is a wrong username or password")
        void refusedLogin(int refused) {
            answers(refused, "{\"error\":\"invalid_grant\"}");
            SupabaseException e = assertThrows(SupabaseException.class,
                    () -> client.signIn(FakeSupabase.ADMIN_EMAIL, "pw".toCharArray()));
            assertEquals(SupabaseException.Kind.WRONG_LOGIN, e.kind());
        }

        @Test
        @DisplayName("SB-E12: a login answered with 500 is a server error, not a wrong password")
        void loginServerError() {
            answers(500, "");
            SupabaseException e = assertThrows(SupabaseException.class,
                    () -> client.signIn(FakeSupabase.ADMIN_EMAIL, "pw".toCharArray()));
            assertEquals(SupabaseException.Kind.SERVER, e.kind());
        }

        @Test
        @DisplayName("SB-E13: a refused refresh token means the login has ended")
        void refusedRefresh() {
            answers(400, "{\"error\":\"invalid_grant\"}");
            SupabaseException e = assertThrows(SupabaseException.class, () -> client.refresh("old"));
            assertEquals(SupabaseException.Kind.UNAUTHORIZED, e.kind());
        }

        @Test
        @DisplayName("SB-E14: logging out of a login that has already ended (401) isn't an error")
        void logoutOfEndedLogin() {
            answers(401, "");
            assertDoesNotThrow(() -> client.signOut("ended"));
        }

        @Test
        @DisplayName("SB-E15: a logout the server fails (500) is reported")
        void logoutServerError() {
            answers(500, "");
            SupabaseException e = assertThrows(SupabaseException.class, () -> client.signOut("token"));
            assertEquals(SupabaseException.Kind.SERVER, e.kind());
        }

        @Test
        @DisplayName("SB-E16: a redirect is never followed, so the key can't be sent to another host")
        void redirectIsNotFollowed() {
            answers(302, "");
            location = "http://example.invalid/steal";
            SupabaseException e = assertThrows(SupabaseException.class,
                    () -> client.select("questions", "select=*", null));
            assertEquals(302, e.status());
            assertEquals(SupabaseException.Kind.SERVER, e.kind());
        }

        @ParameterizedTest(name = "answer {0}")
        @ValueSource(strings = {"\"true\"", "false", "null", "1", "[true]"})
        @DisplayName("SB-E17: the admin check reads anything but a JSON true as not an admin")
        void adminCheckNeedsTrue(String reply) throws SupabaseException {
            answers(200, reply);
            assertFalse(client.isQuestionAdmin("token"));
        }

        @Test
        @DisplayName("SB-E18: the admin check reads a JSON true as an admin")
        void adminCheckTrue() throws SupabaseException {
            answers(200, "true");
            assertTrue(client.isQuestionAdmin("token"));
        }
    }
}
