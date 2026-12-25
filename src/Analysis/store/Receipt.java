package Analysis.store;

/**
 * What one game paid one player. The parts always add up to {@link #total}, also in a game that pays half.
 *
 * @param finish coins for finishing the game
 * @param win coins for winning it, 0 for the others
 * @param answers how many answers paid: only questions this player had never been paid for
 * @param captures how many captures paid
 * @param half whether the game paid half coins; the parts are halved already
 */
public record Receipt(int finish, int win, int answers, int answerCoins, int captures, int captureCoins, boolean half,
                      int total) {

    public static final int FINISH = 100;
    public static final int WIN = 500;
    /** Instead of {@link #WIN}. */
    public static final int WIN_HARD = 800;
    public static final int ANSWER = 50;
    public static final int CAPTURE = 25;

    /** @param newAnswers how many of the right answers this player hasn't been paid for before */
    static Receipt of(Tally tally, int newAnswers, boolean won, boolean hard, boolean half) {
        int share = half ? 2 : 1;
        int finish = FINISH / share;
        if (tally.helped()) {
            return new Receipt(finish, 0, 0, 0, 0, 0, half, finish);
        }
        int win = won ? (hard ? WIN_HARD : WIN) / share : 0;
        int answerCoins = coins(newAnswers, ANSWER / share);
        int captureCoins = coins(tally.captures(), CAPTURE) / share;
        return new Receipt(finish, win, newAnswers, answerCoins, tally.captures(), captureCoins, half,
                finish + win + answerCoins + captureCoins);
    }

    /** Capped, because a tally can come from a changed save. */
    private static int coins(int count, int each) {
        return (int) Math.min(Wallet.MOST, (long) count * each);
    }
}
