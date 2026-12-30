package com.buddyapps.iplay.sync;

/**
 * Pure Java 5-band peaking biquad equalizer (RBJ Audio EQ Cookbook) at 44100 Hz stereo.
 * Applied to PCM before local AudioTrack and before ADPCM encoding so every speaker hears the same EQ.
 */
public class EqualizerDsp {
    public static final float[] FREQS = {60f, 230f, 910f, 3600f, 14000f};
    public static final String[] PRESET_NAMES = {"Flat", "Rock", "Pop", "Jazz", "Bass Boost", "Dance", "Classical", "Vocal"};
    public static final float[][] PRESETS = {
        {0f, 0f, 0f, 0f, 0f},
        {6f, 3f, -2f, 3f, 5f},
        {-1f, 2f, 4f, 2f, -1f},
        {3f, 2f, 0f, 2f, 3f},
        {7f, 5f, 1f, 0f, 0f},
        {5f, 4f, 0f, 3f, 2f},
        {4f, 2f, 0f, 2f, 4f},
        {-2f, -1f, 3f, 4f, 2f}
    };

    private static final double SAMPLE_RATE = 44100.0;
    private static final double Q = 0.95;

    public volatile boolean enabled = false;
    public volatile float stereoWidth = 1.0f; // 1.0 = normal, up to 1.45 = Sound Lab 7.1 spatial width
    private final float[] gains = new float[5];
    private String lastSoundLabSig = "";
    private final double[] b0 = new double[5];
    private final double[] b1 = new double[5];
    private final double[] b2 = new double[5];
    private final double[] a1 = new double[5];
    private final double[] a2 = new double[5];
    private final double[] x1 = new double[10];
    private final double[] x2 = new double[10];
    private final double[] y1 = new double[10];
    private final double[] y2 = new double[10];
    private volatile double preGain = 1.0;

    public EqualizerDsp() {
        for (int i = 0; i < 5; i++) gains[i] = 0f;
        recompute();
    }

    public synchronized void setBand(int band, float db) {
        if (band < 0 || band >= 5) return;
        gains[band] = Math.max(-12f, Math.min(12f, db));
        recompute();
    }

    public synchronized float getBand(int band) {
        return gains[band];
    }

    public synchronized void setPreset(int index) {
        if (index < 0 || index >= PRESETS.length) return;
        System.arraycopy(PRESETS[index], 0, gains, 0, 5);
        recompute();
    }

    public synchronized String getMatchingPresetName() {
        for (int p = 0; p < PRESETS.length; p++) {
            boolean match = true;
            for (int i = 0; i < 5; i++) {
                if (Math.abs(PRESETS[p][i] - gains[i]) > 0.15f) { match = false; break; }
            }
            if (match) return PRESET_NAMES[p];
        }
        return "Custom";
    }

    private void recompute() {
        double maxBoost = 0;
        for (int i = 0; i < 5; i++) if (gains[i] > maxBoost) maxBoost = gains[i];
        preGain = Math.pow(10.0, -(maxBoost * 0.85) / 20.0);

        for (int i = 0; i < 5; i++) {
            double A = Math.pow(10.0, gains[i] / 40.0);
            double w0 = 2.0 * Math.PI * FREQS[i] / SAMPLE_RATE;
            double cosw = Math.cos(w0);
            double alpha = Math.sin(w0) / (2.0 * Q);

            double b0t = 1.0 + alpha * A;
            double b1t = -2.0 * cosw;
            double b2t = 1.0 - alpha * A;
            double a0t = 1.0 + alpha / A;
            double a1t = -2.0 * cosw;
            double a2t = 1.0 - alpha / A;

            b0[i] = b0t / a0t;
            b1[i] = b1t / a0t;
            b2[i] = b2t / a0t;
            a1[i] = a1t / a0t;
            a2[i] = a2t / a0t;
        }
        resetState();
    }

    public synchronized void resetState() {
        for (int i = 0; i < 10; i++) { x1[i] = 0; x2[i] = 0; y1[i] = 0; y2[i] = 0; }
    }

