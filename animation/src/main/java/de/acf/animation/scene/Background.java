package de.acf.animation.scene;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;

/**
 * Gezeichneter Szenenhintergrund in Weltkoordinaten
 * (x 0..{@link de.acf.core.timeline.Staging#WORLD_WIDTH}, y 0..{@link de.acf.core.timeline.Staging#FRAME_HEIGHT}).
 * Unbewegte Teile werden einmal in ein Bild vorberechnet, bewegte Teile in jedem Bild neu gezeichnet.
 */
public interface Background {

    /** Kennung, wie sie in der Story steht (z. B. "wohnzimmer"). */
    String id();

    /** Zeichnet alle unbewegten Teile. */
    void paintStatic(Graphics2D g);

    /** Zeichnet die bewegten Teile zum Zeitpunkt {@code t} (Sekunden ab Szenenbeginn). */
    void paintAnimated(Graphics2D g, double t);

    /**
     * Lichtstimmung, die über den ganzen Hintergrund gelegt wird (z. B. Nacht), oder
     * {@code null}. Figuren liegen darüber und bleiben gut erkennbar.
     */
    default java.awt.Color mood() {
        return null;
    }

    /** Mittelpunkt, an dem in dieser Umgebung ein Portal erscheint. */
    Point2D portalAnchor();
}
