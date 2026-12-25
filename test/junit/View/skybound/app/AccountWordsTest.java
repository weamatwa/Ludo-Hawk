package View.skybound.app;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;

/** Signing in, accounts and guests in Hebrew and Arabic. */
class AccountWordsTest {

    @AfterEach
    void english() {
        Words.use("en");
    }

    @ParameterizedTest
    @ValueSource(strings = {"he", "ar"})
    @DisplayName("no English word is left in what is said about accounts")
    void accounts(String language) {
        Words.use(language);
        for (String en : List.of(
                 "Who is playing?", "Sign In", "Sign Up", "Sign Out", "Signed in", "Play as Guest",
                 "A guest can play everything except Ranked. Only finished Classic games are kept, in the history.",
                 "You can play everything except Ranked. Only finished Classic games are kept, in the history.", "Guest", "Admin", "Account",
                 "Your account", "Password", "Old password", "New password", "The same again",
                 "At least 6 characters. A forgotten password can't be recovered.", "Change Password",
                 "Your password was changed.", "Checking…", "Write a name", "Write a password",
                 "Write the password a second time", "The two passwords are different",
                 "The password needs at least 6 characters.", "The password is too long.",
                 "The name or the password is wrong.", "Too many wrong passwords. Try again in 30 seconds.",
                 "This name can't be used. Choose another one, or sign in.",
                 "This name has already played here. Its rank, trophies and coins become yours.",
                 "The account works now, but it couldn't be saved. Is the disk full, or the folder read-only?",
                 "Something went wrong. Try again.", "Manage Questions",
                 "Every item is yours, and your games are not recorded.", "Unlimited coins", "Rank to show",
                 "Only for show. It changes no real rank.", "None", "Bronze", "Silver", "Gold", "Diamond", "Champion",
                 "Legend", "Who sits here?", "New here? Sign Up", "I have an account", "Sign up to earn coins",
                 "Coins and what you buy are kept in your account", "Shown with the rest of the set",
                 "Sign in to play Ranked", "A rank belongs to an account. A guest can play everything else.",
                 "Ranked needs everyone signed in", "Ranked is played with the name of your account.",
                 "Choose another name for playing online.",
                 "The host chose Ranked, and that needs an account. Sign in to play it.",
                 "The match ends for everyone, and nobody gets coins for it.", "Accounts", "Name", "Gold I")) {
            String to = Words.t(en);
            assertFalse(to.matches("(?s).*[A-Za-z]{2}.*"), en + " -> " + to);
        }
    }
}
