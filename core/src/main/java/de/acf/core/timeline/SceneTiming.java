package de.acf.core.timeline;

import de.acf.core.story.Scene;

import java.util.List;

/**
 * Zeitliche Lage einer Szene im fertigen Video.
 *
 * @param index  Index der Szene (ab 0)
 * @param scene  die Szene
 * @param start  Beginn in Sekunden ab Videostart
 * @param end    Ende in Sekunden ab Videostart
 * @param leadIn Zeit vom Szenenbeginn bis zur ersten Dialogzeile
 * @param lines  Zeiten aller Dialogzeilen der Szene
 */
public record SceneTiming(int index, Scene scene, double start, double end, double leadIn,
                          List<LineTiming> lines) {

    public SceneTiming {
        lines = List.copyOf(lines);
    }

    public double duration() {
        return end - start;
    }
}
