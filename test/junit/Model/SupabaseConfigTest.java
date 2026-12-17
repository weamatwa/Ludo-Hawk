package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** How the game finds its Supabase project (17.12.2026): supabase.properties or environment variables. */
class SupabaseConfigTest {

    @TempDir
    Path dir;

    private Path file(String text) throws Exception {
        Path f = dir.resolve(SupabaseConfig.FILE_NAME);
        Files.writeString(f, text, StandardCharsets.UTF_8);
        return f;
    }

    private static final String GOOD = "url=https://itogfeqnmalrdorqsgla.supabase.co/\npublishable_key=sb_publishable_abc\n"
            + "admin_username=test\nadmin_email=admin@example.com\n";

    @Test
    @DisplayName("SB-C01: a complete file is read; the trailing slash of the url is dropped")
    void readsFile() throws Exception {
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of(), file(GOOD));
        assertTrue(loaded.ok(), loaded.problem());
        assertEquals("https://itogfeqnmalrdorqsgla.supabase.co", loaded.config().url().toString());
        assertEquals("test", loaded.config().adminUsername());
        assertEquals("admin@example.com", loaded.config().adminEmail());
    }

    @Test
    @DisplayName("SB-C02: no file and no environment: the game says the database isn't set up")
    void missing() {
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of(), dir.resolve("none.properties"));
        assertFalse(loaded.ok());
        assertTrue(loaded.problem().contains("isn't set up"), loaded.problem());
    }

    @Test
    @DisplayName("SB-C03: environment variables win over the file")
    void environmentWins() throws Exception {
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of("LUDO_ADMIN_EMAIL", "other@example.com"), file(GOOD));
        assertEquals("other@example.com", loaded.config().adminEmail());
    }

    @Test
    @DisplayName("SB-C04: a secret key is refused, so it can't be shipped by mistake")
    void secretRefused() throws Exception {
        String text = GOOD.replace("sb_publishable_abc", "sb_secret_abc");
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of(), file(text));
        assertFalse(loaded.ok());
        assertTrue(loaded.problem().contains("secret key"));
    }

    @Test
    @DisplayName("SB-C05: a legacy service_role JWT is refused too; a legacy anon JWT is fine")
    void serviceRoleJwt() {
        String b64 = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"role\":\"service_role\"}".getBytes());
        assertTrue(SupabaseConfig.looksSecret("x." + b64 + ".y"));
        String anon = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"role\":\"anon\"}".getBytes());
        assertFalse(SupabaseConfig.looksSecret("x." + anon + ".y"));
    }

    // SB-C06 checked a missing field and a plain http url in one test; they are SB-C06a and SB-C06b now (T3.11, Samir)

    @ParameterizedTest(name = "without {0}")
    @ValueSource(strings = {"url", "publishable_key", "admin_username", "admin_email"})
    @DisplayName("SB-C06a: a file missing one of the four fields is refused, and the message names all four")
    void incomplete(String field) throws Exception {
        String text = GOOD.lines().filter(l -> !l.startsWith(field + "=")).map(l -> l + "\n")
                .reduce("", String::concat);
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of(), file(text));
        assertFalse(loaded.ok());
        assertEquals(SupabaseConfig.FILE_NAME + " needs url, publishable_key, admin_username and admin_email",
                loaded.problem());
    }

    @Test
    @DisplayName("SB-C06b: a plain http url to another computer is refused")
    void plainHttpRefused() throws Exception {
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of(), file(GOOD.replace("https://", "http://")));
        assertFalse(loaded.ok());
        assertTrue(loaded.problem().contains("must start with https://"), loaded.problem());
    }

    @Test
    @DisplayName("SB-C07: the key is never printed")
    void keyNotPrinted() throws Exception {
        SupabaseConfig config = SupabaseConfig.load(Map.of(), file(GOOD)).config();
        assertFalse(config.toString().contains("sb_publishable_abc"));
        assertNull(SupabaseConfig.load(Map.of(), file(GOOD)).problem());
    }

    @Test
    @DisplayName("SB-C08: without settings the game has no questions and no admin login, and never uses the local files")
    void unconfiguredNoFallback() throws Exception {
        Files.writeString(dir.resolve("questions.csv"), "id,level,question,answer_1,answer_2,answer_3,answer_4,correct_answer\n");
        OnlineQuestionBank bank = OnlineQuestionBank.open(SupabaseConfig.load(Map.of(), dir.resolve("none.properties")));
        assertTrue(bank.store().isOnline());
        assertTrue(bank.store().load().records().isEmpty());
        assertTrue(bank.store().load().error().contains("isn't set up"), bank.store().load().error());
        assertEquals(AdminAuth.Result.UNAVAILABLE, bank.auth().logIn("test", "test123".toCharArray()).result());
        org.junit.jupiter.api.Assertions.assertThrows(QuestionBankException.class,
                () -> bank.store().add(BuiltInQuestions.all().get(0)));
    }

    // ---- more cases of reading the settings (T3.11, Samir)

    @Test
    @DisplayName("SB-C09: a field with only spaces counts as missing")
    void blankFieldIsMissing() throws Exception {
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of(),
                file(GOOD.replace("admin_username=test", "admin_username=   ")));
        assertFalse(loaded.ok());
        assertTrue(loaded.problem().contains("needs url"), loaded.problem());
    }

    @Test
    @DisplayName("SB-C10: spaces around a value are dropped")
    void valuesAreTrimmed() throws Exception {
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of(),
                file(GOOD.replace("admin_username=test", "admin_username=  test  ")));
        assertEquals("test", loaded.config().adminUsername());
    }

    @Test
    @DisplayName("SB-C11: a file Java can't read as properties (a broken \\u escape) is reported, not half used")
    void unreadableFile() throws Exception {
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of(), file(GOOD + "admin_email=\\u12\n"));
        assertFalse(loaded.ok());
        assertEquals(SupabaseConfig.FILE_NAME + " next to the game can't be read", loaded.problem());
    }

    @Test
    @DisplayName("SB-C12: a url that isn't a web address is refused")
    void notAWebAddress() throws Exception {
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of(),
                file(GOOD.replace("https://itogfeqnmalrdorqsgla.supabase.co/", "https://bad host/")));
        assertFalse(loaded.ok());
        assertTrue(loaded.problem().contains("isn't a web address"), loaded.problem());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"http://localhost:54321", "http://127.0.0.1:8080", "HTTPS://example.supabase.co"})
    @DisplayName("SB-C13: http is allowed for a server on this computer only, and https in any letter case")
    void localOrHttpsAccepted(String url) throws Exception {
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of(),
                file(GOOD.replace("https://itogfeqnmalrdorqsgla.supabase.co/", url)));
        assertTrue(loaded.ok(), loaded.problem());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"http://192.168.1.5", "http://localhost.example.com", "ftp://127.0.0.1"})
    @DisplayName("SB-C14: http to another computer, and other schemes, are refused")
    void otherSchemesRefused(String url) throws Exception {
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of(),
                file(GOOD.replace("https://itogfeqnmalrdorqsgla.supabase.co/", url)));
        assertFalse(loaded.ok());
    }

    @Test
    @DisplayName("SB-C15: an empty environment variable doesn't wipe out the file's value")
    void blankEnvironmentIgnored() throws Exception {
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of("LUDO_ADMIN_EMAIL", " "), file(GOOD));
        assertEquals("admin@example.com", loaded.config().adminEmail());
    }

    @Test
    @DisplayName("SB-C16: the environment alone, with no file, is enough")
    void environmentOnly() {
        SupabaseConfig.Loaded loaded = SupabaseConfig.load(Map.of(
                "LUDO_SUPABASE_URL", "https://itogfeqnmalrdorqsgla.supabase.co",
                "LUDO_SUPABASE_PUBLISHABLE_KEY", "sb_publishable_abc",
                "LUDO_ADMIN_USERNAME", "test",
                "LUDO_ADMIN_EMAIL", "admin@example.com"), dir.resolve("none.properties"));
        assertTrue(loaded.ok(), loaded.problem());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"SB_SECRET_abc", "Sb_Secret_abc"})
    @DisplayName("SB-C17: a secret key is recognised whatever its letter case")
    void secretInAnyCase(String key) {
        assertTrue(SupabaseConfig.looksSecret(key));
    }

    @Test
    @DisplayName("SB-C18: a service_role JWT written with spaces in its JSON is still refused")
    void serviceRoleWithSpaces() {
        String b64 = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"role\" : \"service_role\"}".getBytes(StandardCharsets.UTF_8));
        assertTrue(SupabaseConfig.looksSecret("x." + b64 + ".y"));
    }

    @Test
    @DisplayName("SB-C19: three dotted parts that aren't a JWT are not taken for a secret key")
    void dottedNonJwt() {
        assertFalse(SupabaseConfig.looksSecret("a.not*base64.c"));
    }
}
