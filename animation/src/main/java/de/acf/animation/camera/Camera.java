package de.acf.animation.camera;

import de.acf.core.timeline.Staging;

import java.awt.geom.AffineTransform;

/**
 * Kameraeinstellung: Bildmitte in Weltkoordinaten und Zoom (1 = volle Bildhöhe der Welt).
 *
 * @param centerX Bildmitte x in Weltkoordinaten
 * @param centerY Bildmitte y in Weltkoordinaten
 * @param zoom    Vergrößerung, mindestens 1
 */
public record Camera(double centerX, double centerY, double zoom) {

    /** Kamera in der Mitte der Welt ohne Zoom. */
    public static final Camera DEFAULT = new Camera(Staging.WORLD_WIDTH / 2, Staging.FRAME_HEIGHT / 2, 1);

    /** Begrenzt die Kamera so, dass nur Bereiche innerhalb der gezeichneten Welt sichtbar sind. */
    public Camera clamped() {
        double z = Math.max(1, zoom);
        double halfWidth = Staging.FRAME_WIDTH / 2 / z;
        double halfHeight = Staging.FRAME_HEIGHT / 2 / z;
        double x = Math.max(halfWidth, Math.min(Staging.WORLD_WIDTH - halfWidth, centerX));
        double y = Math.max(halfHeight, Math.min(Staging.FRAME_HEIGHT - halfHeight, centerY));
        return new Camera(x, y, z);
    }

    /** Transformation von Weltkoordinaten in Bildkoordinaten (Referenzbild 1080x1920). */
    public AffineTransform transform() {
        AffineTransform transform = new AffineTransform();
        transform.translate(Staging.FRAME_WIDTH / 2, Staging.FRAME_HEIGHT / 2);
        transform.scale(zoom, zoom);
        transform.translate(-centerX, -centerY);
        return transform;
    }
}
