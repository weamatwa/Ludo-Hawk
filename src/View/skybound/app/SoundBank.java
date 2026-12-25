package View.skybound.app;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Every sound of the game, synthesized in code when the screen opens: no audio files. One background
 * thread mixes the sounds that overlap, so the screen never waits for them, and a machine without a sound device
 * simply stays quiet.
 */
public final class SoundBank {

    public enum Cue { TAP, DICE, LAND, IMPACT, WIND, CHIME, SOFT, VICTORY, CRY, CRY_2, CRY_3, CALL, TRIUMPH, WING }

    private static final float RATE = 44_100f;
    private static final int BLOCK = 512;
    /** Sound held by the device: small enough to feel immediate, large enough not to crackle. */
    private static final int BUFFER_BYTES = 5120;
    /** Seconds between asking for a sound and hearing it, about. */
    static final double LATENCY = BUFFER_BYTES / 2 / RATE;
    /** The device is given back after this many seconds of silence. */
    private static final double IDLE_SECONDS = 20;

    private final Map<Cue, float[]> clips = new EnumMap<>(Cue.class);
    private final SoundMixer mixer = new SoundMixer();
    private int cries;
    private boolean running;
    private volatile boolean enabled = true;

    public SoundBank() {
        Random noise = new Random(7);
        clips.put(Cue.TAP, tone(new double[]{1320}, 0.045, 0.18, 0.004, noise, 0.15));
        clips.put(Cue.SOFT, tone(new double[]{880}, 0.06, 0.10, 0.004, noise, 0.05));
        clips.put(Cue.LAND, layers(tone(new double[]{196, 392}, 0.16, 0.26, 0.002, noise, 0.25),
                thump(120, 70, 0.14, 0.3)));
        clips.put(Cue.IMPACT, layers(thump(150, 42, 0.42, 0.62), crack(noise), rush(noise)));
        clips.put(Cue.DICE, dice(noise));
        clips.put(Cue.WIND, wind(noise));
        clips.put(Cue.CHIME, tone(new double[]{1046.5, 1568, 2093}, 0.9, 0.22, 0.004, noise, 0));
        clips.put(Cue.CRY, HawkVoice.hunt(0));
        clips.put(Cue.CRY_2, HawkVoice.hunt(1));
        clips.put(Cue.CRY_3, HawkVoice.hunt(2));
        clips.put(Cue.CALL, HawkVoice.call());
        clips.put(Cue.TRIUMPH, HawkVoice.triumph());
        clips.put(Cue.WING, HawkVoice.wing());
        clips.put(Cue.VICTORY, chord(new double[]{523.25, 659.25, 783.99, 1046.5}, 2.4, 0.2));
    }

    public void setEnabled(boolean on) {
        enabled = on;
    }

    public void play(Cue cue) {
        play(cue, 1);
    }

    /** @param gain 1 is the sound's own volume, 0 is silent */
    public void play(Cue cue, double gain) {
        if (!enabled) {
            return;
        }
        start(clips.get(cue), gain);
    }

    /** Plays a longer piece that is not one of the cues. */
    void play(float[] music) {
        if (enabled) {
            start(music, 1);
        }
    }

    private float[][] calm;
    private int part;
    private boolean calmOn;
    private double nextPart;

    /** Keeps the quiet music of the game playing while {@code wanted}; call it often. */
    public void music(boolean wanted) {
        if (!wanted || !enabled) {
            if (calmOn) {
                calmOn = false;
                for (float[] p : calm) {
                    fade(p, 1.5);
                }
            }
            return;
        }
        if (calm == null) {
            calm = new float[0][];
            Thread t = new Thread(() -> {
                float[][] made = {CalmMusic.part(0), CalmMusic.part(1)};
                javafx.application.Platform.runLater(() -> calm = made);
            }, "music");
            t.setDaemon(true);
            t.start();
        }
        double now = System.nanoTime() / 1e9;
        if (calm.length > 0 && (!calmOn || now >= nextPart)) {
            part = calmOn ? 1 - part : 0;
            calmOn = true;
            nextPart = now + CalmMusic.PART;
            start(calm[part], 1);
        }
    }

    void fade(float[] music, double seconds) {
        mixer.fade(music, (int) (seconds * RATE));
    }

    private void start(float[] clip, double gain) {
        mixer.start(clip, gain);
        synchronized (this) {
            if (!running) {
                running = true;
                Thread t = new Thread(this::run, "sound");
                t.setDaemon(true);
                t.start();
            } else {
                notifyAll();
            }
        }
    }

    /** The hunting cry, a little different every time. */
    public void cry() {
        cries++;
        play(switch (cries % 3) {
            case 0 -> Cue.CRY;
            case 1 -> Cue.CRY_2;
            default -> Cue.CRY_3;
        });
    }

