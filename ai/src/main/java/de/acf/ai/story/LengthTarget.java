package de.acf.ai.story;

import java.util.Locale;

/**
 * Ziellänge eines Videos mit Toleranz. Die Länge wird nach der Sprachausgabe gemessen,
 * nicht geschätzt; liegt sie außerhalb der Toleranz, wird das Skript gezielt gekürzt
 * oder erweitert.
 *
 * @param seconds   gewünschte Länge in Sekunden ({@value #MIN_SECONDS}–{@value #MAX_SECONDS})
 * @param tolerance erlaubte Abweichung als Anteil, z. B. 0.15 für ±15 %
 */
public record LengthTarget(int seconds, double tolerance) {

    public static final int MIN_SECONDS = 60;
    public static final int MAX_SECONDS = 180;
    public static final double DEFAULT_TOLERANCE = 0.15;
    /**
     * Gesprochene Wörter je Sekunde fertigen Videos (inkl. Pausen und Auftritten), gemessen am
     * Beispiel {@code samples/story-zukunft.json} mit Piper: 183 Wörter in ca. 100 s.
     * Dient nur als Startwert für den ersten Entwurf; Korrekturen nutzen die echte Messung.
     */
    public static final double INITIAL_WORDS_PER_SECOND = 1.8;

    public LengthTarget {
        if (seconds < MIN_SECONDS || seconds > MAX_SECONDS) {
            throw new IllegalArgumentException("Die Ziellänge muss zwischen " + MIN_SECONDS + " und " + MAX_SECONDS
                    + " Sekunden liegen (angegeben: " + seconds + ").");
        }
        if (!(tolerance > 0 && tolerance < 1)) {
            throw new IllegalArgumentException("Toleranz muss zwischen 0 und 1 liegen.");
        }
    }

    public static LengthTarget of(int seconds) {
        return new LengthTarget(seconds, DEFAULT_TOLERANCE);
    }

    /** Untergrenze; nie unter der Mindestlänge von {@value #MIN_SECONDS} s. */
    public double lower() {
        return Math.max(seconds * (1 - tolerance), MIN_SECONDS);
    }

    public double upper() {
        return seconds * (1 + tolerance);
    }

    public boolean accepts(double measured) {
        return measured >= lower() && measured <= upper();
    }

    public int initialWords() {
        return (int) Math.round(seconds * INITIAL_WORDS_PER_SECOND);
    }

    public String describe() {
        return String.format(Locale.ROOT, "%d s (erlaubt %.0f–%.0f s)", seconds, lower(), upper());
    }
}
