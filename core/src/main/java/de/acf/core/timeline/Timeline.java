package de.acf.core.timeline;

import java.util.List;

/**
 * Zeitplan des gesamten Videos, berechnet aus den gemessenen Längen der Sprachaufnahmen.
 *
 * @param scenes   Szenen in Abspielreihenfolge, lückenlos aneinandergereiht
 * @param duration Gesamtdauer in Sekunden
 */
public record Timeline(List<SceneTiming> scenes, double duration) {

    public Timeline {
        scenes = List.copyOf(scenes);
    }

    public List<LineTiming> lines() {
        return scenes.stream().flatMap(s -> s.lines().stream()).toList();
    }

    /** Index der Szene, die zum Zeitpunkt {@code t} läuft. */
    public int sceneIndexAt(double t) {
        int low = 0;
        int high = scenes.size() - 1;
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            if (scenes.get(mid).start() <= t) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return low;
    }

    /** Anzahl der Videobilder bei der gegebenen Bildrate. */
    public int frameCount(int fps) {
        return (int) Math.ceil(duration * fps - 1e-9);
    }
}
