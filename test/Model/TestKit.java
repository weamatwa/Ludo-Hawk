package Model;

import java.util.ArrayDeque;
import java.util.Deque;

/** Tiny helpers for the iteration 1 checks. New tests from iteration 2 on are written in JUnit 5 (test/junit). */
public final class TestKit {

    private static int passed;
    private static int failed;

    private TestKit() {
    }

    public static void section(String name) {
        System.out.println();
        System.out.println("== " + name);
    }

    public static void check(boolean ok, String what) {
        if (ok) {
            passed++;
            System.out.println("  ok    " + what);
        } else {
            failed++;
            System.out.println("  FAIL  " + what);
        }
    }

    public static void throwsIllegalState(Runnable action, String what) {
        try {
            action.run();
            check(false, what);
        } catch (IllegalStateException e) {
            check(true, what);
        }
    }

    public static int passed() {
        return passed;
    }

    public static int failed() {
        return failed;
    }

    /** A die that shows the values it was given, in order. */
    public static class FixedDie implements Die {
        private final Deque<Integer> values = new ArrayDeque<>();

        public FixedDie(int... values) {
            for (int v : values) {
                this.values.add(v);
            }
        }

        @Override
        public int roll() {
            if (values.isEmpty()) {
                throw new IllegalStateException("FixedDie ran out of values");
            }
            return values.poll();
        }

        @Override
        public int faces() {
            return StepDie.FACES;
        }
    }
}
