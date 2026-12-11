package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.animation.draw.Fonts;
import de.acf.core.story.TimeOfDay;
import de.acf.core.timeline.Staging;

import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.Rectangle2D;

import static de.acf.animation.draw.Draw.alpha;
import static de.acf.animation.draw.Draw.hex;
import static de.acf.animation.draw.Draw.rect;

/** Wartesaal des Zeitamts: Infobildschirm mit Laufschrift, rückwärts laufende Uhr, Wartestühle, Nummernautomat. */
final class TimeOffice implements Background {

    static final String ID = "zeitamt";

    private final TimeOfDay time;
    private final Color wallColor;

    TimeOffice(Scenery scenery) {
        this.time = scenery.timeOr(TimeOfDay.DAY);
        this.wallColor = scenery.colorOr(hex("#E2E9D6"));
    }

    @Override
    public Color mood() {
        return SkyKit.mood(time, TimeOfDay.DAY);
    }

    private static final double W = Staging.WORLD_WIDTH;
    private static final double H = Staging.FRAME_HEIGHT;
    private static final double FLOOR_Y = 1500;
    private static final Color OUTLINE = hex("#2E2A3A");
    private static final double OW = 5;

    private static final Rectangle2D SCREEN = rect(360, 278, 900, 284);
    private static final Rectangle2D TICKER = rect(360, 510, 900, 52);
    private static final String TICKER_TEXT =
            "Aktuelle Wartezeit: ca. 300 Jahre   +++   Bitte haben Sie Geduld   +++   "
                    + "Ihr Anliegen ist uns wichtig   +++   ";
    private static final double CLOCK_X = 420;
    private static final double CLOCK_Y = 760;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Point2D portalAnchor() {
        return new Point2D.Double(430, 1180);
    }

    @Override
    public void paintStatic(Graphics2D g) {
        wall(g);
        ceilingLights(g);
        screenFrame(g);
        numberDisplayFrame(g);
        clockFace(g);
        floor(g);
        chairs(g);
        plant(g);
        ticketMachine(g);
        stanchions(g);
    }

    @Override
    public void paintAnimated(Graphics2D g, double t) {
        ticker(g, t);
        calledNumber(g, t);
        clockHands(g, t);
    }

    // ------------------------------------------------------------------ Raum

