package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.core.story.TimeOfDay;
import de.acf.core.timeline.Staging;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.SplittableRandom;

import static de.acf.animation.draw.Draw.alpha;
import static de.acf.animation.draw.Draw.hex;
import static de.acf.animation.draw.Draw.rect;

/** Büro: Fensterfront mit Skyline (Tageszeit), Schreibtisch mit Monitor, Whiteboard, Pflanze, Wasserspender. */
final class Office implements Background {

    static final String ID = "buero";
    private static final double W = Staging.WORLD_WIDTH;
    private static final double H = Staging.FRAME_HEIGHT;
    private static final double FLOOR_Y = 1500;
    private static final Color OUTLINE = hex("#26303F");
    private static final double OW = 5;
    private static final Rectangle2D SCREEN = rect(1158, 1060, 250, 150);

    private final TimeOfDay time;
    private final Color wall;

    Office(Scenery scenery) {
        this.time = scenery.timeOr(TimeOfDay.DAY);
        this.wall = scenery.colorOr(hex("#DCE3EC"));
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Point2D portalAnchor() {
        return new Point2D.Double(540, 860);
    }

    @Override
    public Color mood() {
        return SkyKit.mood(time, TimeOfDay.DAY);
    }

    @Override
    public void paintStatic(Graphics2D g) {
        g.setColor(wall);
        g.fill(rect(0, 0, W, FLOOR_Y));
        windowFront(g, rect(60, 180, 900, 700));
        g.setColor(hex("#6B7A8F"));
        g.fill(rect(0, FLOOR_Y, W, H - FLOOR_Y));
        g.setColor(alpha(hex("#56647A"), 0.7));
        for (double y = FLOOR_Y; y < H; y += 70) {
            g.fill(rect(0, y, W, 4));
        }
        Draw.fillOutlined(g, rect(-10, FLOOR_Y - 30, W + 20, 30), SkyKit.shade(wall, 0.8), OUTLINE, 3);
        whiteboard(g);
        desk(g);
        plant(g, 1520, FLOOR_Y);
        waterCooler(g, 90, FLOOR_Y);
    }

    @Override
    public void paintAnimated(Graphics2D g, double t) {
        g.setColor(hex("#1E2A3A"));
        g.fill(SCREEN);
        for (int i = 0; i < 5; i++) {
            double width = 60 + 80 * (0.5 + 0.5 * Math.sin(t * 1.3 + i * 1.1));
            g.setColor(i % 2 == 0 ? hex("#4FC3F7") : hex("#81C784"));
            g.fill(rect(SCREEN.getX() + 18, SCREEN.getY() + 18 + i * 24, width, 12));
        }
    }

    private void windowFront(Graphics2D g, Rectangle2D glass) {
        Draw.fillOutlined(g, rect(glass.getX() - 18, glass.getY() - 18, glass.getWidth() + 36,
                glass.getHeight() + 36), hex("#B8C2CF"), OUTLINE, OW);
        java.awt.Shape clip = g.getClip();
        g.clip(glass);
        SkyKit.paintSky(g, glass, time, 51);
        SplittableRandom random = new SplittableRandom(8);
        boolean dark = time == TimeOfDay.NIGHT || time == TimeOfDay.EVENING;
        for (double x = glass.getX(); x < glass.getMaxX(); x += 90 + random.nextDouble() * 40) {
            double height = 220 + random.nextDouble() * 340;
            double top = glass.getMaxY() - height;
            g.setColor(dark ? hex("#2B3352") : hex("#8FA3BF"));
            g.fill(rect(x, top, 80, height));
            g.setColor(dark ? alpha(hex("#FFD36B"), 0.8) : alpha(Color.WHITE, 0.5));
            for (double wy = top + 20; wy < glass.getMaxY() - 20; wy += 40) {
                for (double wx = x + 12; wx < x + 70; wx += 22) {
                    if (random.nextDouble() < (dark ? 0.45 : 0.7)) {
                        g.fill(rect(wx, wy, 10, 16));
                    }
                }
            }
        }
        g.setClip(clip);
        g.setColor(hex("#B8C2CF"));
        for (double x = glass.getX() + glass.getWidth() / 3; x < glass.getMaxX() - 10; x += glass.getWidth() / 3) {
            g.fill(rect(x - 7, glass.getY(), 14, glass.getHeight()));
        }
    }

    private void whiteboard(Graphics2D g) {
        Draw.fillOutlined(g, Draw.roundRect(1040, 300, 480, 330, 12), Color.WHITE, OUTLINE, OW);
        double[] bars = {120, 180, 150, 230};
        Color[] colors = {hex("#4FC3F7"), hex("#81C784"), hex("#FFB74D"), hex("#E57373")};
        for (int i = 0; i < bars.length; i++) {
            Draw.fillOutlined(g, rect(1100 + i * 95, 590 - bars[i], 60, bars[i]), colors[i], OUTLINE, 3);
        }
        Draw.stroke(g, new java.awt.geom.Line2D.Double(1080, 592, 1490, 592), OUTLINE, 4);
    }

    private void desk(Graphics2D g) {
        Draw.fillOutlined(g, Draw.roundRect(1100, 1250, 470, 34, 10), hex("#C9A27E"), OUTLINE, OW);
        for (double x : new double[] {1120, 1528}) {
            Draw.fillOutlined(g, rect(x, 1284, 24, FLOOR_Y - 1284), hex("#7D8796"), OUTLINE, 4);
        }
        Draw.fillOutlined(g, Draw.roundRect(SCREEN.getX() - 14, SCREEN.getY() - 14, SCREEN.getWidth() + 28,
                SCREEN.getHeight() + 28, 12), hex("#3A4556"), OUTLINE, OW);
        Draw.fillOutlined(g, rect(SCREEN.getCenterX() - 14, SCREEN.getMaxY() + 14, 28, 26), hex("#3A4556"),
                OUTLINE, 3);
        Draw.fillOutlined(g, Draw.roundRect(1440, 1180, 70, 70, 14), hex("#FFFFFF"), OUTLINE, 4);
    }

    private void plant(Graphics2D g, double x, double floor) {
        Draw.fillOutlined(g, Draw.roundRect(x - 60, floor - 150, 120, 150, 20), hex("#E07A5F"), OUTLINE, OW);
        for (int i = 0; i < 5; i++) {
            double a = Math.toRadians(-150 + i * 30);
            Draw.fillOutlined(g, Draw.ellipse(x + Math.cos(a) * 80, floor - 200 + Math.sin(a) * 90, 70, 150),
                    hex("#4FA65B"), OUTLINE, 4);
        }
    }

    private void waterCooler(Graphics2D g, double x, double floor) {
        Draw.fillOutlined(g, Draw.roundRect(x - 60, floor - 420, 120, 420, 16), hex("#E8EEF2"), OUTLINE, OW);
        Draw.fillOutlined(g, Draw.roundRect(x - 50, floor - 620, 100, 200, 40), alpha(hex("#7EC8E3"), 0.9),
                OUTLINE, OW);
    }
}
