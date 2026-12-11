package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.core.story.TimeOfDay;
import de.acf.core.timeline.Staging;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.SplittableRandom;

import static de.acf.animation.draw.Draw.alpha;
import static de.acf.animation.draw.Draw.hex;
import static de.acf.animation.draw.Draw.rect;

/** Gemütliches Wohnzimmer am Abend: Fenster mit Sonnenuntergang, Sofa, Fernseher, Stehlampe, Wanduhr. */
final class LivingRoom implements Background {

    static final String ID = "wohnzimmer";

    private final TimeOfDay time;
    private final Color wallColor;

    LivingRoom(Scenery scenery) {
        this.time = scenery.timeOr(TimeOfDay.EVENING);
        this.wallColor = scenery.colorOr(hex("#F2DCBB"));
    }

    @Override
    public Color mood() {
        return SkyKit.mood(time, TimeOfDay.EVENING);
    }

    private static final double W = Staging.WORLD_WIDTH;
    private static final double H = Staging.FRAME_HEIGHT;
    private static final double FLOOR_Y = 1512;
    private static final Color OUTLINE = hex("#3B2F4A");
    private static final double OW = 5;

    private static final double CLOCK_X = 1180;
    private static final double CLOCK_Y = 400;
    private static final Rectangle2D TV_SCREEN = rect(1196, 1076, 248, 198);

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Point2D portalAnchor() {
        return new Point2D.Double(1110, 820);
    }

    @Override
    public void paintStatic(Graphics2D g) {
        wall(g);
        window(g);
        curtains(g);
        pictureFrame(g);
        clockFace(g);
        floor(g);
        rug(g);
        floorLamp(g);
        sideTable(g);
        sofa(g);
        sideboard(g);
    }

    @Override
    public void paintAnimated(Graphics2D g, double t) {
        tvScreen(g, t);
        clockHands(g, t);
    }

    // ------------------------------------------------------------------ Wand und Boden

    private void wall(Graphics2D g) {
        g.setColor(wallColor);
        g.fill(rect(0, 0, W, FLOOR_Y));
        g.setColor(SkyKit.shade(wallColor, 0.972));
        for (double x = 0; x < W; x += 120) {
            g.fill(rect(x, 0, 60, FLOOR_Y));
        }
        g.setColor(alpha(SkyKit.shade(wallColor, 0.9), 0.7));
        for (double x = 90; x < W; x += 120) {
            for (double y = 70; y < 1460; y += 90) {
                g.fill(Draw.circle(x, y, 5));
            }
        }
        g.setPaint(new GradientPaint(0, 0, alpha(hex("#B98D5E"), 0.45), 0, 520, alpha(hex("#B98D5E"), 0)));
        g.fill(rect(0, 0, W, 520));
        g.setColor(hex("#FFF6E8"));
        g.fill(rect(0, 0, W, 36));
        g.setColor(alpha(OUTLINE, 0.22));
        g.fill(rect(0, 36, W, 7));
        g.setColor(hex("#FFF6E8"));
        g.fill(rect(0, FLOOR_Y - 44, W, 44));
        g.setColor(alpha(OUTLINE, 0.35));
        g.fill(rect(0, FLOOR_Y - 44, W, 5));
    }

    private void floor(Graphics2D g) {
        g.setColor(hex("#C98F5B"));
        g.fill(rect(0, FLOOR_Y, W, H - FLOOR_Y));
        SplittableRandom random = new SplittableRandom(7);
        Color joint = alpha(hex("#9C6436"), 0.75);
        Color light = alpha(hex("#DDA673"), 0.55);
        for (double y = FLOOR_Y; y < H; y += 52) {
            double x = -random.nextDouble() * 300;
            while (x < W) {
                double length = 260 + random.nextDouble() * 260;
                if (random.nextDouble() < 0.4) {
                    g.setColor(light);
                    g.fill(rect(x, y + 8, length, 10));
                }
                g.setColor(joint);
                g.fill(rect(x + length, y, 4, 52));
                x += length;
            }
            g.setColor(joint);
            g.fill(rect(0, y, W, 4));
        }
        g.setPaint(new GradientPaint(0, (float) FLOOR_Y, alpha(Color.BLACK, 0.22), 0, (float) FLOOR_Y + 60,
                alpha(Color.BLACK, 0)));
        g.fill(rect(0, FLOOR_Y, W, 60));
    }

