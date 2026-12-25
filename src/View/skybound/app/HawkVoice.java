package View.skybound.app;

import java.util.Random;

import static java.lang.Math.*;

/**
 * The hawk's voice, made in code: the long scream of a red-tailed hawk, "keee-aarrr". It leaps up to about 3 kHz, holds
 * a moment and falls away for a second or more, more and more hoarse. A steady tone would be a whistle, so nothing here
 * is steady: the pitch shivers hundreds of times a second, the voice breaks into half its pitch and back, and breath
 * rushes along with it. Around it is open air: a long, dense tail that loses its high part first.
 */
final class HawkVoice {

    private static final double RATE = 44_100;
    /** The loudest moment of a cry: heard over the other sounds, but not startling. It was 0.62, too loud. */
    static final double PEAK = 0.26;
    /** The hunting cry without its tail, in seconds: it falls away as the claws close. */
    static final double HUNT = 1.7;

    private HawkVoice() {
    }

    /** The hunting cry. */
    static float[] hunt(int variant) {
        return level(air(cry(HUNT, 1 + 0.04 * (variant - 1), 40 + variant), 0.9), PEAK);
    }

    /** The long cry of the winner, with the whole sky answering. */
    static float[] triumph() {
        return level(air(cry(2.5, 0.97, 50), 1.5), PEAK);
    }

    /** One shorter, softer scream: the hawk has a new home. */
    static float[] call() {
        return level(air(cry(1.0, 1.06, 60), 1.0), PEAK * 0.6);
    }

    /** One heavy stroke of the wings: a push of air with a low body. */
    static float[] wing() {
        Random noise = new Random(71);
        double[] s = new double[(int) (0.30 * RATE)];
        double low = 0;
        double lower = 0;
        for (int i = 0; i < s.length; i++) {
            double k = (double) i / s.length;
            double swell = pow(sin(PI * pow(k, 0.55)), 2.2);
            double cut = 0.03 + 0.10 * swell;
            low += cut * (noise.nextDouble() * 2 - 1 - low);
            lower += cut * (low - lower);
            s[i] = swell * (lower * 2.6 + 0.12 * sin(2 * PI * (92 - 34 * k) * i / RATE));
        }
        return level(s, 0.20);
    }

    /** How high the cry is at {@code k} of its length, in hertz. */
    static double pitch(double k) {
        double[][] line = {{0, 1900}, {0.035, 2950}, {0.09, 3250}, {0.22, 3150}, {0.55, 2650}, {0.85, 2050}, {1, 1600}};
        int i = 0;
        while (i < line.length - 2 && k > line[i + 1][0]) {
            i++;
        }
        double t = max(0, min(1, (k - line[i][0]) / (line[i + 1][0] - line[i][0])));
        return line[i][1] + (line[i + 1][1] - line[i][1]) * t;
    }

    private static double[] cry(double seconds, double height, long seed) {
        Random noise = new Random(seed);
        int n = (int) (seconds * RATE);
        double[] out = new double[n];
        double phase = 0;
        Wobble drift = new Wobble(5, noise);
        Wobble flutter = new Wobble(38, noise);
        Wobble rasp = new Wobble(260, noise);
        Wobble grain = new Wobble(420, noise);
        Wobble breaks = new Wobble(9, noise);
        Band breath = new Band();
        Band hiss = new Band();
        Band throat = new Band();
        Band beak = new Band();
        for (int i = 0; i < n; i++) {
            double t = i / RATE;
            double k = (double) i / n;
            // clear for an instant at the top, hoarse from there on
            double hoarse = 0.45 + 0.55 * smooth((k - 0.06) / 0.4);
            double f = pitch(k) * height * (1 + 0.012 * drift.next() + 0.012 * flutter.next()
                    + 0.050 * hoarse * rasp.next());
            phase += 2 * PI * f / RATE;
            // the voice breaks: every second swing is weaker, which is heard as a growl an octave below
            double broken = 0.55 * hoarse * smooth(0.5 + 0.6 * breaks.next());
            double tone = (sin(phase) + 0.34 * sin(2 * phase + 0.4) + 0.13 * sin(3 * phase + 1.1)
                    + 0.05 * sin(4 * phase)) * (1 + broken * sin(phase / 2 + 0.7));
            tone *= max(0.1, 1 + 0.38 * hoarse * grain.next());
            double white = noise.nextGaussian();
            double air = 0.60 * breath.next(white, f, 2.6) + 0.22 * hiss.next(white, 2 * f, 2.2);
            double v = tone + (0.5 + 0.9 * hoarse) * air;
            // the throat and the open beak favour two regions
            double shaped = 0.55 * v + 0.75 * throat.next(v, 2750, 1.5) + 0.35 * beak.next(v, 5600, 2);
            double loud = smooth(t / 0.035) * (0.8 + 0.2 * smooth(k / 0.12)) * pow(1 - smooth((k - 0.5) / 0.5), 1.1);
            out[i] = tanh(0.8 * shaped) * loud;
        }
        return out;
    }