    /** Feeds the sound device until nothing has played for a while, then waits for the next sound. */
    private void run() {
        AudioFormat format = new AudioFormat(RATE, 16, 1, true, false);
        float[] block = new float[BLOCK];
        while (true) {
            try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
                line.open(format, BUFFER_BYTES);
                line.start();
                double silent = 0;
                while (silent < IDLE_SECONDS) {
                    silent = mixer.mix(block) ? 0 : silent + BLOCK / RATE;
                    byte[] data = pcm(block);
                    line.write(data, 0, data.length);
                }
            } catch (Exception | LinkageError ignored) {
                return; // no sound device: the game stays quiet
            }
            synchronized (this) {
                while (!mixer.isPlaying()) {
                    try {
                        wait();
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            }
        }
    }

    /** Several sounds as one. */
    private static float[] layers(float[]... parts) {
        int n = 0;
        for (float[] p : parts) {
            n = Math.max(n, p.length);
        }
        float[] s = new float[n];
        for (float[] p : parts) {
            for (int i = 0; i < p.length; i++) {
                s[i] += p[i];
            }
        }
        return s;
    }

    /** The weight of a hit: a low tone that falls from {@code high} to {@code low} hertz. */
    private static float[] thump(double high, double low, double seconds, double volume) {
        double[] s = new double[(int) (seconds * RATE)];
        double phase = 0;
        for (int i = 0; i < s.length; i++) {
            double t = i / RATE;
            phase += 2 * Math.PI * (low + (high - low) * Math.exp(-t * 28)) / RATE;
            s[i] = Math.sin(phase) * Math.min(1, t / 0.002) * Math.exp(-t * 5 / seconds) * volume;
        }
        return samples(s);
    }

    /** The edge of a hit: a very short burst of bright noise. */
    private static float[] crack(Random noise) {
        double[] s = new double[(int) (0.09 * RATE)];
        double lp = 0;
        for (int i = 0; i < s.length; i++) {
            double t = i / RATE;
            double v = noise.nextDouble() * 2 - 1;
            lp += 0.35 * (v - lp);
            s[i] = lp * Math.exp(-t * 60) * 0.5;
        }
        return samples(s);
    }

    /** The air after a hit: a soft wing beat. */
    private static float[] rush(Random noise) {
        double[] s = new double[(int) (0.5 * RATE)];
        double lp = 0;
        for (int i = 0; i < s.length; i++) {
            double k = (double) i / s.length;
            lp += 0.09 * (noise.nextDouble() * 2 - 1 - lp);
            s[i] = lp * Math.pow(Math.sin(Math.PI * Math.sqrt(k)), 2) * 0.45;
        }
        return samples(s);
    }

    /** A plucked tone: harmonics with an exponential decay, plus a little noise at the attack. */
    private static float[] tone(double[] freqs, double seconds, double volume, double attack, Random noise,
                               double click) {
        int n = (int) (seconds * RATE);
        double[] s = new double[n];
        for (int i = 0; i < n; i++) {
            double t = i / RATE;
            double env = Math.min(1, t / attack) * Math.exp(-t * 6 / seconds);
            double v = 0;
            for (int k = 0; k < freqs.length; k++) {
                v += Math.sin(2 * Math.PI * freqs[k] * t) / (k + 1);
            }
            v += click * (noise.nextDouble() * 2 - 1) * Math.exp(-t * 300);
            s[i] = v * env * volume;
        }
        return samples(s);
    }

    private static float[] chord(double[] freqs, double seconds, double volume) {
        int n = (int) (seconds * RATE);
        double[] s = new double[n];
        for (int i = 0; i < n; i++) {
            double t = i / RATE;
            double v = 0;
            for (int k = 0; k < freqs.length; k++) {
                double start = k * 0.12;
                if (t < start) {
                    continue;
                }
                double tt = t - start;
                double env = Math.min(1, tt / 0.02) * Math.exp(-tt * 2.2);
                v += env * (Math.sin(2 * Math.PI * freqs[k] * tt) + 0.3 * Math.sin(4 * Math.PI * freqs[k] * tt));
            }
            s[i] = v * volume / freqs.length * 1.6;
        }
        return samples(s);
    }

    /** One hard knock of a die on stone: a bright click over a short low body. */
    private static float[] dice(Random noise) {
        double[] s = new double[(int) (0.09 * RATE)];
        for (int i = 0; i < s.length; i++) {
            double t = i / RATE;
            s[i] = 0.34 * Math.exp(-t * 150) * (0.5 * Math.sin(2 * Math.PI * 2150 * t)
                    + 0.3 * Math.sin(2 * Math.PI * 3420 * t) + 0.35 * (noise.nextDouble() * 2 - 1))
                    + 0.22 * Math.exp(-t * 60) * Math.sin(2 * Math.PI * 310 * t);
        }
        return samples(s);
    }

    /** Filtered noise swelling and fading: a gust of wind as the hawk passes. */
    private static float[] wind(Random noise) {
        int n = (int) (1.1 * RATE);
        double[] s = new double[n];
        double lp = 0;
        double lp2 = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double cutoff = 0.02 + 0.05 * Math.sin(Math.PI * t);
            lp += cutoff * ((noise.nextDouble() * 2 - 1) - lp);
            lp2 += cutoff * (lp - lp2);
            s[i] = lp2 * 3.2 * Math.pow(Math.sin(Math.PI * t), 1.6);
        }
        return samples(s);
    }

    private static float[] samples(double[] s) {
        float[] out = new float[s.length];
        for (int i = 0; i < s.length; i++) {
            out[i] = (float) s[i];
        }
        return out;
    }

    private static byte[] pcm(float[] s) {
        byte[] out = new byte[s.length * 2];
        for (int i = 0; i < s.length; i++) {
            int v = (int) Math.max(-32767, Math.min(32767, s[i] * 32767));
            out[2 * i] = (byte) v;
            out[2 * i + 1] = (byte) (v >> 8);
        }
        return out;
    }
}
