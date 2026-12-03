package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.animation.easing.Easing;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;

import static de.acf.animation.draw.Draw.alpha;
import static de.acf.animation.draw.Draw.hex;

/** Wirbelndes Zeitportal: wächst mit Überschwingen auf, leuchtet lila und dreht sich. */
public final class PortalProp {

    /** Typ-Kennung in der Story. */
    public static final String TYPE = "portal";

    private static final double WIDTH = 340;
    private static final double HEIGHT = 520;
    private static final double OPEN_DURATION = 0.8;
    private static final Color[] SWIRL = {hex("#C084FC"), hex("#E9D5FF"), hex("#A855F7"), hex("#F0ABFC"),
            hex("#FFFFFF"), hex("#D8B4FE")};

    private final Point2D anchor;
    private final double appearAt;

    /**
     * @param anchor   Mittelpunkt in Weltkoordinaten
     * @param appearAt Zeitpunkt des Erscheinens in Sekunden ab Videostart
     */
    public PortalProp(Point2D anchor, double appearAt) {
        this.anchor = (Point2D) anchor.clone();
        this.appearAt = appearAt;
    }

    public double appearAt() {
        return appearAt;
    }

    public void draw(Graphics2D target, double t) {
        double age = t - appearAt;
        if (age <= 0) {
            return;
        }
        double open = Easing.EASE_OUT_BACK.apply(Math.min(1, age / OPEN_DURATION));
        double fade = Math.min(1, age / 0.3);
        Graphics2D g = (Graphics2D) target.create();
        try {
            double cx = anchor.getX();
            double cy = anchor.getY();
            float glowRadius = (float) (560 * Math.max(0.2, open));
            g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), glowRadius, new float[] {0f, 0.5f, 1f},
                    new Color[] {alpha(hex("#B67CFF"), 0.55 * fade), alpha(hex("#B67CFF"), 0.22 * fade),
                            alpha(hex("#B67CFF"), 0)}));
            g.fill(Draw.circle(cx, cy, glowRadius));

            g.translate(cx, cy);
            g.scale(open, open);
            double pulse = 1 + 0.03 * Math.sin(age * 6);
            g.scale(pulse, pulse);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) (HEIGHT / 2),
                    new float[] {0f, 0.55f, 1f},
                    new Color[] {hex("#F5EDFF"), hex("#7C3AED"), hex("#2E1065")}));
            g.fill(Draw.ellipse(0, 0, WIDTH, HEIGHT));

            for (int i = 0; i < SWIRL.length; i++) {
                double f = 1 - i * 0.14;
                double w = WIDTH * f;
                double h = HEIGHT * f;
                double start = age * 140 * (1 + i * 0.18) + i * 57;
                g.setColor(alpha(SWIRL[i], 0.85));
                g.setStroke(Draw.round(12 * f));
                g.draw(new Arc2D.Double(-w / 2, -h / 2, w, h, start, 210, Arc2D.OPEN));
                g.draw(new Arc2D.Double(-w / 2, -h / 2, w, h, start + 250, 60, Arc2D.OPEN));
            }
            Draw.stroke(g, Draw.ellipse(0, 0, WIDTH, HEIGHT), alpha(hex("#F0ABFC"), 0.5), 30);
            Draw.stroke(g, Draw.ellipse(0, 0, WIDTH, HEIGHT), hex("#F0ABFC"), 14);
            Draw.stroke(g, Draw.ellipse(0, 0, WIDTH, HEIGHT), Color.WHITE, 4);

            for (int k = 0; k < 12; k++) {
                double angle = Math.toRadians(k * 30 + age * 40);
                double x = Math.cos(angle) * WIDTH * 0.56;
                double y = Math.sin(angle) * HEIGHT * 0.56;
                double size = 9 + 5 * Math.sin(age * 5 + k);
                g.setColor(alpha(Color.WHITE, 0.6 + 0.4 * Math.sin(age * 7 + k * 1.7)));
                g.fill(sparkle(x, y, size));
            }
        } finally {
            g.dispose();
        }
    }

    private static Path2D sparkle(double x, double y, double size) {
        double s = size * 0.28;
        Path2D star = new Path2D.Double();
        star.moveTo(x, y - size);
        star.lineTo(x + s, y - s);
        star.lineTo(x + size, y);
        star.lineTo(x + s, y + s);
        star.lineTo(x, y + size);
        star.lineTo(x - s, y + s);
        star.lineTo(x - size, y);
        star.lineTo(x - s, y - s);
        star.closePath();
        return star;
    }
}