    private void wall(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, wallColor, 0, (float) FLOOR_Y, SkyKit.shade(wallColor, 0.91)));
        g.fill(rect(0, 0, W, FLOOR_Y));
        g.setColor(SkyKit.shade(wallColor, 0.84));
        g.fill(rect(0, 1094, W, FLOOR_Y - 1094));
        g.setColor(alpha(OUTLINE, 0.18));
        for (double x = 60; x < W; x += 140) {
            g.fill(rect(x, 1120, 4, FLOOR_Y - 1150));
        }
        Draw.fillOutlined(g, rect(-10, 1080, W + 20, 18), hex("#98AA92"), OUTLINE, 3);
        g.setColor(hex("#F4F1E6"));
        g.fill(rect(0, FLOOR_Y - 36, W, 36));
        g.setColor(alpha(OUTLINE, 0.35));
        g.fill(rect(0, FLOOR_Y - 36, W, 4));
    }

    private void ceilingLights(Graphics2D g) {
        for (double x : new double[] {300, 980}) {
            Path2D cone = Draw.polyline(x, 30, x + 340, 30, x + 460, 700, x - 120, 700);
            cone.closePath();
            g.setPaint(new GradientPaint(0, 30, alpha(Color.WHITE, 0.35), 0, 700, alpha(Color.WHITE, 0)));
            g.fill(cone);
            Draw.fillOutlined(g, Draw.roundRect(x, 6, 340, 28, 10), hex("#FFFDF0"), OUTLINE, 4);
        }
    }

    private void floor(Graphics2D g) {
        Color a = hex("#E9E4D4");
        Color b = hex("#D7CEB6");
        int row = 0;
        for (double y = FLOOR_Y; y < H; y += 70, row++) {
            int col = 0;
            for (double x = -60 * (row % 2); x < W; x += 120, col++) {
                g.setColor((row + col) % 2 == 0 ? a : b);
                g.fill(rect(x, y, 120, 70));
            }
        }
        g.setColor(alpha(OUTLINE, 0.12));
        for (double y = FLOOR_Y; y < H; y += 70) {
            g.fill(rect(0, y, W, 3));
        }
        g.setPaint(new GradientPaint(0, (float) FLOOR_Y, alpha(Color.BLACK, 0.2), 0, (float) FLOOR_Y + 60,
                alpha(Color.BLACK, 0)));
        g.fill(rect(0, FLOOR_Y, W, 60));
    }

    // ------------------------------------------------------------------ Bildschirm und Anzeigen

    private void screenFrame(Graphics2D g) {
        Draw.fillOutlined(g, Draw.roundRect(330, 250, 960, 340, 34), hex("#3A506B"), OUTLINE, OW);
        g.setColor(hex("#14213D"));
        g.fill(SCREEN);
        Shape title = Draw.text(g, "ZEITAMT", Fonts.black(116), SCREEN.getCenterX(), 405);
        Draw.stroke(g, title, alpha(hex("#7CF9FF"), 0.2), 16);
        g.setColor(hex("#7CF9FF"));
        g.fill(title);
        g.setColor(hex("#E0FBFC"));
        g.fill(Draw.text(g, "Abteilung für Zeitreisende", Fonts.extraBold(46), SCREEN.getCenterX(), 476));
        Draw.fillOutlined(g, Draw.roundRect(756, 590, 108, 40, 10), hex("#3A506B"), OUTLINE, 4);
    }

    private void ticker(Graphics2D g, double t) {
        Shape clip = g.getClip();
        g.clip(TICKER);
        g.setColor(hex("#1F2A44"));
        g.fill(TICKER);
        Font font = Fonts.extraBold(34);
        double width = Draw.textWidth(g, TICKER_TEXT, font);
        double offset = (t * 120) % width;
        g.setColor(hex("#FCA311"));
        for (double x = TICKER.getX() - offset; x < TICKER.getMaxX(); x += width) {
            g.fill(Draw.text(g, TICKER_TEXT, font, x + width / 2, TICKER.getY() + 38));
        }
        g.setClip(clip);
        Draw.stroke(g, Draw.roundRect(330, 250, 960, 340, 34), OUTLINE, OW);
    }

    private void numberDisplayFrame(Graphics2D g) {
        Draw.fillOutlined(g, Draw.roundRect(1360, 640, 220, 200, 20), hex("#3A506B"), OUTLINE, OW);
        g.setColor(hex("#14213D"));
        g.fill(Draw.roundRect(1376, 656, 188, 168, 12));
        g.setColor(hex("#E0FBFC"));
        g.fill(Draw.text(g, "AUFGERUFEN", Fonts.extraBold(26), 1470, 696));
    }

    private void calledNumber(Graphics2D g, double t) {
        double blink = 0.75 + 0.25 * Math.sin(t * 2.4);
        Shape number = Draw.text(g, "0017", Fonts.black(68), 1470, 792);
        Draw.stroke(g, number, alpha(hex("#FF3B3B"), 0.25 * blink), 12);
        g.setColor(alpha(hex("#FF5A5A"), blink));
        g.fill(number);
    }

    private void clockFace(Graphics2D g) {
        Draw.fillOutlined(g, Draw.circle(CLOCK_X, CLOCK_Y, 74), hex("#3A506B"), OUTLINE, OW);
        Draw.fillOutlined(g, Draw.circle(CLOCK_X, CLOCK_Y, 60), hex("#FFFDF5"), OUTLINE, 3);
        g.setColor(OUTLINE);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            double r1 = i % 3 == 0 ? 42 : 49;
            g.setStroke(Draw.round(i % 3 == 0 ? 5 : 3));
            g.draw(new Line2D.Double(CLOCK_X + Math.sin(a) * r1, CLOCK_Y - Math.cos(a) * r1,
                    CLOCK_X + Math.sin(a) * 54, CLOCK_Y - Math.cos(a) * 54));
        }
        g.setColor(alpha(OUTLINE, 0.7));
        g.fill(Draw.text(g, "rückwärts", Fonts.extraBold(14), CLOCK_X, CLOCK_Y + 30));
    }

    /** Im Zeitamt läuft die Uhr rückwärts. */
    private void clockHands(Graphics2D g, double t) {
        double minute = -t * 2.2;
        double hour = 1.9 - t * 0.18;
        hand(g, hour, 30, 7, OUTLINE);
        hand(g, minute, 46, 5, OUTLINE);
        g.setColor(hex("#E76F51"));
        g.fill(Draw.circle(CLOCK_X, CLOCK_Y, 7));
    }

    private static void hand(Graphics2D g, double angle, double length, double width, Color color) {
        Draw.stroke(g, new Line2D.Double(CLOCK_X, CLOCK_Y, CLOCK_X + Math.sin(angle) * length,
                CLOCK_Y - Math.cos(angle) * length), color, width);
    }

    // ------------------------------------------------------------------ Möbel

    private void chairs(Graphics2D g) {
        Draw.fillOutlined(g, Draw.roundRect(280, 1420, 500, 18, 8), hex("#8D99AE"), OUTLINE, 4);
        for (double x : new double[] {350, 710}) {
            Draw.tube(g, new Line2D.Double(x, 1438, x - 20, 1500), 12, hex("#8D99AE"), OUTLINE, 4);
            Draw.tube(g, new Line2D.Double(x, 1438, x + 20, 1500), 12, hex("#8D99AE"), OUTLINE, 4);
        }
        for (int i = 0; i < 4; i++) {
            double x = 296 + i * 120;
            Draw.fillOutlined(g, Draw.roundRect(x + 6, 1250, 96, 120, 30), hex("#E76F51"), OUTLINE, 4);
            Draw.fillOutlined(g, Draw.roundRect(x, 1366, 108, 40, 18), hex("#F08A6C"), OUTLINE, 4);
            g.setColor(alpha(Color.WHITE, 0.3));
            g.fill(Draw.roundRect(x + 20, 1264, 16, 70, 8));
        }
    }

    private void stanchions(Graphics2D g) {
        double[] posts = {960, 1120};
        QuadCurve2D rope = new QuadCurve2D.Double(posts[0], 1452, (posts[0] + posts[1]) / 2, 1500, posts[1], 1452);
        Draw.stroke(g, rope, OUTLINE, 18);
        Draw.stroke(g, rope, hex("#C0392B"), 10);
        for (double x : posts) {
            Draw.fillOutlined(g, Draw.ellipse(x, 1612, 70, 18), hex("#C9A227"), OUTLINE, 4);
            Draw.tube(g, new Line2D.Double(x, 1450, x, 1606), 12, hex("#E9C46A"), OUTLINE, 4);
            Draw.fillOutlined(g, Draw.circle(x, 1446, 12), hex("#E9C46A"), OUTLINE, 4);
        }
    }

    private void plant(Graphics2D g) {
        double cx = 1500;
        double[][] leaves = {{-70, -180, -20}, {60, -200, 25}, {-10, -240, 3}, {100, -120, 50},
                {-110, -110, -55}, {30, -150, 12}};
        for (int i = 0; i < leaves.length; i++) {
            double[] leaf = leaves[i];
            Path2D shape = new Path2D.Double();
            shape.moveTo(cx, 1380);
            shape.quadTo(cx + leaf[0] * 0.3 - 30, 1380 + leaf[1] * 0.6, cx + leaf[0], 1380 + leaf[1]);
            shape.quadTo(cx + leaf[0] * 0.3 + 30, 1380 + leaf[1] * 0.5, cx, 1380);
            shape.closePath();
            Color color = i == 3 ? hex("#B08D57") : hex("#6A994E");
            Draw.fillOutlined(g, shape, color, OUTLINE, 4);
        }
        Path2D pot = Draw.polyline(cx - 62, 1376, cx + 62, 1376, cx + 46, 1500, cx - 46, 1500);
        pot.closePath();
        Draw.fillOutlined(g, pot, hex("#B5838D"), OUTLINE, OW);
        Draw.fillOutlined(g, Draw.roundRect(cx - 70, 1366, 140, 26, 10), hex("#C9A0A8"), OUTLINE, 4);
    }

    private void ticketMachine(Graphics2D g) {
        double x = 1180;
        g.setColor(alpha(OUTLINE, 0.85));
        g.fill(Draw.text(g, "Bitte Nummer", Fonts.extraBold(24), x + 70, 1012));
        g.fill(Draw.text(g, "ziehen", Fonts.extraBold(24), x + 70, 1042));
        Draw.fillOutlined(g, Draw.roundRect(x, 1060, 140, 300, 24), hex("#4A6FA5"), OUTLINE, OW);
        Draw.fillOutlined(g, Draw.roundRect(x + 20, 1086, 100, 70, 10), hex("#E0FBFC"), OUTLINE, 3);
        g.setColor(hex("#2E2A3A"));
        g.fill(Draw.text(g, "8 274 511", Fonts.black(18), x + 70, 1128));
        Draw.fillOutlined(g, Draw.circle(x + 70, 1196, 18), hex("#E63946"), OUTLINE, 4);
        Draw.fillOutlined(g, Draw.roundRect(x + 30, 1240, 80, 12, 6), hex("#1D2A44"), OUTLINE, 3);
        Path2D ticket = Draw.polyline(x + 44, 1246, x + 96, 1246, x + 100, 1300, x + 48, 1296);
        ticket.closePath();
        Draw.fillOutlined(g, ticket, hex("#FFFDF5"), OUTLINE, 3);
        Draw.fillOutlined(g, rect(x + 54, 1356, 32, 144), hex("#3A506B"), OUTLINE, 4);
        Draw.fillOutlined(g, Draw.roundRect(x + 20, 1488, 100, 16, 8), hex("#3A506B"), OUTLINE, 4);
    }
}
