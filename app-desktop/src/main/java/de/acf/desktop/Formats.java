package de.acf.desktop;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Einheitliche Anzeige von Zahlen, Zeitpunkten und Dauern (deutsch). */
final class Formats {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    private Formats() {
    }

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

    static String integer(long value) {
        return String.format(Locale.GERMANY, "%,d", value);
    }

    /** Betrag mit Währung, z. B. "0,1234 USD" (vier Nachkommastellen unter 1). */
    static String money(double amount, String currency) {
        return String.format(Locale.GERMANY, amount < 1 ? "%.4f %s" : "%.2f %s", amount, currency);
    }

    static String shorten(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() > max ? text.substring(0, max - 1) + "…" : text;
    }
}
