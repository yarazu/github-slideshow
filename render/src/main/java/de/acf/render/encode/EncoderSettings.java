package de.acf.render.encode;

/**
 * Einstellungen für den Export (Standard: 1080x1920, 30 fps, H.264 + AAC).
 *
 * @param width   Bildbreite
 * @param height  Bildhöhe
 * @param fps     Bilder pro Sekunde
 * @param crf     Qualität für x264 (kleiner = besser, 18–23 üblich)
 * @param preset  x264-Geschwindigkeitsstufe (z. B. "medium", "fast")
 * @param title   Titel in den Metadaten
 * @param comment Kommentar in den Metadaten
 */
public record EncoderSettings(int width, int height, int fps, int crf, String preset, String title, String comment) {

    public static final int DEFAULT_CRF = 20;
    public static final String DEFAULT_PRESET = "medium";

    public EncoderSettings {
        if (width <= 0 || height <= 0 || width % 2 != 0 || height % 2 != 0) {
            throw new IllegalArgumentException("Bildgröße muss positiv und gerade sein: " + width + "x" + height);
        }
        if (fps <= 0) {
            throw new IllegalArgumentException("Bildrate muss positiv sein: " + fps);
        }
        if (crf < 0 || crf > 51) {
            throw new IllegalArgumentException("CRF muss zwischen 0 und 51 liegen: " + crf);
        }
        if (!preset.matches("ultrafast|superfast|veryfast|faster|fast|medium|slow|slower|veryslow")) {
            throw new IllegalArgumentException("Unbekannte x264-Voreinstellung: " + preset);
        }
    }
}
