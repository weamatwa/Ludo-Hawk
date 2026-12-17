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

    @Test
    @DisplayName("SB-C06: a missing field and a plain http url are refused")
    void incomplete() throws Exception {
        assertFalse(SupabaseConfig.load(Map.of(), file(GOOD.replace("admin_email=admin@example.com\n", ""))).ok());
        assertFalse(SupabaseConfig.load(Map.of(), file(GOOD.replace("https://", "http://"))).ok());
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
}
