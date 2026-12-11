package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.animation.draw.Fonts;
import de.acf.core.story.TimeOfDay;
import de.acf.core.timeline.Staging;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.Rectangle2D;
import java.util.SplittableRandom;

import static de.acf.animation.draw.Draw.alpha;
import static de.acf.animation.draw.Draw.hex;
import static de.acf.animation.draw.Draw.rect;

/** Stadt im Jahr 2526: Abendhimmel mit Planet, Neon-Hochhäuser, Schwebebahn, fliegende Autos, Holo-Werbung. */
final class FutureCity implements Background {

    static final String ID = "zukunftsstadt";

    private final TimeOfDay time;
    private final Color neonPink;
    private final Color[] carColors;

    FutureCity(Scenery scenery) {
        this.time = scenery.timeOr(TimeOfDay.EVENING);
        this.neonPink = scenery.colorOr(hex("#FF4FA3"));
        this.carColors = new Color[] {neonPink, WARM, NEON_CYAN, hex("#9B8CFF"), neonPink};
        this.twinkles = twinkles();
    }

    @Override
    public Color mood() {
        return SkyKit.mood(time, TimeOfDay.EVENING);
    }

    private static final double W = Staging.WORLD_WIDTH;
    private static final double H = Staging.FRAME_HEIGHT;
    private static final double HORIZON = 1290;
    private static final Color OUTLINE = hex("#1E1B2E");
    private static final Color NEON_CYAN = hex("#3FF0FF");
    private static final Color WARM = hex("#FFD36B");

    /** Holo-Werbetafel. */
    private static final Rectangle2D BILLBOARD = rect(300, 440, 430, 150);
    /** Schwebebahn-Röhre als Kurve (Mittellinie). */
    private static final QuadCurve2D TUBE = new QuadCurve2D.Double(-80, 1200, W / 2, 1110, W + 80, 1200);

    /** Fahrspuren der fliegenden Autos: y, Richtung, Geschwindigkeit, Versatz, Farbe. */
    private static final double[][] LANES = {
            {250, 1, 190, 0}, {250, 1, 190, 900},
            {370, -1, 150, 300}, {370, -1, 150, 1200},
            {640, 1, 240, 650},
    };

    private final double[][] twinkles;

