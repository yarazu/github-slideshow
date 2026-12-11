package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.animation.motion.CharacterAnimator;
import de.acf.core.timeline.Staging;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;

/**
 * Hocker, auf dem eine Figur sitzt. Er steht die ganze Szene über an der Stelle, an der sich
 * die Figur hinsetzt (kein Auftauchen mitten in der Szene).
 */
final class Stool {

    private static final Color SEAT = Draw.hex("#B5651D");
    private static final Color SEAT_SHADE = Draw.hex("#8A4A12");
    private static final Color OUTLINE = Draw.hex("#3B2F4A");

    private Stool() {
    }

    static void drawFor(Graphics2D g, CharacterAnimator character) {
        double height = character.rig().seatHeight();
        double width = character.rig().seatWidth();
        if (height <= 0) {
            return;
        }
        for (double x : character.movement().seats()) {
            draw(g, x, Staging.GROUND_Y, height, width);
        }
    }

    static void draw(Graphics2D g, double x, double groundY, double height, double width) {
        double top = groundY - height;
        double legW = Math.max(14, width * 0.09);
        g.setColor(new Color(0, 0, 0, 50));
        g.fill(Draw.ellipse(x, groundY - 2, width * 1.1, 26));
        for (int side = -1; side <= 1; side += 2) {
            Shape leg = Draw.roundRect(x + side * (width / 2 - legW * 1.4) - legW / 2, top + 20, legW,
                    height - 20, 8);
            Draw.fillOutlined(g, leg, SEAT_SHADE, OUTLINE, 5);
        }
        Draw.fillOutlined(g, Draw.roundRect(x - width * 0.42, top + height * 0.55, width * 0.84, 14, 8), SEAT_SHADE,
                OUTLINE, 4);
        Draw.fillOutlined(g, Draw.roundRect(x - width / 2, top, width, 34, 16), SEAT, OUTLINE, 5);
    }
}
