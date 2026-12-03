package de.acf.animation.draw;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.Ellipse2D;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/** Kleine Zeichenhilfen für den Cartoon-Stil (gefüllte Formen mit dunkler Kontur). */
public final class Draw {

    private Draw() {
    }

    /** Hohe Qualität für Kanten, Text und Farben. */
    public static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
    }

    public static Stroke round(double width) {
        return new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    /** Füllt eine Form und zeichnet ihre Kontur. */
    public static void fillOutlined(Graphics2D g, Shape shape, Paint fill, Color outline, double outlineWidth) {
        g.setPaint(fill);
        g.fill(shape);
        if (outlineWidth > 0) {
            g.setColor(outline);
            g.setStroke(round(outlineWidth));
            g.draw(shape);
        }
    }

    /** Zeichnet einen Pfad als Röhre (z. B. Arm, Bein) mit Kontur. */
    public static void tube(Graphics2D g, Shape path, double width, Color fill, Color outline, double outlineWidth) {
        if (outlineWidth > 0) {
            g.setColor(outline);
            g.setStroke(round(width + 2 * outlineWidth));
            g.draw(path);
        }
        g.setColor(fill);
        g.setStroke(round(width));
        g.draw(path);
    }

    public static void stroke(Graphics2D g, Shape shape, Color color, double width) {
        g.setColor(color);
        g.setStroke(round(width));
        g.draw(shape);
    }

    public static Ellipse2D ellipse(double centerX, double centerY, double width, double height) {
        return new Ellipse2D.Double(centerX - width / 2, centerY - height / 2, width, height);
    }

    public static Ellipse2D circle(double centerX, double centerY, double radius) {
        return ellipse(centerX, centerY, 2 * radius, 2 * radius);
    }

    public static Rectangle2D rect(double x, double y, double width, double height) {
        return new Rectangle2D.Double(x, y, width, height);
    }

    /**
     * Umriss eines Textes als Form, horizontal zentriert um {@code centerX}.
     *
     * @param baseline y-Koordinate der Grundlinie
     */
    public static Shape text(Graphics2D g, String text, Font font, double centerX, double baseline) {
        GlyphVector glyphs = font.createGlyphVector(g.getFontRenderContext(), text);
        Shape outline = glyphs.getOutline();
        double width = glyphs.getLogicalBounds().getWidth();
        return AffineTransform.getTranslateInstance(centerX - width / 2, baseline).createTransformedShape(outline);
    }

    /** Breite eines Textes in der gegebenen Schrift. */
    public static double textWidth(Graphics2D g, String text, Font font) {
        return font.createGlyphVector(g.getFontRenderContext(), text).getLogicalBounds().getWidth();
    }

    public static RoundRectangle2D roundRect(double x, double y, double width, double height, double arc) {
        return new RoundRectangle2D.Double(x, y, width, height, arc, arc);
    }

    public static Path2D polyline(double... xy) {
        Path2D.Double path = new Path2D.Double();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            path.lineTo(xy[i], xy[i + 1]);
        }
        return path;
    }

    /** Liest eine Farbe im Format #RRGGBB. */
    public static Color hex(String hex) {
        if (hex == null || !hex.matches("#[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException("Ungültige Farbe: " + hex);
        }
        return new Color(Integer.parseInt(hex.substring(1), 16));
    }

    public static Color alpha(Color color, double alpha) {
        int a = (int) Math.round(Math.max(0, Math.min(1, alpha)) * 255);
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), a);
    }

    /** Mischt zwei Farben: t = 0 ergibt a, t = 1 ergibt b. */
    public static Color mix(Color a, Color b, double t) {
        double u = Math.max(0, Math.min(1, t));
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * u),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * u),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * u),
                (int) Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * u));
    }
}