    /**
     * Mirrors iPlay's active Sound Lab (DolbyAudioEngine) EQ, bass boost, engine voicing curve,
     * and 7.1 stereo width into this pure-Java PCM processor so every shared phone & browser
     * hears the exact same Sound Lab audio quality!
     */
    public synchronized boolean syncFromSoundLab(com.buddyapps.iplay.DolbyAudioEngine eng) {
        if (eng == null) return false;
        try {
            boolean atmosOn = eng.isAtmosEnabled();
            if (!atmosOn) {
                stereoWidth = 1.0f;
                return false;
            }
            float bassDb = (eng.getBassStrength() / 1000f) * 6.5f;
            float surr = eng.isAtmos71Enabled() ? (eng.getSurroundStrength() / 1000f) : 0f;
            float targetWidth = 1.0f + Math.max(0f, Math.min(1f, surr)) * 0.42f;
            float[] bands = new float[5];
            for (int i = 0; i < 5; i++) {
                float engineDb = eng.getEngineBandDeltaDb(FREQS[i]);
                float userDb = eng.getEffectiveBandLevel(i) / 100f;
                float b = engineDb + userDb;
                if (i == 0) b += bassDb * 0.90f;
                else if (i == 1) b += bassDb * 0.42f;
                else if (i == 4) b += surr * 1.4f;
                bands[i] = Math.max(-12f, Math.min(12f, b));
            }
            String sig = Math.round(bands[0] * 10) + "," + Math.round(bands[1] * 10) + ","
                    + Math.round(bands[2] * 10) + "," + Math.round(bands[3] * 10) + ","
                    + Math.round(bands[4] * 10) + "," + Math.round(targetWidth * 100);
            if (sig.equals(lastSoundLabSig)) {
                return true;
            }
            lastSoundLabSig = sig;
            System.arraycopy(bands, 0, gains, 0, 5);
            stereoWidth = targetWidth;
            recomputeKeepState();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void recomputeKeepState() {
        double maxBoost = 0;
        for (int i = 0; i < 5; i++) if (gains[i] > maxBoost) maxBoost = gains[i];
        preGain = Math.pow(10.0, -(maxBoost * 0.85) / 20.0);
        for (int i = 0; i < 5; i++) {
            double A = Math.pow(10.0, gains[i] / 40.0);
            double w0 = 2.0 * Math.PI * FREQS[i] / SAMPLE_RATE;
            double cosw = Math.cos(w0);
            double alpha = Math.sin(w0) / (2.0 * Q);
            double b0t = 1.0 + alpha * A;
            double b1t = -2.0 * cosw;
            double b2t = 1.0 - alpha * A;
            double a0t = 1.0 + alpha / A;
            double a1t = -2.0 * cosw;
            double a2t = 1.0 - alpha / A;
            b0[i] = b0t / a0t;
            b1[i] = b1t / a0t;
            b2[i] = b2t / a0t;
            a1[i] = a1t / a0t;
            a2[i] = a2t / a0t;
        }
    }

    public void process(short[] pcm, int frames) {
        if (!enabled || pcm == null) return;
        synchronized (this) {
            double pg = preGain;
            double width = stereoWidth;
            boolean doWidth = Math.abs(width - 1.0) > 0.02;
            int count = Math.min(frames, pcm.length / 2);
            for (int f = 0; f < count; f++) {
                double[] lr = new double[2];
                for (int ch = 0; ch < 2; ch++) {
                    int idx = f * 2 + ch;
                    double v = pcm[idx] * pg;
                    for (int band = 0; band < 5; band++) {
                        int s = band * 2 + ch;
                        double y = b0[band] * v + b1[band] * x1[s] + b2[band] * x2[s]
                                 - a1[band] * y1[s] - a2[band] * y2[s];
                        x2[s] = x1[s];
                        x1[s] = v;
                        y2[s] = y1[s];
                        y1[s] = y;
                        v = y;
                    }
                    lr[ch] = v;
                }
                if (doWidth) {
                    double mid = (lr[0] + lr[1]) * 0.5;
                    double side = (lr[0] - lr[1]) * 0.5 * width;
                    lr[0] = mid + side;
                    lr[1] = mid - side;
                }
                for (int ch = 0; ch < 2; ch++) {
                    double v = lr[ch];
                    if (v > 32767.0) v = 32767.0;
                    if (v < -32768.0) v = -32768.0;
                    pcm[f * 2 + ch] = (short) v;
                }
            }
        }
    }
}
