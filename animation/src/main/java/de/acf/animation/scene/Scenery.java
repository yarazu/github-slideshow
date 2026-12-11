package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.core.story.TimeOfDay;

import java.awt.Color;

/**
 * Parameter einer Hintergrundvorlage.
 *
 * @param time  Tageszeit ({@code null} = Standard der Vorlage)
 * @param color Hauptfarbe (Wand, Akzent; {@code null} = Standard der Vorlage)
 */
public record Scenery(TimeOfDay time, Color color) {

    public static final Scenery DEFAULT = new Scenery(null, null);

    public static Scenery of(TimeOfDay time, String hex) {
        return new Scenery(time, hex == null ? null : Draw.hex(hex));
    }

    TimeOfDay timeOr(TimeOfDay fallback) {
        return time == null ? fallback : time;
    }

    Color colorOr(Color fallback) {
        return color == null ? fallback : color;
    }
}
