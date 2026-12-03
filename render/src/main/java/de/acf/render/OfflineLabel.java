package de.acf.render;

import de.acf.animation.draw.Draw;
import de.acf.animation.draw.Fonts;
import de.acf.core.timeline.Staging;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Shape;

/**
 * Dauerhaft sichtbarer Hinweis oben im Bild zur Herkunft des Videos, z. B. dass es ohne
 * KI-Anbieter erzeugt wurde ({@link #TEXT}) oder dass das Skript von einer KI stammt.
 */
final class OfflineLabel {

    static final String TEXT = "Lokaler Test ohne KI-Anbieter";

    private static final Font FONT = Fonts.extraBold(30);
    private static final double CENTER_Y = 118;

    private OfflineLabel() {
    }

    static void draw(Graphics2D g, String label) {
        Shape text = Draw.text(g, label, FONT, Staging.FRAME_WIDTH / 2, CENTER_Y + 11);
        double width = text.getBounds2D().getWidth() + 56;
        g.setColor(new Color(20, 18, 32, 150));
        g.fill(Draw.roundRect(Staging.FRAME_WIDTH / 2 - width / 2, CENTER_Y - 27, width, 54, 54));
        g.setColor(new Color(255, 255, 255, 235));
        g.fill(text);
    }
}
