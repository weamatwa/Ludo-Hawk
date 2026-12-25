package Controller.skybound;

import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.OnlineQuestionBank;
import Model.QuestionBankFile;
import Model.QuestionStore;
import Model.SupabaseConfig;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;

/**
 * Where one run of Skybound keeps its questions and checks the administrator's login. A player's game has the online
 * question database, the same as the classic screens; a run for screenshots, measurements or the demo has files of its
 * own with the built-in questions, so it never needs the network and never touches the player's files.
 *
 * @param auth the one administrator login of this run, with its lockout
 * @param store the questions
 * @param admin the administrator's username, asked again each time
 */
record SessionBank(AdminAuth auth, QuestionStore store, Supplier<AdminName> admin) {

    /**
     * The username in supabase.properties.example. It is kept free while the real one isn't known: a player who took it
     * then couldn't sign in any more once the file is in its place.
     */
    static final String USUAL_ADMIN = "test";

    /** The administrator's username, or null and why it isn't known. */
    record AdminName(String name, String problem) { }

    /** The team's online question database. Nothing is sent before somebody asks for questions or signs in. */
    static SessionBank online() {
        OnlineQuestionBank bank = OnlineQuestionBank.open();
        SupabaseConfig.Loaded config = SupabaseConfig.load();
        AdminName admin = config.ok() ? new AdminName(config.config().adminUsername(), null)
                : new AdminName(null, "The online question database isn't available: " + config.problem() + ".");
        return new SessionBank(bank.auth(), bank.store(), () -> admin);
    }

    /** Files in {@code folder}, which start with the built-in questions. */
    static SessionBank local(Path folder) {
        AdminAccountFile admin = new AdminAccountFile(folder.resolve("admin.txt"));
        return new SessionBank(new AdminAuth(admin), new QuestionBankFile(folder.resolve("questions.csv")),
                () -> nameIn(admin));
    }

    /** What a run started with these flags uses; {@code folder} gives it a folder that isn't the player's. */
    static SessionBank of(List<String> flags, Supplier<Path> folder, Supplier<SessionBank> online) {
        return SkyboundApp.isMeasuring(flags) || flags.contains("--demo") ? local(folder.get()) : online.get();
    }

    static AdminName nameIn(AdminAccountFile file) {
        AdminAccountFile.Loaded loaded = file.load();
        return loaded.ok() ? new AdminName(loaded.credential().getUsername(), null)
                : new AdminName(null, loaded.error());
    }
}
