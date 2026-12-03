package de.acf.core.timeline;

import de.acf.core.story.DialogLine;
import de.acf.core.story.Placement;
import de.acf.core.story.Scene;
import de.acf.core.story.Story;

import java.util.ArrayList;
import java.util.List;

/**
 * Berechnet den Zeitplan: Szenendauer = Vorlauf + gemessene Längen der
 * Sprachaufnahmen + Pausen zwischen den Zeilen + Nachlauf.
 */
public final class TimelineBuilder {

    private TimelineBuilder() {
    }

    /**
     * @param story         die Geschichte
     * @param lineDurations gemessene Länge jeder Sprachaufnahme in Sekunden,
     *                      indiziert nach [Szene][Zeile]
     */
    public static Timeline build(Story story, double[][] lineDurations) {
        if (lineDurations.length != story.scenes().size()) {
            throw new IllegalArgumentException("Anzahl der Szenen passt nicht zu den Audiolängen.");
        }
        List<SceneTiming> scenes = new ArrayList<>();
        double sceneStart = 0;
        for (int s = 0; s < story.scenes().size(); s++) {
            Scene scene = story.scenes().get(s);
            double[] durations = lineDurations[s];
            if (durations.length != scene.lines().size()) {
                throw new IllegalArgumentException("Szene " + scene.number()
                        + ": Anzahl der Zeilen passt nicht zu den Audiolängen.");
            }
            SceneTiming timing = buildScene(s, scene, durations, sceneStart);
            scenes.add(timing);
            sceneStart = timing.end();
        }
        return new Timeline(scenes, sceneStart);
    }

    private static SceneTiming buildScene(int index, Scene scene, double[] durations, double start) {
        double leadIn = scene.pauseBefore() != null ? scene.pauseBefore() : Staging.DEFAULT_PAUSE_BEFORE;
        double entranceEnd = 0;
        for (Placement placement : scene.characters()) {
            leadIn = Math.max(leadIn, Staging.speakableAfter(placement.entrance()));
            entranceEnd = Math.max(entranceEnd,
                    Staging.entranceDuration(placement.entrance(), placement.position()));
        }
        List<LineTiming> lines = new ArrayList<>();
        double cursor = start + leadIn;
        for (int l = 0; l < scene.lines().size(); l++) {
            double duration = durations[l];
            if (!(duration > 0) || Double.isInfinite(duration)) {
                throw new IllegalArgumentException("Szene " + scene.number() + ", Zeile " + (l + 1)
                        + ": ungültige Audiolänge " + duration);
            }
            DialogLine line = scene.lines().get(l);
            lines.add(new LineTiming(index, l, line, cursor, cursor + duration));
            cursor += duration;
            boolean last = l == scene.lines().size() - 1;
            if (!last) {
                cursor += line.pauseAfter() != null ? line.pauseAfter() : Staging.DEFAULT_LINE_PAUSE;
            }
        }
        double tail = scene.pauseAfter() != null ? scene.pauseAfter() : Staging.DEFAULT_SCENE_PAUSE_AFTER;
        double end = Math.max(cursor + tail, start + entranceEnd + 0.2);
        return new SceneTiming(index, scene, start, end, leadIn, lines);
    }
}
