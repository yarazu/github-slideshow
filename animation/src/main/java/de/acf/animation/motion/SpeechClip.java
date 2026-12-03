package de.acf.animation.motion;

/**
 * Lautstärkeverlauf einer gesprochenen Zeile für den Lip-Sync.
 * Die Hüllkurve ist auf 0..1 normiert und mit {@code rate} Werten pro Sekunde abgetastet.
 */
public final class SpeechClip {

    private final int sceneIndex;
    private final int lineIndex;
    private final String speaker;
    private final double start;
    private final double end;
    private final float[] envelope;
    private final float[] slowEnvelope;
    private final double rate;

    /**
     * @param start    Beginn in Sekunden ab Videostart
     * @param end      Ende in Sekunden ab Videostart
     * @param envelope normierte Lautstärke (0..1)
     * @param rate     Abtastrate der Hüllkurve in Hz
     */
    public SpeechClip(int sceneIndex, int lineIndex, String speaker, double start, double end,
                      float[] envelope, double rate) {
        this.sceneIndex = sceneIndex;
        this.lineIndex = lineIndex;
        this.speaker = speaker;
        this.start = start;
        this.end = end;
        this.envelope = envelope.clone();
        this.rate = rate;
        this.slowEnvelope = smooth(this.envelope, Math.max(1, (int) Math.round(rate * 0.35)));
    }

    public int sceneIndex() {
        return sceneIndex;
    }

    public int lineIndex() {
        return lineIndex;
    }

    public String speaker() {
        return speaker;
    }

    public double start() {
        return start;
    }

    public double end() {
        return end;
    }

    /** Lautstärke zum Zeitpunkt {@code t} (Sekunden ab Videostart), 0 außerhalb des Clips. */
    public double level(double t) {
        return sample(envelope, t);
    }

    /** Geglättete Lautstärke (für ruhigere Kopf- und Handbewegungen). */
    public double slowLevel(double t) {
        return sample(slowEnvelope, t);
    }

    private double sample(float[] values, double t) {
        if (values.length == 0 || t < start || t > end) {
            return 0;
        }
        double position = (t - start) * rate;
        int i = (int) Math.floor(position);
        if (i >= values.length - 1) {
            return values[values.length - 1];
        }
        double f = position - i;
        return values[i] + (values[i + 1] - values[i]) * f;
    }

    private static float[] smooth(float[] values, int window) {
        float[] result = new float[values.length];
        double sum = 0;
        int half = window / 2;
        for (int i = 0; i < values.length; i++) {
            int from = Math.max(0, i - half);
            int to = Math.min(values.length - 1, i + half);
            sum = 0;
            for (int j = from; j <= to; j++) {
                sum += values[j];
            }
            result[i] = (float) (sum / (to - from + 1));
        }
        return result;
    }
}
