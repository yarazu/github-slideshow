package de.acf.audio;

import java.util.Arrays;

/**
 * Lautstärkeverlauf (RMS) einer Sprachaufnahme für den Lip-Sync.
 * Normiert auf das 95. Perzentil der gesprochenen Abschnitte, leise Abschnitte werden auf 0 gesetzt.
 */
public final class AmplitudeEnvelope {

    /** Werte pro Sekunde. */
    public static final double RATE = 100;
    /** Werte unterhalb dieser Schwelle (nach Normierung) gelten als Stille. */
    static final double GATE = 0.06;

    private AmplitudeEnvelope() {
    }

    /** Berechnet die Hüllkurve mit {@link #RATE} Werten pro Sekunde. */
    public static float[] compute(PcmAudio audio) {
        float[] rms = rms(audio, RATE);
        float[] sorted = rms.clone();
        Arrays.sort(sorted);
        double loud = sorted.length == 0 ? 0 : sorted[(int) Math.floor((sorted.length - 1) * 0.95)];
        float[] result = new float[rms.length];
        if (loud <= 1e-6) {
            return result;
        }
        for (int i = 0; i < rms.length; i++) {
            double v = rms[i] / loud;
            result[i] = (float) (v < GATE ? 0 : Math.min(1, v));
        }
        return result;
    }

    /** Effektivwert in Fenstern der Länge 2/rate, zentriert auf jeden Abtastzeitpunkt. */
    static float[] rms(PcmAudio audio, double rate) {
        float[] samples = audio.samples();
        int hop = (int) Math.round(audio.sampleRate() / rate);
        int count = (int) Math.ceil(samples.length / (double) hop);
        float[] result = new float[count];
        for (int i = 0; i < count; i++) {
            int center = i * hop;
            int from = Math.max(0, center - hop);
            int to = Math.min(samples.length, center + hop);
            double sum = 0;
            for (int j = from; j < to; j++) {
                sum += samples[j] * samples[j];
            }
            result[i] = to > from ? (float) Math.sqrt(sum / (to - from)) : 0;
        }
        return result;
    }

    /**
     * Gleicht die Lautheit einer Sprachaufnahme an: Effektivwert der gesprochenen Abschnitte auf
     * {@code targetRms}, Spitzenwert höchstens {@code maxPeak}.
     */
    public static PcmAudio normalizeSpeech(PcmAudio audio, double targetRms, double maxPeak) {
        float[] frames = rms(audio, RATE);
        float[] sorted = frames.clone();
        Arrays.sort(sorted);
        double loud = sorted.length == 0 ? 0 : sorted[(int) Math.floor((sorted.length - 1) * 0.95)];
        double sum = 0;
        int active = 0;
        for (float f : frames) {
            if (f >= loud * 0.2) {
                sum += f * f;
                active++;
            }
        }
        double speechRms = active == 0 ? 0 : Math.sqrt(sum / active);
        double peak = audio.peak();
        if (speechRms <= 1e-6 || peak <= 1e-6) {
            return audio;
        }
        double gain = Math.min(targetRms / speechRms, maxPeak / peak);
        float[] out = new float[audio.samples().length];
        for (int i = 0; i < out.length; i++) {
            out[i] = (float) (audio.samples()[i] * gain);
        }
        return new PcmAudio(audio.sampleRate(), out);
    }
}