    private void rug(Graphics2D g) {
        Ellipse2D rug = Draw.ellipse(820, 1752, 1240, 220);
        Draw.fillOutlined(g, rug, hex("#D95D52"), OUTLINE, OW);
        Draw.stroke(g, Draw.ellipse(820, 1752, 1150, 172), hex("#F4B860"), 12);
        g.setColor(hex("#B94A43"));
        g.fill(Draw.ellipse(820, 1752, 820, 104));
        Draw.stroke(g, Draw.ellipse(820, 1752, 820, 104), hex("#F4B860"), 6);
        g.setColor(hex("#F4B860"));
        for (int i = 0; i < 9; i++) {
            double x = 820 + (i - 4) * 80;
            g.fill(Draw.ellipse(x, 1752, 22, 12));
        }
    }

    // ------------------------------------------------------------------ Fenster

    private void window(Graphics2D g) {
        RoundRectangle2D frame = Draw.roundRect(290, 280, 380, 590, 26);
        Draw.fillOutlined(g, frame, hex("#FFF8EE"), OUTLINE, OW);
        Rectangle2D glass = rect(318, 308, 324, 534);
        Shape clip = g.getClip();
        if (time == TimeOfDay.EVENING) {
            g.setPaint(new LinearGradientPaint(0, 308, 0, 842, new float[] {0f, 0.5f, 1f},
                    new Color[] {hex("#5B4BC4"), hex("#F3779E"), hex("#FFC371")}));
            g.fill(glass);
            g.clip(glass);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(540, 760), 160, new float[] {0f, 1f},
                    new Color[] {alpha(hex("#FFF1B8"), 0.9), alpha(hex("#FFF1B8"), 0)}));
            g.fill(Draw.circle(540, 760, 160));
            g.setColor(hex("#FFE8A3"));
            g.fill(Draw.circle(540, 770, 62));
        } else {
            g.clip(glass);
            SkyKit.paintSky(g, glass, time, 7);
        }
        Path2D hills = new Path2D.Double();
        hills.moveTo(318, 790);
        hills.quadTo(400, 730, 470, 780);
        hills.quadTo(560, 830, 642, 760);
        hills.lineTo(642, 842);
        hills.lineTo(318, 842);
        hills.closePath();
        g.setColor(hex("#8A4FA3"));
        g.fill(hills);
        g.setColor(hex("#6E3A8A"));
        double[][] houses = {{330, 790, 40, 52}, {380, 770, 34, 72}, {590, 778, 38, 64}, {612, 800, 30, 42}};
        for (double[] h : houses) {
            g.fill(rect(h[0], h[1], h[2], h[3]));
        }
        g.setColor(alpha(Color.WHITE, 0.8));
        g.fill(Draw.circle(360, 360, 3));
        g.fill(Draw.circle(420, 336, 2));
        g.fill(Draw.circle(600, 380, 2.5));
        g.setColor(alpha(Color.WHITE, 0.25));
        Path2D shine = new Path2D.Double();
        shine.moveTo(338, 520);
        shine.lineTo(410, 330);
        shine.lineTo(440, 330);
        shine.lineTo(368, 520);
        shine.closePath();
        g.fill(shine);
        g.setClip(clip);
        g.setColor(hex("#FFF8EE"));
        g.fill(rect(470, 308, 20, 534));
        g.fill(rect(318, 562, 324, 18));
        Draw.stroke(g, rect(470, 308, 20, 534), alpha(OUTLINE, 0.5), 2);
        Draw.stroke(g, glass, OUTLINE, 4);
        Draw.fillOutlined(g, Draw.roundRect(266, 858, 428, 32, 12), hex("#FFF8EE"), OUTLINE, OW);
    }

    private void curtains(Graphics2D g) {
        Draw.stroke(g, new Line2D.Double(214, 252, 746, 252), hex("#7A4E2D"), 12);
        Draw.fillOutlined(g, Draw.circle(208, 252, 14), hex("#F4B860"), OUTLINE, 4);
        Draw.fillOutlined(g, Draw.circle(752, 252, 14), hex("#F4B860"), OUTLINE, 4);
        for (int side = -1; side <= 1; side += 2) {
            AffineTransform mirror = side < 0 ? new AffineTransform()
                    : new AffineTransform(-1, 0, 0, 1, 960, 0);
            Path2D curtain = new Path2D.Double();
            curtain.moveTo(222, 258);
            curtain.lineTo(354, 258);
            curtain.quadTo(314, 480, 298, 700);
            curtain.quadTo(300, 860, 352, 990);
            curtain.lineTo(222, 990);
            curtain.closePath();
            Shape shape = mirror.createTransformedShape(curtain);
            Draw.fillOutlined(g, shape, hex("#3E9E9A"), OUTLINE, OW);
            Shape clip = g.getClip();
            g.clip(shape);
            g.setColor(hex("#2F807C"));
            g.setStroke(Draw.round(9));
            for (double x : new double[] {250, 282, 316}) {
                Path2D fold = new Path2D.Double();
                fold.moveTo(x, 262);
                fold.quadTo(x - 18, 600, x - 6, 990);
                g.draw(mirror.createTransformedShape(fold));
            }
            g.setClip(clip);
            Shape tie = mirror.createTransformedShape(Draw.roundRect(250, 690, 76, 24, 12));
            Draw.fillOutlined(g, tie, hex("#F4B860"), OUTLINE, 4);
        }
    }

    // ------------------------------------------------------------------ Wanddekoration

    private void pictureFrame(Graphics2D g) {
        RoundRectangle2D frame = Draw.roundRect(760, 560, 180, 160, 10);
        Draw.fillOutlined(g, frame, hex("#8D5A3B"), OUTLINE, OW);
        Rectangle2D image = rect(778, 578, 144, 124);
        g.setPaint(new GradientPaint(0, 578, hex("#BDE0FE"), 0, 702, hex("#FFF3D6")));
        g.fill(image);
        Shape clip = g.getClip();
        g.clip(image);
        g.setColor(hex("#FFD166"));
        g.fill(Draw.circle(886, 616, 18));
        Path2D mountains = Draw.polyline(778, 702, 824, 626, 856, 664, 890, 636, 922, 690, 922, 702);
        mountains.closePath();
        g.setColor(hex("#6C8EBF"));
        g.fill(mountains);
        g.setColor(hex("#7FB069"));
        g.fill(rect(778, 686, 144, 16));
        g.setClip(clip);
        Draw.stroke(g, image, OUTLINE, 3);
    }

    private void clockFace(Graphics2D g) {
        Draw.fillOutlined(g, Draw.circle(CLOCK_X, CLOCK_Y, 62), hex("#4FB0A8"), OUTLINE, OW);
        Draw.fillOutlined(g, Draw.circle(CLOCK_X, CLOCK_Y, 48), hex("#FFFBF2"), OUTLINE, 3);
        g.setColor(OUTLINE);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            double r1 = i % 3 == 0 ? 34 : 39;
            g.setStroke(Draw.round(i % 3 == 0 ? 5 : 3));
            g.draw(new Line2D.Double(CLOCK_X + Math.sin(a) * r1, CLOCK_Y - Math.cos(a) * r1,
                    CLOCK_X + Math.sin(a) * 43, CLOCK_Y - Math.cos(a) * 43));
        }
    }

    private void clockHands(Graphics2D g, double t) {
        // Abends kurz vor halb acht; der Sekundenzeiger tickt mit der Szenenzeit.
        double seconds = 19 * 3600 + 26 * 60 + 10 + t;
        double hour = (seconds / 3600) % 12;
        double minute = (seconds / 60) % 60;
        double second = Math.floor(seconds % 60);
        hand(g, hour / 12 * 2 * Math.PI, 24, 6, OUTLINE);
        hand(g, minute / 60 * 2 * Math.PI, 36, 4.5, OUTLINE);
        hand(g, second / 60 * 2 * Math.PI, 40, 2.5, hex("#D95D52"));
        g.setColor(OUTLINE);
        g.fill(Draw.circle(CLOCK_X, CLOCK_Y, 5));
    }

    private static void hand(Graphics2D g, double angle, double length, double width, Color color) {
        Draw.stroke(g, new Line2D.Double(CLOCK_X, CLOCK_Y, CLOCK_X + Math.sin(angle) * length,
                CLOCK_Y - Math.cos(angle) * length), color, width);
    }

    // ------------------------------------------------------------------ Möbel

    private void floorLamp(Graphics2D g) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(200, 940), 330, new float[] {0f, 1f},
                new Color[] {alpha(hex("#FFE9A8"), 0.55), alpha(hex("#FFE9A8"), 0)}));
        g.fill(Draw.circle(200, 940, 330));
        Draw.tube(g, new Line2D.Double(200, 990, 200, 1490), 12, hex("#4A4453"), OUTLINE, 4);
        Draw.fillOutlined(g, Draw.ellipse(200, 1494, 120, 26), hex("#4A4453"), OUTLINE, 4);
        Path2D shade = Draw.polyline(150, 880, 250, 880, 284, 992, 116, 992);
        shade.closePath();
        Draw.fillOutlined(g, shade, hex("#FFF1C1"), OUTLINE, OW);
        g.setColor(alpha(hex("#F4B860"), 0.6));
        g.fill(rect(122, 970, 156, 14));
    }

    private void sideTable(Graphics2D g) {
        Draw.fillOutlined(g, Draw.roundRect(330, 1330, 150, 26, 10), hex("#A06A45"), OUTLINE, OW);
        Draw.tube(g, new Line2D.Double(350, 1356, 340, 1500), 12, hex("#8D5A3B"), OUTLINE, 4);
        Draw.tube(g, new Line2D.Double(460, 1356, 470, 1500), 12, hex("#8D5A3B"), OUTLINE, 4);
        // Schale mit Chips
        Path2D bowl = new Path2D.Double();
        bowl.moveTo(350, 1296);
        bowl.quadTo(405, 1350, 460, 1296);
        bowl.closePath();
        SplittableRandom random = new SplittableRandom(11);
        for (int i = 0; i < 9; i++) {
            double cx = 362 + i * 11 + random.nextDouble() * 4;
            double cy = 1290 - random.nextDouble() * 18;
            Path2D chip = Draw.polyline(cx - 12, cy + 6, cx, cy - 12, cx + 12, cy + 6);
            chip.closePath();
            Draw.fillOutlined(g, chip, hex("#FFC94A"), hex("#C98A1E"), 2.5);
        }
        Draw.fillOutlined(g, bowl, hex("#E85D75"), OUTLINE, 4);
    }

    private void sofa(Graphics2D g) {
        Color body = hex("#F2B84B");
        Color shade = hex("#D99A2B");
        Color cushion = hex("#F7CD6F");
        for (double x : new double[] {590, 1090}) {
            Draw.tube(g, new Line2D.Double(x, 1490, x, 1514), 18, hex("#7A4E2D"), OUTLINE, 4);
        }
        Draw.fillOutlined(g, Draw.roundRect(560, 1120, 560, 260, 60), shade, OUTLINE, OW);
        Draw.fillOutlined(g, Draw.roundRect(600, 1140, 236, 190, 46), cushion, OUTLINE, 4);
        Draw.fillOutlined(g, Draw.roundRect(844, 1140, 236, 190, 46), cushion, OUTLINE, 4);
        Draw.fillOutlined(g, Draw.roundRect(570, 1300, 540, 110, 40), body, OUTLINE, OW);
        Draw.fillOutlined(g, Draw.roundRect(570, 1380, 540, 112, 26), shade, OUTLINE, OW);
        Draw.fillOutlined(g, Draw.roundRect(530, 1230, 100, 262, 46), body, OUTLINE, OW);
        Draw.fillOutlined(g, Draw.roundRect(1050, 1230, 100, 262, 46), body, OUTLINE, OW);
        g.setColor(alpha(Color.WHITE, 0.35));
        g.fill(Draw.roundRect(548, 1246, 24, 120, 12));
        g.fill(Draw.roundRect(1068, 1246, 24, 120, 12));
        pillow(g, 660, 1250, -12, hex("#4FB0A8"));
        pillow(g, 1010, 1250, 14, hex("#EF8FA6"));
    }

    private static void pillow(Graphics2D g, double cx, double cy, double angle, Color color) {
        Graphics2D p = (Graphics2D) g.create();
        try {
            p.translate(cx, cy);
            p.rotate(Math.toRadians(angle));
            Path2D shape = new Path2D.Double();
            shape.moveTo(-60, -52);
            shape.quadTo(0, -40, 60, -52);
            shape.quadTo(50, 0, 60, 52);
            shape.quadTo(0, 40, -60, 52);
            shape.quadTo(-50, 0, -60, -52);
            shape.closePath();
            Draw.fillOutlined(p, shape, color, OUTLINE, 4);
            p.setColor(alpha(Color.WHITE, 0.3));
            p.fill(Draw.ellipse(-18, -18, 40, 22));
        } finally {
            p.dispose();
        }
    }

    private void sideboard(Graphics2D g) {
        Draw.fillOutlined(g, Draw.roundRect(1160, 1310, 360, 186, 16), hex("#8D5A3B"), OUTLINE, OW);
        Draw.fillOutlined(g, Draw.roundRect(1178, 1330, 156, 148, 10), hex("#A06A45"), OUTLINE, 3);
        Draw.fillOutlined(g, Draw.roundRect(1346, 1330, 156, 148, 10), hex("#A06A45"), OUTLINE, 3);
        g.setColor(hex("#F4B860"));
        g.fill(Draw.circle(1316, 1404, 7));
        g.fill(Draw.circle(1364, 1404, 7));
        // Fernseher
        g.setPaint(new RadialGradientPaint(new Point2D.Double(1320, 1170), 260, new float[] {0f, 1f},
                new Color[] {alpha(hex("#9AD1FF"), 0.35), alpha(hex("#9AD1FF"), 0)}));
        g.fill(Draw.circle(1320, 1170, 260));
        Draw.fillOutlined(g, rect(1296, 1284, 48, 28), hex("#2B2D42"), OUTLINE, 3);
        Draw.fillOutlined(g, Draw.roundRect(1180, 1060, 280, 230, 18), hex("#2B2D42"), OUTLINE, OW);
    }

    /** Laufende "Lieblingsserie" auf dem Fernseher. */
    private void tvScreen(Graphics2D g, double t) {
        Shape clip = g.getClip();
        g.clip(TV_SCREEN);
        float hue = (float) ((t * 0.05) % 1.0);
        g.setPaint(new GradientPaint(0, 1076, Color.getHSBColor(hue, 0.55f, 0.95f), 0, 1274,
                Color.getHSBColor((hue + 0.15f) % 1f, 0.7f, 0.7f)));
        g.fill(TV_SCREEN);
        g.setColor(alpha(hex("#2B2D42"), 0.85));
        g.fill(rect(1196, 1232, 248, 42));
        double bounce = Math.abs(Math.sin(t * 3.2));
        double bx = 1230 + ((t * 70) % 180);
        g.setColor(hex("#FFF3D6"));
        g.fill(Draw.circle(bx, 1222 - bounce * 90, 18));
        g.setColor(alpha(Color.BLACK, 0.25));
        g.fill(Draw.ellipse(bx, 1234, 36 - bounce * 14, 8));
        g.setColor(alpha(Color.WHITE, 0.10));
        for (double y = 1076 + (t * 40) % 6; y < 1274; y += 6) {
            g.fill(rect(1196, y, 248, 2));
        }
        g.setClip(clip);
        Draw.stroke(g, TV_SCREEN, OUTLINE, 3);
        g.setColor(alpha(Color.WHITE, 0.18));
        Path2D glare = Draw.polyline(1206, 1086, 1290, 1086, 1220, 1190, 1206, 1190);
        glare.closePath();
        g.fill(glare);
    }
}
