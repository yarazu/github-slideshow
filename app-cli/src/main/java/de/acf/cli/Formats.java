package de.acf.cli;

import de.acf.persistence.RunStatus;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Einheitliche Anzeige von Zeitpunkten, Dauern, Größen und Status in der Kommandozeile. */
final class Formats {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private Formats() {
    }

    /** Zeitpunkt in der lokalen Zeitzone, z. B. "03.12.2026 11:00:05". */
    static String dateTime(Instant instant) {
        return instant == null ? "–" : DATE_TIME.format(instant);
    }

    /** Dauer, z. B. "12,3 s" oder "2 min 05 s". */
    static String duration(Long millis) {
        if (millis == null) {
            return "–";
        }
        if (millis < 60_000) {
            return String.format(Locale.GERMANY, "%.1f s", millis / 1000.0);
        }
        long seconds = Math.round(millis / 1000.0);
        return String.format(Locale.ROOT, "%d min %02d s", seconds / 60, seconds % 60);
    }

    static String seconds(double seconds) {
        return String.format(Locale.GERMANY, "%.1f s", seconds);
    }

    static String megabytes(long bytes) {
        return String.format(Locale.GERMANY, "%.1f MB", bytes / 1_000_000.0);
    }

    /** Status; ein Lauf, der noch „läuft“, kann auch abgestürzt sein (Programm beendet ohne Abschluss). */
    static String status(RunStatus status) {
        return status == RunStatus.RUNNING ? "läuft (oder unterbrochen)" : status.label();
    }

    /** Kürzt auf {@code max} Zeichen (mit „…“). */
    static String shorten(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() > max ? text.substring(0, max - 1) + "…" : text;
    }
}
