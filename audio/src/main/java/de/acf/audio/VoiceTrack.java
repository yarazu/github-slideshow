package de.acf.audio;

import java.util.List;

/** Legt die Sprachaufnahmen der Dialogzeilen an ihren Zeitpunkten zu einer durchgehenden Tonspur zusammen. */
public final class VoiceTrack {

    /**
     * Eine Aufnahme an ihrer Position.
     *
     * @param audio Aufnahme (gleiche Abtastrate wie die Spur)
     * @param start Beginn in Sekunden ab Spurbeginn
     */
    public record Part(PcmAudio audio, double start) {
    }

    private VoiceTrack() {
    }

    /**
     * Mischt alle Teile in eine Spur der Länge {@code duration}; Überlappungen werden addiert
     * und auf -1..1 begrenzt.
     */
    public static PcmAudio mix(int sampleRate, double duration, List<Part> parts) {
        float[] track = new float[(int) Math.round(duration * sampleRate)];
        for (Part part : parts) {
            if (part.audio().sampleRate() != sampleRate) {
                throw new IllegalArgumentException("Abtastrate " + part.audio().sampleRate()
                        + " passt nicht zur Spur (" + sampleRate + ").");
            }
            int offset = (int) Math.round(part.start() * sampleRate);
            float[] samples = part.audio().samples();
            for (int i = 0; i < samples.length; i++) {
                int at = offset + i;
                if (at >= 0 && at < track.length) {
                    track[at] = Math.max(-1f, Math.min(1f, track[at] + samples[i]));
                }
            }
        }
        return new PcmAudio(sampleRate, track);
    }
}
