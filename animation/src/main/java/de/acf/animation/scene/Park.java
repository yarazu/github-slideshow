package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.core.story.TimeOfDay;
import de.acf.core.timeline.Staging;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.SplittableRandom;

import static de.acf.animation.draw.Draw.alpha;
import static de.acf.animation.draw.Draw.hex;
import static de.acf.animation.draw.Draw.rect;

/** Stadtpark: Himmel nach Tageszeit, Hügel, Bäume, Weg, Parkbank, Laterne, ziehende Wolken. */
final class Park implements Background {

    static final String ID = "park";
    private static final double W = Staging.WORLD_WIDTH;
    private static final double H = Staging.FRAME_HEIGHT;
    private static final double HORIZON = 1250;
    private static final Color OUTLINE = hex("#2E3B2A");
    private static final double OW = 5;

    private final TimeOfDay time;
    private final Color accent;

    Park(Scenery scenery) {
        this.time = scenery.timeOr(TimeOfDay.DAY);
        this.accent = scenery.colorOr(hex("#E85D75"));
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Point2D portalAnchor() {
        return new Point2D.Double(1120, 900);
    }

    @Override
    public Color mood() {
        return time == TimeOfDay.NIGHT ? alpha(hex("#0E1238"), 0.32) : null;
    }

    @Override
    public void paintStatic(Graphics2D g) {
        SkyKit.paintSky(g, rect(0, 0, W, HORIZON), time, 11);
        hills(g);
        grass(g);
        path(g);
        for (double[] tree : new double[][] {{170, 1260, 1.15}, {560, 1210, 0.8}, {1460, 1250, 1.2}}) {
            tree(g, tree[0], tree[1], tree[2]);
        }
        flowers(g);
        lamp(g, 330);
        bench(g, 1210, 1600);
    }

    @Override
    public void paintAnimated(Graphics2D g, double t) {
        if (time != TimeOfDay.NIGHT) {
            for (int i = 0; i < 3; i++) {
                double x = (180 + i * 560 + t * (18 + 6 * i)) % (W + 400) - 200;
                cloud(g, x, 180 + i * 130, 0.8 + 0.25 * i);
            }
        } else {
            SplittableRandom random = new SplittableRandom(3);
            for (int i = 0; i < 12; i++) {
                double x = random.nextDouble() * W;
                double y = 1250 + random.nextDouble() * 400;
                double blink = 0.5 + 0.5 * Math.sin(t * (1.5 + random.nextDouble()) + i);
                g.setColor(alpha(hex("#F7FF9E"), 0.75 * blink));
                g.fill(Draw.circle(x + 20 * Math.sin(t * 0.7 + i), y + 12 * Math.cos(t * 0.9 + i), 5));
            }
        }
        if (time == TimeOfDay.NIGHT || time == TimeOfDay.EVENING) {
            g.setPaint(new RadialGradientPaint(new Point2D.Double(330, 900), 260, new float[] {0f, 1f},
                    new Color[] {alpha(hex("#FFE9A8"), time == TimeOfDay.NIGHT ? 0.55 : 0.3),
                            alpha(hex("#FFE9A8"), 0)}));
            g.fill(Draw.circle(330, 900, 260));
        }
    }

    private void hills(Graphics2D g) {
        Color far = time == TimeOfDay.NIGHT ? hex("#2C4A5A") : hex("#8FC4A1");
        Color near = time == TimeOfDay.NIGHT ? hex("#244034") : hex("#6DB37E");
        Path2D back = new Path2D.Double();
        back.moveTo(0, HORIZON);
        back.quadTo(300, 980, 700, 1120);
        back.quadTo(1050, 1240, 1300, 1060);
        back.quadTo(1480, 960, W, 1100);
        back.lineTo(W, HORIZON + 50);
        back.lineTo(0, HORIZON + 50);
        back.closePath();
        g.setColor(far);
        g.fill(back);
        Path2D front = new Path2D.Double();
        front.moveTo(0, 1200);
        front.quadTo(500, 1120, 900, 1230);
        front.quadTo(1300, 1320, W, 1180);
        front.lineTo(W, HORIZON + 80);
        front.lineTo(0, HORIZON + 80);
        front.closePath();
        g.setColor(near);
        g.fill(front);
    }

    private void grass(Graphics2D g) {
        Color top = time == TimeOfDay.NIGHT ? hex("#2F5A3C") : hex("#7BC46A");
        Color bottom = time == TimeOfDay.NIGHT ? hex("#244A30") : hex("#5FA85A");
        g.setPaint(new GradientPaint(0, (float) HORIZON, top, 0, (float) H, bottom));
        g.fill(rect(0, HORIZON, W, H - HORIZON));
        SplittableRandom random = new SplittableRandom(5);
        g.setColor(alpha(SkyKit.shade(bottom, 0.8), 0.7));
        g.setStroke(Draw.round(4));
        for (int i = 0; i < 160; i++) {
            double x = random.nextDouble() * W;
            double y = HORIZON + 40 + random.nextDouble() * (H - HORIZON - 40);
            g.draw(new java.awt.geom.Line2D.Double(x, y, x + 6, y - 16));
        }
    }

    private void path(Graphics2D g) {
        Path2D p = new Path2D.Double();
        p.moveTo(720, HORIZON);
        p.curveTo(760, 1450, 520, 1620, 380, H);
        p.lineTo(1240, H);
        p.curveTo(1060, 1620, 900, 1450, 880, HORIZON);
        p.closePath();
        Draw.fillOutlined(g, p, time == TimeOfDay.NIGHT ? hex("#8C7B63") : hex("#E8D2A6"), alpha(OUTLINE, 0.5), 4);
    }

    private void tree(Graphics2D g, double x, double ground, double size) {
        Draw.fillOutlined(g, Draw.roundRect(x - 26 * size, ground - 260 * size, 52 * size, 270 * size, 20),
                hex("#7A4E2D"), OUTLINE, OW);
        Color leaf = time == TimeOfDay.NIGHT ? hex("#2E5E45") : hex("#4FA65B");
        Color leafLight = time == TimeOfDay.NIGHT ? hex("#3B7055") : hex("#6CC174");
        double[][] blobs = {{0, -330, 150}, {-110, -260, 110}, {110, -260, 115}, {-60, -420, 110}, {70, -410, 105}};
        java.awt.geom.Area crown = new java.awt.geom.Area();
        for (double[] b : blobs) {
            crown.add(new java.awt.geom.Area(Draw.circle(x + b[0] * size, ground + b[1] * size, b[2] * size)));
        }
        Draw.fillOutlined(g, crown, leaf, OUTLINE, OW);
        g.setColor(leafLight);
        g.fill(Draw.circle(x - 40 * size, ground - 380 * size, 60 * size));
    }

    private void flowers(Graphics2D g) {
        SplittableRandom random = new SplittableRandom(9);
        for (int i = 0; i < 26; i++) {
            double x = random.nextDouble() * W;
            double y = 1330 + random.nextDouble() * 200;
            if (x > 600 && x < 1000) {
                continue;
            }
            g.setColor(i % 3 == 0 ? hex("#FFF3B0") : accent);
            for (int k = 0; k < 5; k++) {
                double a = k * 2 * Math.PI / 5;
                g.fill(Draw.circle(x + 8 * Math.cos(a), y + 8 * Math.sin(a), 6));
            }
            g.setColor(hex("#FFD166"));
            g.fill(Draw.circle(x, y, 5));
        }
    }

    private void lamp(Graphics2D g, double x) {
        Draw.fillOutlined(g, rect(x - 10, 900, 20, 660), hex("#3A3F58"), OUTLINE, 4);
        Draw.fillOutlined(g, Draw.roundRect(x - 40, 860, 80, 70, 18),
                time == TimeOfDay.NIGHT || time == TimeOfDay.EVENING ? hex("#FFE9A8") : hex("#DDE6EE"), OUTLINE, 4);
        Draw.fillOutlined(g, Draw.roundRect(x - 50, 845, 100, 24, 10), hex("#3A3F58"), OUTLINE, 4);
    }

    private void bench(Graphics2D g, double x, double y) {
        Color wood = accent;
        for (int i = 0; i < 2; i++) {
            Draw.fillOutlined(g, Draw.roundRect(x - 160, y - 150 + i * 44, 320, 30, 10), wood, OUTLINE, OW);
        }
        Draw.fillOutlined(g, Draw.roundRect(x - 175, y - 40, 350, 34, 10), SkyKit.shade(wood, 0.85), OUTLINE, OW);
        for (int side = -1; side <= 1; side += 2) {
            Draw.fillOutlined(g, rect(x + side * 140 - 9, y - 10, 18, 70), hex("#3A3F58"), OUTLINE, 4);
        }
    }

    private static void cloud(Graphics2D g, double x, double y, double size) {
        java.awt.geom.Area c = new java.awt.geom.Area();
        c.add(new java.awt.geom.Area(Draw.ellipse(x, y, 220 * size, 80 * size)));
        c.add(new java.awt.geom.Area(Draw.circle(x - 45 * size, y - 25 * size, 50 * size)));
        c.add(new java.awt.geom.Area(Draw.circle(x + 35 * size, y - 35 * size, 60 * size)));
        g.setColor(alpha(Color.WHITE, 0.9));
        g.fill(c);
    }
}