    /** Open air around a cry: a dense tail that dies away, its high part first, with one far wall in it. */
    private static double[] air(double[] dry, double amount) {
        Random noise = new Random(7);
        int length = (int) (1.3 * RATE);
        double[] out = new double[dry.length + length];
        System.arraycopy(dry, 0, out, 0, dry.length);
        // a few hundred scattered reflections, in four groups of growing dullness
        for (int group = 0; group < 4; group++) {
            double[] dull = new double[dry.length];
            double keep = 0.55 / (1 + 0.9 * group);
            double a = 0;
            for (int i = 0; i < dry.length; i++) {
                a += keep * (dry[i] - a);
                dull[i] = a;
            }
            double from = 0.02 + 0.28 * group;
            for (int r = 0; r < 70; r++) {
                double at = from + 0.30 * noise.nextDouble();
                double gain = amount * 0.060 * exp(-3.4 * at) * (noise.nextBoolean() ? 1 : -1);
                if (at > 0.36 && at < 0.42) {
                    gain *= 2;
                }
                int shift = (int) (at * RATE);
                for (int i = 0; i < dull.length; i++) {
                    out[shift + i] += dull[i] * gain;
                }
            }
        }
        // no click where the tail ends
        int fade = (int) (0.12 * RATE);
        for (int i = 0; i < fade; i++) {
            out[out.length - 1 - i] *= smooth((double) i / fade);
        }
        return out;
    }

    /** A value that wanders at random, about as fast as {@code hertz}, with a spread of about 1. */
    private static final class Wobble {
        private final Random noise;
        private final double keep;
        private final double size;
        private double a;
        private double b;

        Wobble(double hertz, Random noise) {
            this.noise = noise;
            keep = 1 - exp(-2 * PI * hertz / RATE);
            size = 2 / sqrt(keep);
        }

        double next() {
            a += keep * (noise.nextGaussian() - a);
            b += keep * (a - b);
            return b * size;
        }
    }

    /** A resonance that can move (a band-pass filter with gain 1 at its middle). */
    private static final class Band {
        private double x1;
        private double x2;
        private double y1;
        private double y2;

        double next(double x, double hertz, double q) {
            double w = 2 * PI * hertz / RATE;
            double alpha = sin(w) / (2 * q);
            double y = (alpha * (x - x2) + 2 * cos(w) * y1 - (1 - alpha) * y2) / (1 + alpha);
            x2 = x1;
            x1 = x;
            y2 = y1;
            y1 = y;
            return y;
        }
    }

    private static float[] level(double[] s, double peak) {
        double top = 1e-9;
        for (double v : s) {
            top = max(top, abs(v));
        }
        float[] out = new float[s.length];
        for (int i = 0; i < s.length; i++) {
            out[i] = (float) (s[i] / top * peak);
        }
        return out;
    }

    private static double smooth(double t) {
        t = max(0, min(1, t));
        return t * t * (3 - 2 * t);
    }
}
