package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.core.story.TimeOfDay;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.SplittableRandom;

import static de.acf.animation.draw.Draw.alpha;
import static de.acf.animation.draw.Draw.hex;

/** Gemeinsame Bausteine für Tageszeiten: Himmelsfarben, Sonne/Mond, Sterne, Lichtstimmung. */
final class SkyKit {

    private SkyKit() {
    }

    /** Himmelsverlauf von oben nach unten (drei Farben). */
    static Color[] sky(TimeOfDay time) {
        return switch (time) {
            case MORNING -> new Color[] {hex("#7FB7F2"), hex("#F7C6D9"), hex("#FFE4AE")};
            case DAY -> new Color[] {hex("#3F94EA"), hex("#7CC8F7"), hex("#C9ECFF")};
            case EVENING -> new Color[] {hex("#5B4BC4"), hex("#F3779E"), hex("#FFC371")};
            case NIGHT -> new Color[] {hex("#0B1030"), hex("#1B2156"), hex("#3B3F7C")};
        };
    }

    /** Malt einen Himmel in {@code area} mit Sonne bzw. Mond und (nachts) Sternen. */
    static void paintSky(Graphics2D g, Rectangle2D area, TimeOfDay time, long seed) {
        Color[] c = sky(time);
        g.setPaint(new LinearGradientPaint((float) area.getX(), (float) area.getY(), (float) area.getX(),
                (float) area.getMaxY(), new float[] {0f, 0.55f, 1f}, c));
        g.fill(area);
        double w = area.getWidth();
        double h = area.getHeight();
        double r = Math.max(18, Math.min(w, h) * 0.09);
        switch (time) {
            case MORNING -> glowDisc(g, area.getX() + w * 0.25, area.getY() + h * 0.72, r, hex("#FFF4C2"),
                    hex("#FFE08A"));
            case DAY -> glowDisc(g, area.getX() + w * 0.75, area.getY() + h * 0.2, r * 0.9, hex("#FFFBE0"),
                    hex("#FFE66D"));
            case EVENING -> glowDisc(g, area.getX() + w * 0.55, area.getY() + h * 0.82, r * 1.3, hex("#FFF1B8"),
                    hex("#FFD27A"));
            case NIGHT -> {
                SplittableRandom random = new SplittableRandom(seed);
                g.setColor(alpha(Color.WHITE, 0.85));
                int count = (int) Math.max(6, w * h / 9000);
                for (int i = 0; i < count; i++) {
                    double x = area.getX() + random.nextDouble() * w;
                    double y = area.getY() + random.nextDouble() * h * 0.7;
                    g.fill(Draw.circle(x, y, 1.5 + random.nextDouble() * 2));
                }
                glowDisc(g, area.getX() + w * 0.72, area.getY() + h * 0.22, r * 0.8, hex("#F4F1FF"),
                        hex("#D7D2F5"));
            }
        }
    }

    private static void glowDisc(Graphics2D g, double x, double y, double r, Color glow, Color disc) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x, y), (float) (r * 2.6), new float[] {0f, 1f},
                new Color[] {alpha(glow, 0.8), alpha(glow, 0)}));
        g.fill(Draw.circle(x, y, r * 2.6));
        g.setColor(disc);
        g.fill(Draw.circle(x, y, r));
    }

    /**
     * Lichtstimmung über dem ganzen Hintergrund, wenn die Tageszeit von der eingebauten Stimmung
     * der Vorlage abweicht ({@code null} = keine).
     */
    static Color mood(TimeOfDay time, TimeOfDay nativeTime) {
        if (time == nativeTime) {
            return null;
        }
        return switch (time) {
            case MORNING -> alpha(hex("#FFD9A8"), 0.10);
            case DAY -> nativeTime == TimeOfDay.NIGHT ? alpha(Color.WHITE, 0.12) : null;
            case EVENING -> alpha(hex("#FF8C42"), 0.12);
            case NIGHT -> alpha(hex("#0E1238"), 0.42);
        };
    }

    /** Hellere bzw. dunklere Variante einer Farbe (Faktor &lt; 1 dunkler). */
    static Color shade(Color c, double factor) {
        return new Color(clamp(c.getRed() * factor), clamp(c.getGreen() * factor), clamp(c.getBlue() * factor));
    }

    private static int clamp(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }
}
