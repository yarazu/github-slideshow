package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.core.story.TimeOfDay;
import de.acf.core.timeline.Staging;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import static de.acf.animation.draw.Draw.alpha;
import static de.acf.animation.draw.Draw.hex;
import static de.acf.animation.draw.Draw.rect;

/** Küche: Fliesenwand, Hängeschränke, Arbeitsplatte, Herd mit dampfendem Topf, Kühlschrank, Fenster. */
final class Kitchen implements Background {

    static final String ID = "kueche";
    private static final double W = Staging.WORLD_WIDTH;
    private static final double H = Staging.FRAME_HEIGHT;
    private static final double FLOOR_Y = 1520;
    private static final double COUNTER_Y = 1180;
    private static final Color OUTLINE = hex("#33283B");
    private static final double OW = 5;
    private static final double POT_X = 1080;

    private final TimeOfDay time;
    private final Color tile;

    Kitchen(Scenery scenery) {
        this.time = scenery.timeOr(TimeOfDay.MORNING);
        this.tile = scenery.colorOr(hex("#F3E6D2"));
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Point2D portalAnchor() {
        return new Point2D.Double(700, 760);
    }

    @Override
    public Color mood() {
        return SkyKit.mood(time, TimeOfDay.MORNING);
    }

    @Override
    public void paintStatic(Graphics2D g) {
        g.setColor(tile);
        g.fill(rect(0, 0, W, FLOOR_Y));
        g.setColor(SkyKit.shade(tile, 0.9));
        for (double x = 0; x < W; x += 90) {
            g.fill(rect(x, 0, 3, FLOOR_Y));
        }
        for (double y = 0; y < FLOOR_Y; y += 90) {
            g.fill(rect(0, y, W, 3));
        }
        g.setColor(hex("#9B6B4A"));
        g.fill(rect(0, FLOOR_Y, W, H - FLOOR_Y));
        g.setColor(alpha(hex("#7A5034"), 0.6));
        for (double x = 0; x < W; x += 160) {
            g.fill(rect(x, FLOOR_Y, 160, 6));
            g.fill(rect(x + (((int) (x / 160)) % 2) * 80, FLOOR_Y, 4, H - FLOOR_Y));
        }
        window(g, rect(560, 420, 300, 340));
        upperCabinets(g);
        fridge(g);
        counter(g);
        stove(g);
    }

    @Override
    public void paintAnimated(Graphics2D g, double t) {
        for (int i = 0; i < 4; i++) {
            double phase = (t * 0.45 + i * 0.25) % 1;
            double y = COUNTER_Y - 120 - phase * 260;
            double x = POT_X - 30 + i * 20 + 22 * Math.sin(t * 2 + i * 1.7 + phase * 5);
            g.setColor(alpha(Color.WHITE, 0.55 * (1 - phase)));
            g.fill(Draw.circle(x, y, 18 + 26 * phase));
        }
    }

    private void window(Graphics2D g, Rectangle2D glass) {
        Draw.fillOutlined(g, Draw.roundRect(glass.getX() - 20, glass.getY() - 20, glass.getWidth() + 40,
                glass.getHeight() + 40, 14), Color.WHITE, OUTLINE, OW);
        java.awt.Shape clip = g.getClip();
        g.clip(glass);
        SkyKit.paintSky(g, glass, time, 31);
        g.setClip(clip);
        g.setColor(Color.WHITE);
        g.fill(rect(glass.getCenterX() - 7, glass.getY(), 14, glass.getHeight()));
        Draw.fillOutlined(g, Draw.roundRect(glass.getX() - 30, glass.getMaxY() + 14, glass.getWidth() + 60, 22, 8),
                Color.WHITE, OUTLINE, 4);
        Draw.fillOutlined(g, Draw.roundRect(glass.getCenterX() - 30, glass.getMaxY() - 40, 60, 54, 10),
                hex("#E07A5F"), OUTLINE, 4);
        g.setColor(hex("#5FA85A"));
        g.fill(Draw.circle(glass.getCenterX(), glass.getMaxY() - 60, 30));
    }

    private void upperCabinets(Graphics2D g) {
        for (double x : new double[] {120, 300, 960, 1140, 1320}) {
            Draw.fillOutlined(g, Draw.roundRect(x, 260, 170, 320, 12), hex("#7FB7BE"), OUTLINE, OW);
            Draw.fillOutlined(g, Draw.roundRect(x + 74, 520, 22, 40, 8), hex("#F4D35E"), OUTLINE, 3);
        }
    }

    private void fridge(Graphics2D g) {
        Draw.fillOutlined(g, Draw.roundRect(40, 660, 300, FLOOR_Y - 660 + 10, 30), hex("#E8EEF2"), OUTLINE, OW);
        Draw.stroke(g, new java.awt.geom.Line2D.Double(46, 960, 334, 960), OUTLINE, 4);
        Draw.fillOutlined(g, Draw.roundRect(300, 760, 18, 140, 8), hex("#B8C4CC"), OUTLINE, 3);
        Draw.fillOutlined(g, Draw.roundRect(300, 1000, 18, 200, 8), hex("#B8C4CC"), OUTLINE, 3);
        Draw.fillOutlined(g, Draw.circle(150, 760, 18), hex("#E85D75"), OUTLINE, 3);
    }

    private void counter(Graphics2D g) {
        Draw.fillOutlined(g, rect(360, COUNTER_Y, W - 340, 40), hex("#D8C3A5"), OUTLINE, OW);
        for (double x = 380; x < W; x += 230) {
            Draw.fillOutlined(g, Draw.roundRect(x, COUNTER_Y + 50, 210, FLOOR_Y - COUNTER_Y - 60, 10),
                    hex("#7FB7BE"), OUTLINE, OW);
            Draw.fillOutlined(g, Draw.roundRect(x + 80, COUNTER_Y + 80, 50, 16, 6), hex("#F4D35E"), OUTLINE, 3);
        }
    }

    private void stove(Graphics2D g) {
        Draw.fillOutlined(g, Draw.roundRect(POT_X - 150, COUNTER_Y - 18, 300, 22, 6), hex("#3A3F58"), OUTLINE, 4);
        Draw.fillOutlined(g, Draw.roundRect(POT_X - 90, COUNTER_Y - 130, 180, 115, 20), hex("#E85D75"), OUTLINE,
                OW);
        Draw.fillOutlined(g, Draw.roundRect(POT_X - 100, COUNTER_Y - 145, 200, 26, 12), hex("#C9455C"), OUTLINE,
                4);
        Draw.fillOutlined(g, Draw.circle(POT_X, COUNTER_Y - 155, 14), hex("#3A3F58"), OUTLINE, 3);
    }
}
