package de.acf.animation.scene;

import de.acf.animation.easing.Easing;
import de.acf.core.story.Transition;
import de.acf.core.timeline.Staging;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

/** Zeichnet einen Szenenübergang aus dem letzten Bild der alten und dem ersten der neuen Szene. */
final class Transitions {

    private static final double W = Staging.FRAME_WIDTH;
    private static final double H = Staging.FRAME_HEIGHT;

    private Transitions() {
    }

    /**
     * @param u Fortschritt 0 (nur alte Szene) bis 1 (nur neue Szene)
     */
    static void draw(Graphics2D g, Transition transition, double u, BufferedImage from, BufferedImage to) {
        switch (transition) {
            case FADE -> {
                g.drawImage(from, 0, 0, null);
                withAlpha(g, Easing.EASE_IN_OUT_SINE.apply(u), () -> g.drawImage(to, 0, 0, null));
            }
            case WIPE -> {
                // Wischen: die neue Szene schiebt die alte nach links aus dem Bild
                double e = Easing.EASE_IN_OUT_CUBIC.apply(u);
                double offset = -e * W;
                g.drawImage(from, AffineTransform.getTranslateInstance(offset, 0), null);
                g.drawImage(to, AffineTransform.getTranslateInstance(offset + W, 0), null);
                g.setColor(new Color(255, 255, 255, 220));
                g.fill(new java.awt.geom.Rectangle2D.Double(offset + W - 9, 0, 18, H));
            }
            case ZOOM -> {
                // Zoom in die alte Szene hinein, die neue zoomt aus der Nähe heraus; Überblendung in der Mitte
                double zoomOut = 1 + 0.9 * Math.pow(Math.min(1, u / 0.6), 2);
                drawScaled(g, from, zoomOut);
                double blend = Easing.smoothstep(0.35, 0.65, u);
                if (blend > 0) {
                    double zoomIn = 1 + 0.45 * (1 - Easing.EASE_OUT_CUBIC.apply(Math.max(0, (u - 0.35) / 0.65)));
                    withAlpha(g, blend, () -> drawScaled(g, to, zoomIn));
                }
            }
            default -> g.drawImage(u < 0.5 ? from : to, 0, 0, null);
        }
    }

    private static void drawScaled(Graphics2D g, BufferedImage image, double scale) {
        AffineTransform transform = new AffineTransform();
        transform.translate(W / 2, H / 2);
        transform.scale(scale, scale);
        transform.translate(-W / 2, -H / 2);
        g.drawImage(image, transform, null);
    }

    private static void withAlpha(Graphics2D g, double alpha, Runnable draw) {
        Composite before = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0, Math.min(1, alpha))));
        try {
            draw.run();
        } finally {
            g.setComposite(before);
        }
    }
}
