package de.acf.render.qa;

import java.util.List;

/**
 * Ergebnis der automatischen Qualitätsprüfung.
 *
 * @param items einzelne Prüfpunkte in fester Reihenfolge
 */
public record QaReport(List<Item> items) {

    /** Ein Prüfpunkt mit Messwert. */
    public record Item(String name, boolean passed, String detail) {
    }

    public QaReport {
        items = List.copyOf(items);
    }

    public boolean passed() {
        return !items.isEmpty() && items.stream().allMatch(Item::passed);
    }

    /** Lesbare Zusammenfassung, eine Zeile je Prüfpunkt. */
    public String toText() {
        StringBuilder out = new StringBuilder();
        int width = items.stream().mapToInt(i -> i.name().length()).max().orElse(10);
        for (Item item : items) {
            out.append(item.passed() ? "[OK]     " : "[FEHLER] ")
                    .append(item.name()).append(" ".repeat(width - item.name().length() + 2))
                    .append(item.detail()).append('\n');
        }
        out.append('\n').append(passed() ? "Ergebnis: alle Prüfungen bestanden."
                : "Ergebnis: mindestens eine Prüfung ist fehlgeschlagen.").append('\n');
        return out.toString();
    }
}
