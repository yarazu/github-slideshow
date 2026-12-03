package de.acf.audio;

/**
 * Mono-Audiodaten als Gleitkommawerte im Bereich -1..1.
 *
 * @param sampleRate Abtastrate in Hz
 * @param samples    Abtastwerte (werden nicht kopiert; als unveränderlich behandeln)
 */
public record PcmAudio(int sampleRate, float[] samples) {

    public PcmAudio {
        if (sampleRate <= 0) {
            throw new IllegalArgumentException("Abtastrate muss positiv sein: " + sampleRate);
        }
    }

    /** Dauer in Sekunden. */
    public double duration() {
        return samples.length / (double) sampleRate;
    }

    /** Größter Betrag aller Abtastwerte. */
    public double peak() {
        double peak = 0;
        for (float s : samples) {
            peak = Math.max(peak, Math.abs(s));
        }
        return peak;
    }
}
