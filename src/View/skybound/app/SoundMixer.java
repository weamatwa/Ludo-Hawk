package View.skybound.app;

import java.util.ArrayList;
import java.util.List;

/** Adds up the sounds that are playing now, so a hit can ring over the wind before it. Knows no sound device. */
final class SoundMixer {

    private static final int MAX_VOICES = 16;
    private static final float KNEE = 0.8f;

    private static final class Voice {
        final float[] clip;
        final float gain;
        int at;
        /** What is left of the sound, and how much of it goes with every sample. */
        float left = 1;
        float fading;

        Voice(float[] clip, float gain) {
            this.clip = clip;
            this.gain = gain;
        }
    }

    private final List<Voice> voices = new ArrayList<>();

    synchronized void start(float[] clip, double gain) {
        if (voices.size() == MAX_VOICES) {
            voices.remove(0);
        }
        voices.add(new Voice(clip, (float) gain));
    }

    /** Lets a playing sound die away over so many samples. */
    synchronized void fade(float[] clip, int samples) {
        for (Voice v : voices) {
            if (v.clip == clip) {
                v.fading = 1f / Math.max(1, samples);
            }
        }
    }

    synchronized boolean isPlaying() {
        return !voices.isEmpty();
    }

    /** Fills {@code out} with the next samples. Returns false when nothing was playing. */
    synchronized boolean mix(float[] out) {
        java.util.Arrays.fill(out, 0);
        if (voices.isEmpty()) {
            return false;
        }
        for (Voice v : voices) {
            int n = Math.min(out.length, v.clip.length - v.at);
            for (int i = 0; i < n; i++) {
                out[i] += v.clip[v.at + i] * v.gain * v.left;
                v.left = Math.max(0, v.left - v.fading);
            }
            v.at += n;
        }
        voices.removeIf(v -> v.at >= v.clip.length || v.left <= 0);
        for (int i = 0; i < out.length; i++) {
            out[i] = limit(out[i]);
        }
        return true;
    }

    /** Quiet sounds pass unchanged; loud sums bend toward full volume instead of being cut off. */
    private static float limit(float v) {
        float a = Math.abs(v);
        if (a <= KNEE) {
            return v;
        }
        float over = (a - KNEE) / (1 - KNEE);
        return Math.copySign(KNEE + (1 - KNEE) * over / (1 + over), v);
    }
}
