package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.core.story.TimeOfDay;
import de.acf.core.timeline.Staging;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.QuadCurve2D;
import java.util.SplittableRandom;

import static de.acf.animation.draw.Draw.alpha;
import static de.acf.animation.draw.Draw.hex;
import static de.acf.animation.draw.Draw.rect;

/** Strand: Himmel nach Tageszeit, Meer mit Wellen, Sand, Palme, Sonnenschirm, Möwen. */
final class Beach implements Background {

    static final String ID = "strand";
    private static final double W = Staging.WORLD_WIDTH;
    private static final double H = Staging.FRAME_HEIGHT;
    private static final double HORIZON = 1060;
    private static final double SHORE = 1380;
    private static final Color OUTLINE = hex("#2B3A4A");
    private static final double OW = 5;

    private final TimeOfDay time;
    private final Color umbrella;

    Beach(Scenery scenery) {
        this.time = scenery.timeOr(TimeOfDay.DAY);
        this.umbrella = scenery.colorOr(hex("#FF6B6B"));
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Point2D portalAnchor() {
        return new Point2D.Double(820, 820);
    }

    @Override
    public Color mood() {
        return time == TimeOfDay.NIGHT ? alpha(hex("#0E1238"), 0.3) : null;
    }

    @Override
    public void paintStatic(Graphics2D g) {
        SkyKit.paintSky(g, rect(0, 0, W, HORIZON), time, 41);
        Color sea = time == TimeOfDay.NIGHT ? hex("#1C3A6B") : time == TimeOfDay.EVENING ? hex("#3E6FA8")
                : hex("#2E9CCA");
        g.setPaint(new GradientPaint(0, (float) HORIZON, SkyKit.shade(sea, 0.85), 0, (float) SHORE,
                SkyKit.shade(sea, 1.25)));
        g.fill(rect(0, HORIZON, W, SHORE - HORIZON));
        Color sand = time == TimeOfDay.NIGHT ? hex("#9C8D6E") : hex("#F2D9A0");
        g.setPaint(new GradientPaint(0, (float) SHORE, sand, 0, (float) H, SkyKit.shade(sand, 0.9)));
        g.fill(rect(0, SHORE, W, H - SHORE));
        SplittableRandom random = new SplittableRandom(4);
        g.setColor(alpha(SkyKit.shade(sand, 0.8), 0.6));
        for (int i = 0; i < 120; i++) {
            g.fill(Draw.circle(random.nextDouble() * W, SHORE + 40 + random.nextDouble() * (H - SHORE - 40), 3));
        }
        palm(g, 210, 1600);
        umbrellaAndTowel(g, 1330, 1620);
        Draw.fillOutlined(g, Draw.ellipse(560, 1700, 120, 70), hex("#F4A261"), OUTLINE, 4);
        g.setColor(hex("#E76F51"));
        g.fill(Draw.ellipse(560, 1690, 60, 30));
    }

    @Override
    public void paintAnimated(Graphics2D g, double t) {
        g.setStroke(Draw.round(6));
        for (int row = 0; row < 4; row++) {
            double y = HORIZON + 60 + row * 75;
            Path2D wave = new Path2D.Double();
            wave.moveTo(-40, y);
            for (double x = -40; x <= W + 40; x += 40) {
                wave.lineTo(x, y + 8 * Math.sin(x / 70 + t * (1.4 + row * 0.2) + row));
            }
            g.setColor(alpha(Color.WHITE, 0.25 + row * 0.08));
            g.draw(wave);
        }
        double foam = SHORE + 10 + 18 * Math.sin(t * 0.9);
        g.setColor(alpha(Color.WHITE, 0.7));
        g.fill(rect(0, foam - 10, W, 16));
        if (time != TimeOfDay.NIGHT) {
            for (int i = 0; i < 3; i++) {
                double x = (300 + i * 420 + t * 60) % (W + 200) - 100;
                double y = 380 + i * 90 + 20 * Math.sin(t * 1.5 + i);
                double flap = 18 * Math.sin(t * 8 + i);
                Draw.stroke(g, new QuadCurve2D.Double(x - 30, y - flap, x - 12, y - 10, x, y), OUTLINE, 5);
                Draw.stroke(g, new QuadCurve2D.Double(x, y, x + 12, y - 10, x + 30, y - flap), OUTLINE, 5);
            }
        }
    }

    private void palm(Graphics2D g, double x, double ground) {
        Path2D trunk = new Path2D.Double();
        trunk.moveTo(x - 24, ground);
        trunk.quadTo(x - 60, ground - 420, x + 40, ground - 820);
        trunk.lineTo(x + 76, ground - 810);
        trunk.quadTo(x - 10, ground - 420, x + 26, ground);
        trunk.closePath();
        Draw.fillOutlined(g, trunk, hex("#A9744F"), OUTLINE, OW);
        Color leaf = time == TimeOfDay.NIGHT ? hex("#2E5E45") : hex("#3FA34D");
        double cx = x + 58;
        double cy = ground - 820;
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(-160 + i * 34);
            Path2D frond = new Path2D.Double();
            frond.moveTo(cx, cy);
            frond.quadTo(cx + Math.cos(a) * 160, cy + Math.sin(a) * 160 - 60, cx + Math.cos(a) * 300,
                    cy + Math.sin(a) * 300 + 60);
            frond.quadTo(cx + Math.cos(a) * 140, cy + Math.sin(a) * 140 + 10, cx, cy);
            frond.closePath();
            Draw.fillOutlined(g, frond, leaf, OUTLINE, 4);
        }
        for (int i = 0; i < 3; i++) {
            Draw.fillOutlined(g, Draw.circle(cx - 20 + i * 22, cy + 22, 18), hex("#7A5230"), OUTLINE, 3);
        }
    }

    private void umbrellaAndTowel(Graphics2D g, double x, double ground) {
        Draw.fillOutlined(g, Draw.roundRect(x - 190, ground - 30, 300, 70, 12), umbrella, OUTLINE, 4);
        g.setColor(alpha(Color.WHITE, 0.8));
        for (int i = 0; i < 3; i++) {
            g.fill(rect(x - 160 + i * 90, ground - 30, 30, 70));
        }
        Draw.fillOutlined(g, rect(x - 8, ground - 560, 16, 560), hex("#EDEDED"), OUTLINE, 4);
        Path2D canopy = new Path2D.Double();
        canopy.moveTo(x - 260, ground - 500);
        canopy.quadTo(x, ground - 720, x + 260, ground - 500);
        canopy.quadTo(x, ground - 540, x - 260, ground - 500);
        canopy.closePath();
        Draw.fillOutlined(g, canopy, umbrella, OUTLINE, OW);
        g.setColor(alpha(Color.WHITE, 0.85));
        g.fill(new java.awt.geom.Area(canopy) {
            {
                intersect(new java.awt.geom.Area(rect(x - 60, ground - 720, 120, 230)));
            }
        });
    }
}
