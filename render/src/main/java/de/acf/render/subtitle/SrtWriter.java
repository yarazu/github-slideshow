package de.acf.render.subtitle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Schreibt Untertitel im SubRip-Format (SRT, UTF-8, Zeitformat HH:MM:SS,mmm). */
public final class SrtWriter {

    private SrtWriter() {
    }

    public static String format(List<SubtitleCue> cues) {
        StringBuilder out = new StringBuilder();
        for (SubtitleCue cue : cues) {
            out.append(cue.index()).append('\n')
                    .append(timestamp(cue.start())).append(" --> ").append(timestamp(cue.end())).append('\n')
                    .append(cue.text()).append("\n\n");
        }
        return out.toString();
    }

    public static void write(Path file, List<SubtitleCue> cues) {
        try {
            Files.writeString(file, format(cues), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Untertiteldatei konnte nicht geschrieben werden: " + file, e);
        }
    }

    static String timestamp(double seconds) {
        long millis = Math.round(seconds * 1000);
        long h = millis / 3_600_000;
        long m = millis / 60_000 % 60;
        long s = millis / 1000 % 60;
        long ms = millis % 1000;
        return String.format(Locale.ROOT, "%02d:%02d:%02d,%03d", h, m, s, ms);
    }
}
