package de.acf.animation.rig;

import de.acf.animation.draw.Draw;
import de.acf.core.character.AgeGroup;
import de.acf.core.character.BodyType;
import de.acf.core.character.CharacterPreset;

import java.awt.Color;

/**
 * Maße und Farben einer menschlichen Figur, berechnet aus Körperform, Altersdarstellung und
 * den Grundfarben des Presets. Alle Längen im Rig-Raum (Pixel bei Größe 1.0, y nach unten).
 */
record HumanBuild(
        double hipHeight, double hipSpread, double thigh, double shin, double legWidth,
        double neckBase, double shoulderX, double shoulderY, double upperArm, double forearm,
        double armWidth, double handRadius, double torsoWidth, double torsoHeight, double belly,
        double headScale, double hunch, double shoeScale,
        Colors colors) {

    /** Kopfmitte über dem Halsansatz bei Kopfgröße 1. */
    static final double HEAD_CENTER = 167;

    /** Abgeleitete Farben. */
    record Colors(Color outline, Color skin, Color skinShade, Color hair, Color hairShade, Color top,
                  Color topShade, Color topAccent, Color bottom, Color bottomShade, Color shoes, Color shoeSole,
                  Color eyeWhite, Color pupil, Color mouth, Color tongue, Color teeth, Color blush) {
    }

    static HumanBuild of(CharacterPreset preset) {
        return of(preset, 1);
    }

    static HumanBuild of(CharacterPreset preset, double shading) {
        // Erwachsene, normale Statur (Maße der Figur Max aus Meilenstein 1)
        double hipHeight = 352;
        double hipSpread = 46;
        double thigh = 160;
        double shin = 152;
        double legWidth = 62;
        double neckBase = 300;
        double shoulderX = 104;
        double shoulderY = 262;
        double upperArm = 132;
        double forearm = 120;
        double armWidth = 44;
        double hand = 29;
        double torsoW = 1;
        double torsoH = 1;
        double belly = 0;
        double head = 1;
        double hunch = 0;
        double shoe = 1;

        BodyType body = preset.body();
        if (body == BodyType.SLIM) {
            torsoW = 0.86;
            legWidth *= 0.84;
            armWidth *= 0.84;
            shoulderX *= 0.9;
            hipSpread *= 0.86;
            hand *= 0.95;
        } else if (body == BodyType.STURDY) {
            torsoW = 1.22;
            belly = 0.75;
            legWidth *= 1.2;
            armWidth *= 1.2;
            shoulderX *= 1.15;
            hipSpread *= 1.18;
            hand *= 1.08;
        }

        AgeGroup age = preset.age();
        if (age == AgeGroup.CHILD) {
            double l = 0.68;
            double w = 0.84;
            thigh *= l;
            shin *= l;
            neckBase *= l;
            shoulderY *= l;
            upperArm *= l;
            forearm *= l;
            torsoH = l;
            torsoW *= w;
            legWidth *= w;
            armWidth *= w;
            shoulderX *= w;
            hipSpread *= w;
            hand *= 0.86;
            head = 0.9;
            shoe = 0.82;
        } else if (age == AgeGroup.SENIOR) {
            hunch = 4;
            shoulderY *= 0.97;
            belly = Math.max(belly, 0.25);
        }
        // Hüfte so hoch, dass die Schuhsohle genau auf dem Boden steht.
        hipHeight = thigh + shin + 10 + 30 * shoe;
        return new HumanBuild(hipHeight, hipSpread, thigh, shin, legWidth, neckBase, shoulderX, shoulderY,
                upperArm, forearm, armWidth, hand, torsoW, torsoH, belly, head, hunch, shoe, colors(preset, shading));
    }

    private static Colors colors(CharacterPreset preset, double shading) {
        Color skin = Draw.hex(preset.color("skin"));
        Color hair = Draw.hex(preset.color("hair"));
        Color top = Draw.hex(preset.color("top"));
        Color bottom = Draw.hex(preset.color("bottom"));
        Color shoes = Draw.hex(preset.color("shoes"));
        return new Colors(Draw.hex(preset.color("outline")), skin, shade(skin, shading, 0.93, 0.85, 0.80), hair,
                shade(hair, shading, 0.73, 0.71, 0.68), top, shade(top, shading, 0.8, 0.8, 0.82), accent(top),
                bottom, shade(bottom, shading, 0.72, 0.72, 0.72), shoes, shade(shoes, shading, 0.82, 0.83, 0.86),
                Color.WHITE,
                Draw.hex(preset.color("eyes")), new Color(0x6B1F2E), new Color(0xEE7A8A), Color.WHITE,
                new Color(0xFF8F8F));
    }

    /** Ringel-Farbe: hell auf dunklem Stoff, dunkel auf hellem. */
    private static Color accent(Color top) {
        double luminance = (0.2126 * top.getRed() + 0.7152 * top.getGreen() + 0.0722 * top.getBlue()) / 255;
        return luminance > 0.6 ? Draw.mix(top, new Color(0x2A2C3A), 0.45) : Draw.mix(top, Color.WHITE, 0.6);
    }

    /** Schattenfarbe; {@code strength} 0 = gleich der Grundfarbe (flach), 1 = normal, mehr = dunkler. */
    static Color shade(Color c, double strength, double r, double g, double b) {
        return multiply(c, 1 - (1 - r) * strength, 1 - (1 - g) * strength, 1 - (1 - b) * strength);
    }

    private static Color multiply(Color c, double r, double g, double b) {
        return new Color(clamp(c.getRed() * r), clamp(c.getGreen() * g), clamp(c.getBlue() * b));
    }

    private static int clamp(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }

    /** Abstand Fußsohle bis Gesichtsmitte. */
    double faceHeight() {
        return hipHeight + neckBase + HEAD_CENTER * headScale;
    }

    double legLength() {
        return thigh + shin;
    }
}
