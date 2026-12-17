package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The 40-question seed of the online database (17.12.2026) is the same bank as {@link BuiltInQuestions}: the CSV
 * backup in supabase/seed and the SQL that imports it hold the same questions, ids and correct answers.
 */
class SeedFilesTest {

    private static final Path CSV = Path.of("supabase", "seed", "questions_seed_40.csv");
    private static final Path SQL = Path.of("supabase", "seed", "questions_seed.sql");
    private static final Path MIGRATION = Path.of("supabase", "migrations", "20261217120000_questions.sql");

    @Test
    @DisplayName("SB-S01: the CSV backup is exactly the 40 built-in questions")
    void csvIsTheBuiltInBank() {
        CsvFileStore.Rows<Question> rows = new QuestionBankFile(CSV).load();
        assertEquals(0, rows.skippedRows());
        assertEquals(BuiltInQuestions.all(), rows.records());
    }

    @Test
    @DisplayName("SB-S02: the SQL seed inserts the same 40 questions, with correct answers 1 to 4 as in the file")
    void sqlMatches() throws Exception {
        String sql = Files.readString(SQL, StandardCharsets.UTF_8);
        Matcher row = Pattern.compile("^\\s+\\((\\d+), '(easy|medium|hard)', '((?:[^']|'')*)', (?:'(?:[^']|'')*', ){4}(\\d)\\)",
                Pattern.MULTILINE).matcher(sql);
        int n = 0;
        for (Question q : BuiltInQuestions.all()) {
            assertTrue(row.find(), "row for question " + q.id());
            assertEquals(q.id(), Integer.parseInt(row.group(1)));
            assertEquals(q.level().getCsvName(), row.group(2));
            assertEquals(q.text(), row.group(3).replace("''", "'"));
            assertEquals(q.correctAnswer() + 1, Integer.parseInt(row.group(4)));
            n++;
        }
        assertEquals(40, n);
        assertTrue(sql.contains("on conflict (id) do nothing"), "running it again adds no duplicates");
        assertTrue(sql.contains("private.seed_log"), "and doesn't bring back questions the admin changed");
    }

    @Test
    @DisplayName("SB-S03: the migration turns row level security on and gives anon nothing but reading")
    void migrationIsLockedDown() throws Exception {
        String sql = Files.readString(MIGRATION, StandardCharsets.UTF_8).toLowerCase();
        assertTrue(sql.contains("alter table public.questions enable row level security"));
        assertTrue(sql.contains("grant select on table public.questions to anon, authenticated"));
        assertTrue(sql.contains("revoke all on table public.questions from public, anon, authenticated"));
        for (String cmd : new String[] {"insert", "update", "delete"}) {
            Matcher policy = Pattern.compile("for " + cmd + " to (\\w+)").matcher(sql);
            assertTrue(policy.find(), cmd + " policy");
            assertEquals("authenticated", policy.group(1), cmd + " is never for anon");
        }
        assertFalse(sql.contains("sb_secret_"), "no secret key in the SQL");
        assertFalse(sql.contains("service_role"), "no service role key in the SQL");
        assertFalse(sql.contains("eyj"), "no token in the SQL");
        assertFalse(sql.contains("crypt("), "no admin password in the SQL");
        assertFalse(sql.contains("encrypted_password"), "no stored password in the SQL");
    }
}
