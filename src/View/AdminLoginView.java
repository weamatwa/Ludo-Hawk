package View;

/** A screen that asks for the administrator's login: {@link AdminLoginPanel}, or the one of a front end of its own. */
public interface AdminLoginView {

    /** Empties the fields and the message, ready for the next login. */
    void clear();

    /** Puts the cursor in the username field. */
    void focusUsername();

    String getUsername();

    /** The password typed, which is then nowhere on the screen any more. The caller clears the array when done with it. */
    char[] takePassword();

    /** While a login is checked nothing can be typed or sent twice. */
    void setBusy(boolean busy);

    void showMessage(String text);

    void onLogIn(Runnable listener);

    void onBack(Runnable listener);
}
