package de.acf.render.subtitle;

import java.awt.Color;
import java.util.List;

/**
 * Ein Untertitel-Eintrag: höchstens zwei Zeilen, angezeigt von {@code start} bis {@code end}.
 *
 * @param index   laufende Nummer ab 1 (wie in der SRT-Datei)
 * @param start   Beginn in Sekunden ab Videostart
 * @param end     Ende in Sekunden ab Videostart
 * @param lines   Textzeilen (umbrochen für die Bildbreite)
 * @param speaker Kennung der sprechenden Figur
 * @param color   Schriftfarbe der Figur
 */
public record SubtitleCue(int index, double start, double end, List<String> lines, String speaker, Color color) {

    public SubtitleCue {
        lines = List.copyOf(lines);
    }

    public String text() {
        return String.join("\n", lines);
    }
}
