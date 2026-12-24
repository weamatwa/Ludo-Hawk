package Analysis;

/** An exact probability as a reduced fraction, so Hawk Vision can show "5/18" rather than a rounded 0.28. */
public record Fraction(long num, long den) implements Comparable<Fraction> {

    public static final Fraction ZERO = new Fraction(0, 1);
    public static final Fraction ONE = new Fraction(1, 1);

    public Fraction {
        if (den <= 0) {
            throw new IllegalArgumentException("denominator must be positive: " + den);
        }
        long g = gcd(Math.abs(num), den);
        if (g > 1) {
            num /= g;
            den /= g;
        }
    }

    public static Fraction of(long num, long den) {
        return new Fraction(num, den);
    }

    private static long gcd(long a, long b) {
        while (b != 0) {
            long t = a % b;
            a = b;
            b = t;
        }
        return a == 0 ? 1 : a;
    }

    public Fraction plus(Fraction o) {
        return new Fraction(num * o.den + o.num * den, den * o.den);
    }

    public Fraction times(Fraction o) {
        return new Fraction(num * o.num, den * o.den);
    }

    public Fraction complement() {
        return new Fraction(den - num, den);
    }

    public double value() {
        return (double) num / den;
    }

    public boolean isZero() {
        return num == 0;
    }

    /** "5/18" or "0" or "1". */
    @Override
    public String toString() {
        if (num == 0) {
            return "0";
        }
        return den == 1 ? Long.toString(num) : num + "/" + den;
    }

    /** "28%". */
    public String percent() {
        return Math.round(value() * 100) + "%";
    }

    @Override
    public int compareTo(Fraction o) {
        return Long.compare(num * o.den, o.num * den);
    }
}
