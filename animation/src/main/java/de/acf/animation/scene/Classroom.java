package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.core.story.TimeOfDay;
import de.acf.core.timeline.Staging;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.Rectangle2D;

import static de.acf.animation.draw.Draw.alpha;
import static de.acf.animation.draw.Draw.hex;
import static de.acf.animation.draw.Draw.rect;

/** Klassenzimmer: Tafel mit Kreidezeichnungen, Fenster (Tageszeit), Uhr, Poster, Pult. */
final class Classroom implements Background {

    static final String ID = "klassenzimmer";
    private static final double W = Staging.WORLD_WIDTH;
    private static final double H = Staging.FRAME_HEIGHT;
    private static final double FLOOR_Y = 1500;
    private static final Color OUTLINE = hex("#2E2A3D");
    private static final double OW = 5;
    private static final double CLOCK_X = 1290;
    private static final double CLOCK_Y = 300;

    private final TimeOfDay time;
    private final Color wall;

    Classroom(Scenery scenery) {
        this.time = scenery.timeOr(TimeOfDay.MORNING);
        this.wall = scenery.colorOr(hex("#CDE5D3"));
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Point2D portalAnchor() {
        return new Point2D.Double(800, 760);
    }

    @Override
    public Color mood() {
        return SkyKit.mood(time, TimeOfDay.MORNING);
    }

    @Override
    public void paintStatic(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, wall, 0, (float) FLOOR_Y, SkyKit.shade(wall, 0.9)));
        g.fill(rect(0, 0, W, FLOOR_Y));
        g.setColor(SkyKit.shade(wall, 0.8));
        g.fill(rect(0, 1180, W, FLOOR_Y - 1180));
        Draw.fillOutlined(g, rect(-10, 1170, W + 20, 18), SkyKit.shade(wall, 0.7), OUTLINE, 3);
        floor(g);
        window(g, rect(80, 300, 300, 520));
        chalkboard(g);
        clockFace(g);
        poster(g, 1440, 500, hex("#FFD166"), "ABC");
        poster(g, 1440, 820, hex("#7DCFB6"), "1+1");
        desk(g, 1230, 1500);
    }

    @Override
    public void paintAnimated(Graphics2D g, double t) {
        double minutes = 9 * 60 + 40 + t / 6;
        hand(g, minutes / 720 * 2 * Math.PI, 34, 7);
        hand(g, (minutes % 60) / 60 * 2 * Math.PI, 48, 5);
    }

    private void floor(Graphics2D g) {
        g.setColor(hex("#C9B79C"));
        g.fill(rect(0, FLOOR_Y, W, H - FLOOR_Y));
        g.setColor(alpha(hex("#A8957A"), 0.6));
        for (double x = -200; x < W; x += 110) {
            g.fill(rect(x, FLOOR_Y, 4, H - FLOOR_Y));
        }
        for (double y = FLOOR_Y; y < H; y += 110) {
            g.fill(rect(0, y, W, 4));
        }
    }

    private void window(Graphics2D g, Rectangle2D glass) {
        Draw.fillOutlined(g, Draw.roundRect(glass.getX() - 24, glass.getY() - 24, glass.getWidth() + 48,
                glass.getHeight() + 48, 16), hex("#F5F1E8"), OUTLINE, OW);
        java.awt.Shape clip = g.getClip();
        g.clip(glass);
        SkyKit.paintSky(g, glass, time, 21);
        g.setColor(time == TimeOfDay.NIGHT ? hex("#22364A") : hex("#7CBF84"));
        g.fill(Draw.ellipse(glass.getCenterX(), glass.getMaxY() + 40, glass.getWidth() * 1.6, 200));
        g.setClip(clip);
        g.setColor(hex("#F5F1E8"));
        g.fill(rect(glass.getCenterX() - 8, glass.getY(), 16, glass.getHeight()));
        g.fill(rect(glass.getX(), glass.getCenterY() - 8, glass.getWidth(), 16));
    }

    private void chalkboard(Graphics2D g) {
        Draw.fillOutlined(g, Draw.roundRect(470, 330, 680, 460, 14), hex("#8B5A2B"), OUTLINE, OW);
        Rectangle2D board = rect(494, 354, 632, 412);
        g.setColor(hex("#2F5D4E"));
        g.fill(board);
        Color chalk = alpha(Color.WHITE, 0.85);
        g.setColor(chalk);
        g.setStroke(new BasicStroke(5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 54));
        g.drawString("2 + 3 = 5", 540, 450);
        g.drawString("A B C", 540, 540);
        g.draw(Draw.circle(1020, 470, 50));
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            g.draw(new Line2D.Double(1020 + 64 * Math.cos(a), 470 + 64 * Math.sin(a), 1020 + 84 * Math.cos(a),
                    470 + 84 * Math.sin(a)));
        }
        g.draw(new QuadCurve2D.Double(560, 690, 700, 600, 840, 690));
        g.setColor(alpha(Color.WHITE, 0.12));
        g.fill(rect(520, 600, 200, 50));
        Draw.fillOutlined(g, rect(480, 780, 660, 18), hex("#A0703F"), OUTLINE, 3);
        g.setColor(Color.WHITE);
        g.fill(rect(560, 772, 40, 10));
    }

    private void clockFace(Graphics2D g) {
        Draw.fillOutlined(g, Draw.circle(CLOCK_X, CLOCK_Y, 70), hex("#E85D75"), OUTLINE, OW);
        Draw.fillOutlined(g, Draw.circle(CLOCK_X, CLOCK_Y, 56), hex("#FFFBF2"), OUTLINE, 3);
        g.setColor(OUTLINE);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            g.fill(Draw.circle(CLOCK_X + 46 * Math.sin(a), CLOCK_Y - 46 * Math.cos(a), 3.5));
        }
    }

    private void hand(Graphics2D g, double angle, double length, double width) {
        Draw.stroke(g, new Line2D.Double(CLOCK_X, CLOCK_Y, CLOCK_X + length * Math.sin(angle),
                CLOCK_Y - length * Math.cos(angle)), OUTLINE, width);
    }

    private void poster(Graphics2D g, double x, double y, Color color, String text) {
        Draw.fillOutlined(g, Draw.roundRect(x - 80, y - 110, 160, 220, 12), color, OUTLINE, 4);
        g.setColor(OUTLINE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 46));
        g.drawString(text, (float) (x - g.getFontMetrics().stringWidth(text) / 2.0), (float) (y + 16));
    }

    private void desk(Graphics2D g, double x, double floor) {
        Draw.fillOutlined(g, Draw.roundRect(x - 210, floor - 260, 420, 40, 10), hex("#C98F5B"), OUTLINE, OW);
        Draw.fillOutlined(g, rect(x - 190, floor - 222, 380, 222), hex("#B07A48"), OUTLINE, OW);
        Draw.fillOutlined(g, Draw.roundRect(x - 140, floor - 330, 90, 70, 10), hex("#E85D75"), OUTLINE, 4);
        Draw.fillOutlined(g, Draw.circle(x + 100, floor - 300, 40), hex("#FF6B6B"), OUTLINE, 4);
        Draw.stroke(g, new QuadCurve2D.Double(x + 100, floor - 340, x + 110, floor - 360, x + 125, floor - 362),
                hex("#4F8A3C"), 6);
    }
}
