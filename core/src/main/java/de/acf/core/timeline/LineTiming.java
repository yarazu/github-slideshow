package de.acf.core.timeline;

import de.acf.core.story.DialogLine;

/**
 * Zeitliche Lage einer Dialogzeile im fertigen Video.
 *
 * @param sceneIndex Index der Szene (ab 0)
 * @param lineIndex  Index der Zeile in der Szene (ab 0)
 * @param line       die Dialogzeile
 * @param start      Beginn der Sprachaufnahme in Sekunden ab Videostart
 * @param end        Ende der Sprachaufnahme (gemessene Länge)
 */
public record LineTiming(int sceneIndex, int lineIndex, DialogLine line, double start, double end) {

    public double duration() {
        return end - start;
    }

    public String speaker() {
        return line.speaker();
    }
}
