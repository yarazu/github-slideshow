package de.acf.render.subtitle;

import de.acf.animation.draw.Draw;
import de.acf.animation.draw.Fonts;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * Gestaltung und sicherer Bereich der eingebrannten Untertitel im Referenzbild 1080x1920.
 * Der sichere Bereich hält Abstand zu den Bedienelementen von Kurzvideo-Plattformen
 * (unten ca. 25 % und seitlich ca. 14 % des Bildes werden nicht genutzt).
 */
public final class SubtitleStyle {

    /** Linker Rand des sicheren Bereichs. */
    public static final double SAFE_LEFT = 150;
    /** Rechter Rand des sicheren Bereichs. */
    public static final double SAFE_RIGHT = 930;
    /** Oberer Rand des sicheren Bereichs. */
    public static final double SAFE_TOP = 200;
    /** Unterer Rand des sicheren Bereichs. */
    public static final double SAFE_BOTTOM = 1440;
    /** Maximale Zeilen pro Eintrag. */
    public static final int MAX_LINES = 2;

    static final double FONT_SIZE = 62;
    static final double LINE_HEIGHT = 76;
    static final double OUTLINE = 14;
    /** Abstand der letzten Grundlinie über dem unteren Rand des sicheren Bereichs. */
    static final double BOTTOM_MARGIN = 30;
    static final Color OUTLINE_COLOR = Draw.hex("#1E1B2E");

    private SubtitleStyle() {
    }

    static Font font() {
        return Fonts.black(FONT_SIZE);
    }

    static double maxTextWidth() {
        return SAFE_RIGHT - SAFE_LEFT - OUTLINE;
    }

    /** Zeichenfläche mit denselben Qualitätseinstellungen wie beim Rendern, nur zum Messen von Text. */
    static Graphics2D measuringGraphics() {
        Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
        Draw.quality(g);
        return g;
    }
}
