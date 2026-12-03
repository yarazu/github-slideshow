package de.acf.render.subtitle;

import de.acf.animation.draw.Draw;
import de.acf.animation.easing.Easing;
import de.acf.core.timeline.Staging;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Brennt die Untertitel ins Bild: große, kontrastreiche Schrift mit dunkler Kontur in der Farbe
 * der sprechenden Figur, mittig im sicheren Bereich, mit kurzem Einblenden. Threadsicher.
 */
public final class SubtitleRenderer {

    private static final double POP_DURATION = 0.16;

    private final SubtitleTrack track;
    private final Font font = SubtitleStyle.font();

    public SubtitleRenderer(SubtitleTrack track) {
        this.track = track;
    }

    /** Zeichnet den Eintrag zum Zeitpunkt {@code t} (Referenzraum 1080x1920). */
    public void draw(Graphics2D g, double t) {
        SubtitleCue cue = track.cueAt(t);
        if (cue == null) {
            return;
        }
        List<Shape> lines = layout(g, cue);
        Rectangle2D bounds = bounds(lines);
        double age = t - cue.start();
        double pop = Easing.EASE_OUT_BACK.apply(Math.min(1, age / POP_DURATION));
        double scale = 0.82 + 0.18 * pop;
        double alpha = Math.min(1, age / 0.06);
        Graphics2D s = (Graphics2D) g.create();
        try {
            s.translate(bounds.getCenterX(), bounds.getCenterY());
            s.scale(scale, scale);
            s.translate(-bounds.getCenterX(), -bounds.getCenterY());
            for (Shape line : lines) {
                Shape shadow = AffineTransform.getTranslateInstance(0, 7).createTransformedShape(line);
                Draw.stroke(s, shadow, Draw.alpha(Color.BLACK, 0.35 * alpha), SubtitleStyle.OUTLINE);
            }
            for (Shape line : lines) {
                Draw.stroke(s, line, Draw.alpha(SubtitleStyle.OUTLINE_COLOR, alpha), SubtitleStyle.OUTLINE);
            }
            s.setColor(Draw.alpha(cue.color(), alpha));
            for (Shape line : lines) {
                s.fill(line);
            }
        } finally {
            s.dispose();
        }
    }

    /** Umrisse der Zeilen an ihrer endgültigen Position (für Zeichnen und Tests). */
    List<Shape> layout(Graphics2D g, SubtitleCue cue) {
        List<Shape> shapes = new ArrayList<>();
        int count = cue.lines().size();
        double lastBaseline = SubtitleStyle.SAFE_BOTTOM - SubtitleStyle.BOTTOM_MARGIN
                - font.getSize2D() * 0.25;
        for (int i = 0; i < count; i++) {
            double baseline = lastBaseline - (count - 1 - i) * SubtitleStyle.LINE_HEIGHT;
            shapes.add(Draw.text(g, cue.lines().get(i), font, Staging.FRAME_WIDTH / 2, baseline));
        }
        return shapes;
    }

    static Rectangle2D bounds(List<Shape> shapes) {
        Rectangle2D bounds = null;
        for (Shape shape : shapes) {
            Rectangle2D b = shape.getBounds2D();
            bounds = bounds == null ? b : bounds.createUnion(b);
        }
        return bounds == null ? new Rectangle2D.Double() : bounds;
    }

    public SubtitleTrack track() {
        return track;
    }
}
