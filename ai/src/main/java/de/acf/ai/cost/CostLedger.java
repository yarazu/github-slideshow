package de.acf.ai.cost;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import de.acf.ai.TextResponse;
import de.acf.ai.TokenUsage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Erfasst Token-Verbrauch und Kosten jedes KI-Aufrufs eines Laufs. Speichert keine Inhalte
 * (Prompts/Antworten), nur Zweck, Modell, Tokens, Dauer und Kosten.
 */
public final class CostLedger {

    /**
     * Ein Aufruf.
     *
     * @param purpose Zweck, z. B. "Story-Entwurf"
     * @param usage   gemeldeter Verbrauch
     * @param seconds Dauer
     * @param cost    Kosten in der Währung der Preistabelle, {@code null} wenn das Modell unbekannt ist
     */
    public record Entry(String purpose, TokenUsage usage, double seconds, Double cost) {
    }

    private final PriceTable prices;
    private final Consumer<Entry> onRecord;
    private final List<Entry> entries = new ArrayList<>();

    public CostLedger(PriceTable prices) {
        this(prices, entry -> { });
    }

    /** @param onRecord wird bei jedem verbuchten Aufruf sofort aufgerufen (z. B. Speichern in der Datenbank) */
    public CostLedger(PriceTable prices, Consumer<Entry> onRecord) {
        this.prices = prices;
        this.onRecord = onRecord;
    }

    public synchronized Entry record(String purpose, TextResponse response) {
        Entry entry = new Entry(purpose, response.usage(), response.seconds(),
                prices.cost(response.usage()).orElse(null));
        entries.add(entry);
        onRecord.accept(entry);
        return entry;
    }

    public synchronized List<Entry> entries() {
        return List.copyOf(entries);
    }

    public PriceTable prices() {
        return prices;
    }

    public synchronized long inputTokens() {
        return entries.stream().mapToLong(e -> e.usage().inputTokens() + e.usage().cacheWriteTokens()
                + e.usage().cacheReadTokens()).sum();
    }

    public synchronized long outputTokens() {
        return entries.stream().mapToLong(e -> e.usage().outputTokens()).sum();
    }

    /** Summe der bekannten Kosten. */
    public synchronized double totalCost() {
        return entries.stream().filter(e -> e.cost() != null).mapToDouble(Entry::cost).sum();
    }

    /** {@code true}, wenn für mindestens einen Aufruf kein Preis bekannt ist. */
    public synchronized boolean hasUnpricedEntries() {
        return entries.stream().anyMatch(e -> e.cost() == null);
    }

    public static String formatCost(double cost, String currency) {
        return String.format(Locale.ROOT, "%.4f %s", cost, currency);
    }

    /** Textform für Konsole und Datei. */
    public synchronized String toText() {
        StringBuilder out = new StringBuilder();
        out.append("KI-Aufrufe und Kosten\n");
        out.append("Preise: ").append(prices.source()).append(" (Stand ").append(prices.retrieved()).append(")\n");
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            out.append(String.format(Locale.ROOT, "  %d. %-28s %-18s %7d ein / %6d aus  %6.1f s  %s%n", i + 1,
                    e.purpose(), e.usage().model(), e.usage().inputTokens() + e.usage().cacheWriteTokens()
                            + e.usage().cacheReadTokens(), e.usage().outputTokens(), e.seconds(),
                    e.cost() == null ? "Preis unbekannt" : formatCost(e.cost(), prices.currency())));
        }
        out.append(String.format(Locale.ROOT, "  Summe: %d Aufrufe, %d Eingabe-Tokens, %d Ausgabe-Tokens, %s%s%n",
                entries.size(), inputTokens(), outputTokens(), formatCost(totalCost(), prices.currency()),
                hasUnpricedEntries() ? " (ohne Aufrufe mit unbekanntem Preis)" : ""));
        return out.toString();
    }

    /** Schreibt die Aufstellung als JSON (für spätere Auswertung, M3 übernimmt sie in die Datenbank). */
    public synchronized void writeJson(Path file) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("currency", prices.currency());
        root.put("priceSource", prices.source());
        root.put("priceRetrieved", prices.retrieved());
        root.put("totalCost", totalCost());
        root.put("inputTokens", inputTokens());
        root.put("outputTokens", outputTokens());
        root.put("calls", entries);
        ObjectMapper mapper = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();
        try {
            Files.writeString(file, mapper.writeValueAsString(root) + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Kostenaufstellung konnte nicht geschrieben werden: " + file, e);
        }
    }
}
