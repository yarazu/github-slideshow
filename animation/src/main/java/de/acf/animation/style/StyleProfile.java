package de.acf.animation.style;

import de.acf.animation.draw.Draw;
import de.acf.core.character.CharacterPreset;
import de.acf.core.story.AnimationStyle;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Stil-Konfiguration eines Videos: Linienstärke, Farbpalette und Schattierung. Gilt für Figuren
 * (beim Erzeugen der Rigs) und Hintergründe (Filter auf die vorberechnete Ebene).
 *
 * @param style        Stil laut Story
 * @param outlineScale Faktor für die Strichstärke der Figuren
 * @param outline      feste Konturfarbe oder {@code null} (Farbe der Figur)
 * @param shading      Stärke der Schattierung: 0 = flach, 1 = normal, &gt; 1 = kräftiger Kontrast
 * @param saturation   Faktor für die Farbsättigung
 * @param brightness   Aufhellung (0 = keine, 0.15 = deutlich heller, pastellig)
 * @param contrast     Kontrastfaktor um die mittlere Helligkeit
 * @param posterize    Anzahl Helligkeitsstufen der Hintergründe (0 = stufenlos)
 * @param halftone     Rasterpunkte in dunklen Bereichen der Hintergründe (Comic)
 */
public record StyleProfile(AnimationStyle style, double outlineScale, Color outline, double shading,
                           double saturation, double brightness, double contrast, int posterize,
                           boolean halftone) {

    public static final StyleProfile MODERN = new StyleProfile(AnimationStyle.MODERN, 1, null, 1, 1, 0, 1, 0,
            false);
    public static final StyleProfile MINIMALIST = new StyleProfile(AnimationStyle.MINIMALIST, 0.45, null, 0,
            0.55, 0.14, 0.9, 0, false);
    public static final StyleProfile COMIC = new StyleProfile(AnimationStyle.COMIC, 1.7, new Color(0x111111), 1.6,
            1.3, 0, 1.18, 6, true);

    public static StyleProfile of(AnimationStyle style) {
        return switch (style == null ? AnimationStyle.MODERN : style) {
            case MODERN -> MODERN;
            case MINIMALIST -> MINIMALIST;
            case COMIC -> COMIC;
        };
    }

    public boolean identity() {
        return this.equals(MODERN);
    }

    /** Farbe nach der Palette des Stils. */
    public Color color(Color c) {
        if (identity()) {
            return c;
        }
        float[] hsb = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
        float s = (float) Math.min(1, hsb[1] * saturation);
        double b = hsb[2];
        b = 0.5 + (b - 0.5) * contrast;
        b = b + (1 - b) * brightness;
        if (posterize > 1) {
            b = Math.round(b * posterize) / (double) posterize;
        }
        Color result = Color.getHSBColor(hsb[0], s, (float) Math.max(0, Math.min(1, b)));
        return new Color(result.getRed(), result.getGreen(), result.getBlue(), c.getAlpha());
    }

    /** Figur mit Palette, Konturfarbe und Strichstärke des Stils (Schattierung setzt das Rig um). */
    public CharacterPreset apply(CharacterPreset preset) {
        if (identity()) {
            return preset;
        }
        Map<String, String> colors = new LinkedHashMap<>();
        preset.colors().forEach((key, hex) -> colors.put(key, hex(color(Draw.hex(hex)))));
        if (preset.human()) {
            for (String key : CharacterPreset.DEFAULT_COLORS.keySet()) {
                colors.putIfAbsent(key, hex(color(Draw.hex(preset.color(key)))));
            }
        }
        if (outline != null) {
            colors.put("outline", hex(outline));
        }
        return new CharacterPreset(preset.formatVersion(), preset.presetVersion(), preset.id(), preset.name(),
                preset.rig(), preset.description(), preset.personality(), preset.voice(), preset.subtitleColor(),
                preset.scale(), preset.outlineWidth() * outlineScale, preset.body(), preset.age(), preset.hairStyle(),
                preset.top(), preset.bottom(), colors);
    }

    /** Wendet Palette, Stufen und Raster auf eine vorberechnete Hintergrundebene an (in place). */
    public void filter(BufferedImage image) {
        if (identity()) {
            return;
        }
        int w = image.getWidth();
        int h = image.getHeight();
        int[] row = new int[w];
        UnaryOperator<Integer> map = rgb -> color(new Color(rgb, true)).getRGB();
        Map<Integer, Integer> cache = new java.util.HashMap<>();
        for (int y = 0; y < h; y++) {
            image.getRGB(0, y, w, 1, row, 0, w);
            for (int x = 0; x < w; x++) {
                int rgb = row[x];
                int mapped = cache.computeIfAbsent(rgb, map::apply);
                if (halftone) {
                    double lum = luminance(mapped);
                    // Rasterpunkte (Abstand 9 px) in dunkleren Bereichen
                    if (lum < 0.55 && ((x / 9 + y / 9) % 2 == 0) && Math.hypot(x % 9 - 4, y % 9 - 4) < 2.2) {
                        mapped = darker(mapped, 0.78);
                    }
                }
                row[x] = mapped;
            }
            image.setRGB(0, y, w, 1, row, 0, w);
        }
    }

    private static double luminance(int rgb) {
        return (0.2126 * ((rgb >> 16) & 255) + 0.7152 * ((rgb >> 8) & 255) + 0.0722 * (rgb & 255)) / 255;
    }

    private static int darker(int rgb, double f) {
        int r = (int) (((rgb >> 16) & 255) * f);
        int g = (int) (((rgb >> 8) & 255) * f);
        int b = (int) ((rgb & 255) * f);
        return (rgb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static String hex(Color c) {
        return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }
}