    private static double[][] twinkles() {
        SplittableRandom random = new SplittableRandom(2526);
        double[][] twinkles = new double[24][];
        int count = 0;
        while (count < twinkles.length) {
            // nur im freien Himmel, nicht auf Planet, Mond oder Gebäuden
            double x = random.nextDouble() * W;
            double y = 30 + random.nextDouble() * 390;
            if (Point2D.distance(x, y, 1270, 330) < 160 || Point2D.distance(x, y, 300, 210) < 70) {
                continue;
            }
            twinkles[count++] = new double[] {x, y, 2.5 + random.nextDouble() * 2.5,
                    1.5 + random.nextDouble() * 3, random.nextDouble() * 6.28};
        }
        return twinkles;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Point2D portalAnchor() {
        return new Point2D.Double(330, 1120);
    }

    @Override
    public void paintStatic(Graphics2D g) {
        sky(g);
        if (time == TimeOfDay.EVENING || time == TimeOfDay.NIGHT) {
            stars(g);
        }
        moon(g);
        planet(g);
        farSkyline(g);
        nearSkyline(g);
        tube(g);
        billboardProjector(g);
        plaza(g);
        lampPost(g, 110);
        lampPost(g, 1510);
    }

    @Override
    public void paintAnimated(Graphics2D g, double t) {
        for (double[] star : time == TimeOfDay.EVENING || time == TimeOfDay.NIGHT ? twinkles : new double[0][]) {
            double a = 0.35 + 0.65 * (0.5 + 0.5 * Math.sin(t * star[3] + star[4]));
            g.setColor(alpha(Color.WHITE, a));
            g.fill(Draw.circle(star[0], star[1], star[2]));
            g.setColor(alpha(Color.WHITE, a * 0.5));
            g.setStroke(Draw.round(1.5));
            g.draw(new Line2D.Double(star[0] - star[2] * 3, star[1], star[0] + star[2] * 3, star[1]));
            g.draw(new Line2D.Double(star[0], star[1] - star[2] * 3, star[0], star[1] + star[2] * 3));
        }
        transitCapsule(g, t);
        for (int i = 0; i < LANES.length; i++) {
            double[] lane = LANES[i];
            double span = W + 400;
            double travel = (lane[3] + t * lane[2]) % span;
            double x = lane[1] > 0 ? travel - 200 : W + 200 - travel;
            car(g, x, lane[0] + 8 * Math.sin(t * 1.7 + i), (int) lane[1], carColors[i]);
        }
        billboard(g, t);
    }

    // ------------------------------------------------------------------ Himmel

    private void sky(Graphics2D g) {
        Color[] colors = switch (time) {
            case EVENING -> new Color[] {hex("#140F3A"), hex("#3B1F73"), hex("#B03A8C"), hex("#FF8A5C")};
            case NIGHT -> new Color[] {hex("#05061A"), hex("#141238"), hex("#2E1F5C"), hex("#4A2E73")};
            case MORNING -> new Color[] {hex("#6FA8E8"), hex("#A9C6F0"), hex("#F7C6D9"), hex("#FFE0A8")};
            case DAY -> new Color[] {hex("#2F86E0"), hex("#5FB0F2"), hex("#A6DAFA"), hex("#D6F0FF")};
        };
        g.setPaint(new LinearGradientPaint(0, 0, 0, (float) HORIZON, new float[] {0f, 0.45f, 0.8f, 1f}, colors));
        g.fill(rect(0, 0, W, HORIZON));
    }

    private void stars(Graphics2D g) {
        SplittableRandom random = new SplittableRandom(42);
        for (int i = 0; i < 110; i++) {
            double x = random.nextDouble() * W;
            double y = random.nextDouble() * 760;
            double r = 1.2 + random.nextDouble() * 1.8;
            g.setColor(alpha(Color.WHITE, 0.3 + random.nextDouble() * 0.5 * (1 - y / 900)));
            g.fill(Draw.circle(x, y, r));
        }
    }

    private void moon(Graphics2D g) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(300, 210), 90, new float[] {0f, 1f},
                new Color[] {alpha(hex("#D9CCFF"), 0.5), alpha(hex("#D9CCFF"), 0)}));
        g.fill(Draw.circle(300, 210, 90));
        Draw.fillOutlined(g, Draw.circle(300, 210, 38), hex("#E4DAFF"), alpha(OUTLINE, 0.6), 3);
        g.setColor(hex("#C2B2F2"));
        g.fill(Draw.circle(288, 200, 9));
        g.fill(Draw.circle(312, 224, 6));
    }

    private void planet(Graphics2D g) {
        double cx = 1270;
        double cy = 330;
        double r = 120;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), 260, new float[] {0f, 1f},
                new Color[] {alpha(hex("#FF9EC7"), 0.35), alpha(hex("#FF9EC7"), 0)}));
        g.fill(Draw.circle(cx, cy, 260));
        Shape ringBack = new Arc2D.Double(cx - 230, cy - 46, 460, 92, 0, 180, Arc2D.OPEN);
        Draw.stroke(g, ringBack, alpha(hex("#FFE3A3"), 0.85), 16);
        g.setPaint(new GradientPaint((float) (cx - r), (float) (cy - r), hex("#FFB86B"), (float) (cx + r),
                (float) (cy + r), hex("#E0559A")));
        g.fill(Draw.circle(cx, cy, r));
        Shape clip = g.getClip();
        g.clip(Draw.circle(cx, cy, r));
        g.setColor(alpha(hex("#FFE3A3"), 0.35));
        g.fill(rect(cx - r, cy - 60, 2 * r, 22));
        g.fill(rect(cx - r, cy + 4, 2 * r, 14));
        g.setColor(alpha(hex("#7A2A6E"), 0.35));
        g.fill(Draw.circle(cx + 60, cy + 60, 110));
        g.setClip(clip);
        Draw.stroke(g, Draw.circle(cx, cy, r), alpha(OUTLINE, 0.7), 4);
        Shape ringFront = new Arc2D.Double(cx - 230, cy - 46, 460, 92, 180, 180, Arc2D.OPEN);
        Draw.stroke(g, ringFront, hex("#FFE3A3"), 16);
    }

    // ------------------------------------------------------------------ Gebäude

    private void farSkyline(Graphics2D g) {
        SplittableRandom random = new SplittableRandom(7);
        double x = -20;
        Color body = hex("#55308C");
        Color window = alpha(hex("#FFB86B"), 0.5);
        while (x < W) {
            double width = 70 + random.nextDouble() * 90;
            double top = 830 + random.nextDouble() * 250;
            g.setColor(body);
            if (random.nextDouble() < 0.35) {
                g.fill(Draw.roundRect(x, top, width, HORIZON - top + 10, width * 0.8));
                g.fill(rect(x, top + width * 0.4, width, HORIZON - top));
            } else {
                g.fill(rect(x, top, width, HORIZON - top + 10));
            }
            g.setColor(window);
            for (double wy = top + 30; wy < HORIZON - 20; wy += 34) {
                for (double wx = x + 12; wx < x + width - 16; wx += 24) {
                    if (random.nextDouble() < 0.35) {
                        g.fill(rect(wx, wy, 10, 14));
                    }
                }
            }
            x += width + 6 + random.nextDouble() * 20;
        }
        g.setPaint(new GradientPaint(0, (float) HORIZON - 260, alpha(hex("#FF8A5C"), 0),
                0, (float) HORIZON, alpha(hex("#FF8A5C"), 0.45)));
        g.fill(rect(0, HORIZON - 260, W, 260));
    }

    private void tube(Graphics2D g) {
        for (double x : new double[] {180, 620, 1000, 1440}) {
            double y = curveY(x);
            Draw.fillOutlined(g, rect(x - 14, y + 30, 28, HORIZON - y - 30), hex("#3B2A6E"), OUTLINE, 4);
        }
        Draw.stroke(g, TUBE, alpha(OUTLINE, 0.9), 76);
        Draw.stroke(g, TUBE, alpha(hex("#BFEFFF"), 0.35), 66);
        Draw.stroke(g, TUBE, alpha(Color.WHITE, 0.25), 12);
    }

    private static double curveY(double x) {
        // Quadratische Bézierkurve mit symmetrischen Endpunkten: x ist linear in u.
        double u = (x - TUBE.getX1()) / (TUBE.getX2() - TUBE.getX1());
        return (1 - u) * (1 - u) * TUBE.getY1() + 2 * (1 - u) * u * TUBE.getCtrlY() + u * u * TUBE.getY2();
    }

    private void nearSkyline(Graphics2D g) {
        tower(g, 10, 200, 700, TowerTop.DOME, NEON_CYAN, 1);
        tower(g, 250, 440, 600, TowerTop.FLAT, neonPink, 2);
        needle(g, 780, 760);
        tower(g, 900, 1090, 650, TowerTop.STEPPED, neonPink, 3);
        tower(g, 1130, 1320, 560, TowerTop.FLAT, NEON_CYAN, 4);
        tower(g, 1370, 1560, 720, TowerTop.DOME, neonPink, 5);
        tower(g, 1580, 1720, 610, TowerTop.STEPPED, NEON_CYAN, 6);
    }

    private enum TowerTop { FLAT, DOME, STEPPED }

    private void tower(Graphics2D g, double x0, double x1, double top, TowerTop kind, Color neon, long seed) {
        double width = x1 - x0;
        Path2D shape = new Path2D.Double();
        switch (kind) {
            case DOME -> {
                shape.moveTo(x0, HORIZON + 10);
                shape.lineTo(x0, top + width / 2);
                shape.append(new Arc2D.Double(x0, top, width, width, 180, -180, Arc2D.OPEN), true);
                shape.lineTo(x1, HORIZON + 10);
            }
            case STEPPED -> {
                double step = width * 0.18;
                shape.moveTo(x0, HORIZON + 10);
                shape.lineTo(x0, top + 120);
                shape.lineTo(x0 + step, top + 120);
                shape.lineTo(x0 + step, top + 50);
                shape.lineTo(x0 + 2 * step, top + 50);
                shape.lineTo(x0 + 2 * step, top);
                shape.lineTo(x1 - 2 * step, top);
                shape.lineTo(x1 - 2 * step, top + 50);
                shape.lineTo(x1 - step, top + 50);
                shape.lineTo(x1 - step, top + 120);
                shape.lineTo(x1, top + 120);
                shape.lineTo(x1, HORIZON + 10);
            }
            case FLAT -> {
                shape.moveTo(x0, HORIZON + 10);
                shape.lineTo(x0, top + 20);
                shape.quadTo(x0, top, x0 + 20, top);
                shape.lineTo(x1 - 20, top);
                shape.quadTo(x1, top, x1, top + 20);
                shape.lineTo(x1, HORIZON + 10);
            }
        }
        shape.closePath();
        Draw.stroke(g, shape, alpha(neon, 0.25), 22);
        g.setPaint(new GradientPaint(0, (float) top, hex("#33206A"), 0, (float) HORIZON, hex("#1F1446")));
        g.fill(shape);
        Draw.stroke(g, shape, neon, 4);
        // Antenne
        double ax = (x0 + x1) / 2;
        Draw.stroke(g, new Line2D.Double(ax, top, ax, top - 70), hex("#2B1A58"), 6);
        g.setColor(alpha(neon, 0.5));
        g.fill(Draw.circle(ax, top - 74, 14));
        g.setColor(Color.WHITE);
        g.fill(Draw.circle(ax, top - 74, 5));
        // Fenster
        SplittableRandom random = new SplittableRandom(seed);
        double windowTop = kind == TowerTop.DOME ? top + width / 2 + 20 : top + (kind == TowerTop.STEPPED ? 140 : 40);
        for (double wy = windowTop; wy < HORIZON - 30; wy += 46) {
            for (double wx = x0 + 18; wx < x1 - 30; wx += 34) {
                double roll = random.nextDouble();
                if (roll < 0.45) {
                    g.setColor(alpha(roll < 0.2 ? WARM : NEON_CYAN, 0.75));
                    g.fill(Draw.roundRect(wx, wy, 18, 24, 6));
                } else {
                    g.setColor(alpha(Color.BLACK, 0.18));
                    g.fill(Draw.roundRect(wx, wy, 18, 24, 6));
                }
            }
        }
        // Leuchtstreifen
        g.setColor(alpha(neon, 0.8));
        g.fill(rect(x0 + 6, windowTop - 22, width - 12, 5));
    }

    private void needle(Graphics2D g, double cx, double top) {
        Path2D shaft = Draw.polyline(cx - 34, HORIZON + 10, cx - 12, top + 60, cx + 12, top + 60, cx + 34, HORIZON + 10);
        shaft.closePath();
        Draw.fillOutlined(g, shaft, hex("#2B1A58"), NEON_CYAN, 4);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, top), 110, new float[] {0f, 1f},
                new Color[] {alpha(NEON_CYAN, 0.45), alpha(NEON_CYAN, 0)}));
        g.fill(Draw.circle(cx, top, 110));
        Draw.fillOutlined(g, Draw.ellipse(cx, top + 40, 130, 46), hex("#33206A"), NEON_CYAN, 4);
        Draw.fillOutlined(g, Draw.circle(cx, top, 40), hex("#E9F9FF"), OUTLINE, 4);
        Draw.stroke(g, new Line2D.Double(cx, top - 40, cx, top - 120), hex("#E9F9FF"), 5);
    }

    private void billboardProjector(Graphics2D g) {
        double cx = BILLBOARD.getCenterX();
        Path2D beam = Draw.polyline(cx - 20, 650, BILLBOARD.getMinX() + 20, BILLBOARD.getMaxY(),
                BILLBOARD.getMaxX() - 20, BILLBOARD.getMaxY(), cx + 20, 650);
        beam.closePath();
        g.setPaint(new GradientPaint(0, 650, alpha(NEON_CYAN, 0.35), 0, (float) BILLBOARD.getMaxY(),
                alpha(NEON_CYAN, 0.05)));
        g.fill(beam);
        Draw.fillOutlined(g, Draw.roundRect(cx - 44, 640, 88, 26, 10), hex("#3B2A6E"), NEON_CYAN, 3);
    }

    // ------------------------------------------------------------------ Platz

    private void plaza(Graphics2D g) {
        g.setPaint(new GradientPaint(0, (float) HORIZON, hex("#2E1D57"), 0, (float) H, hex("#140C2E")));
        g.fill(rect(0, HORIZON, W, H - HORIZON));
        Shape clip = g.getClip();
        g.clip(rect(0, HORIZON, W, H - HORIZON));
        g.setColor(alpha(neonPink, 0.5));
        g.setStroke(Draw.round(3));
        for (int k = 1; k <= 10; k++) {
            double y = HORIZON + Math.pow(k / 10.0, 2) * (H - HORIZON);
            g.draw(new Line2D.Double(0, y, W, y));
        }
        double vx = W / 2;
        double vy = HORIZON - 160;
        for (double x = -1400; x <= W + 1400; x += 200) {
            g.draw(new Line2D.Double(vx, vy, x, H));
        }
        g.setClip(clip);
        g.setPaint(new GradientPaint(0, (float) HORIZON, alpha(hex("#FF8A5C"), 0.75), 0, (float) HORIZON + 50,
                alpha(hex("#FF8A5C"), 0)));
        g.fill(rect(0, HORIZON, W, 50));
        Draw.stroke(g, new Line2D.Double(0, HORIZON, W, HORIZON), hex("#FFC1A1"), 4);
    }

    private void lampPost(Graphics2D g, double x) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x, 1080), 200, new float[] {0f, 1f},
                new Color[] {alpha(NEON_CYAN, 0.45), alpha(NEON_CYAN, 0)}));
        g.fill(Draw.circle(x, 1080, 200));
        Draw.fillOutlined(g, Draw.roundRect(x - 13, 1100, 26, 620, 12), hex("#3B2A6E"), OUTLINE, 4);
        g.setColor(NEON_CYAN);
        g.fill(rect(x - 3, 1130, 6, 560));
        Draw.fillOutlined(g, Draw.ellipse(x, 1722, 90, 24), hex("#3B2A6E"), OUTLINE, 4);
        Draw.fillOutlined(g, Draw.circle(x, 1080, 30), hex("#E9FDFF"), OUTLINE, 4);
    }

    // ------------------------------------------------------------------ Bewegte Teile

    private void transitCapsule(Graphics2D g, double t) {
        double u = ((t * 0.11 + 0.15) % 1.4) - 0.2;
        double x = TUBE.getX1() + u * (TUBE.getX2() - TUBE.getX1());
        double y = curveY(x);
        double slope = (curveY(x + 1) - y);
        Graphics2D c = (Graphics2D) g.create();
        try {
            c.clip(rect(0, 0, W, H));
            c.translate(x, y);
            c.rotate(Math.atan(slope));
            for (int i = -1; i <= 1; i++) {
                double ox = i * 118;
                Draw.fillOutlined(c, Draw.roundRect(ox - 56, -24, 112, 48, 30), hex("#EEF3F8"), OUTLINE, 4);
                c.setColor(NEON_CYAN);
                c.fill(Draw.roundRect(ox - 42, -12, 84, 14, 8));
            }
        } finally {
            c.dispose();
        }
        Draw.stroke(g, TUBE, alpha(Color.WHITE, 0.18), 50);
    }

    private static void car(Graphics2D g, double x, double y, int direction, Color color) {
        Graphics2D c = (Graphics2D) g.create();
        try {
            c.translate(x, y);
            c.scale(direction, 1);
            c.setPaint(new GradientPaint(-60, 0, alpha(color, 0.55), -230, 0, alpha(color, 0)));
            c.fill(Draw.roundRect(-230, -6, 180, 12, 12));
            Draw.fillOutlined(c, Draw.roundRect(-58, -10, 116, 36, 30), color, OUTLINE, 4);
            Draw.fillOutlined(c, new Arc2D.Double(-30, -34, 62, 52, 0, 180, Arc2D.CHORD),
                    alpha(hex("#BFF6FF"), 0.9), OUTLINE, 4);
            c.setColor(Color.WHITE);
            c.fill(Draw.circle(52, 6, 6));
            c.setColor(alpha(Color.WHITE, 0.35));
            c.fill(Draw.ellipse(-14, -2, 40, 8));
        } finally {
            c.dispose();
        }
    }

    private void billboard(Graphics2D g, double t) {
        double flicker = 0.86 + 0.14 * Math.sin(t * 23) * Math.sin(t * 7.3);
        g.setColor(alpha(NEON_CYAN, 0.14 * flicker));
        g.fill(Draw.roundRect(BILLBOARD.getX(), BILLBOARD.getY(), BILLBOARD.getWidth(), BILLBOARD.getHeight(), 24));
        Shape clip = g.getClip();
        g.clip(BILLBOARD);
        g.setColor(alpha(NEON_CYAN, 0.10));
        for (double y = BILLBOARD.getY() + (t * 30) % 10; y < BILLBOARD.getMaxY(); y += 10) {
            g.fill(rect(BILLBOARD.getX(), y, BILLBOARD.getWidth(), 3));
        }
        g.setClip(clip);
        Draw.stroke(g, Draw.roundRect(BILLBOARD.getX(), BILLBOARD.getY(), BILLBOARD.getWidth(),
                BILLBOARD.getHeight(), 24), alpha(NEON_CYAN, 0.85 * flicker), 5);
        Shape small = Draw.text(g, "WILLKOMMEN IM", Fonts.black(30), BILLBOARD.getCenterX(), BILLBOARD.getY() + 46);
        g.setColor(alpha(hex("#CFFBFF"), 0.9 * flicker));
        g.fill(small);
        Shape title = Draw.text(g, "JAHR 2526", Fonts.black(66), BILLBOARD.getCenterX(), BILLBOARD.getY() + 118);
        Draw.stroke(g, title, alpha(NEON_CYAN, 0.18 * flicker), 16);
        Draw.stroke(g, title, alpha(NEON_CYAN, 0.35 * flicker), 8);
        g.setColor(alpha(hex("#E9FDFF"), flicker));
        g.fill(title);
    }
}
