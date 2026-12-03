package de.acf.ai.cost;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import de.acf.ai.TokenUsage;
import de.acf.core.json.JsonFormatException;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Konfigurierbare Preistabelle (JSON, Standard {@code config/preise.json}). Preise sind
 * nicht im Code hinterlegt; jede Tabelle nennt ihre Quelle und das Abrufdatum.
 *
 * @param currency  Währung, z. B. "USD"
 * @param source    Quelle der Preise (URL)
 * @param retrieved Abrufdatum (ISO, z. B. "2026-12-03")
 * @param comment   freier Hinweis (optional)
 * @param providers Preise je Anbieter und Modell-ID
 */
public record PriceTable(String currency, String source, String retrieved, String comment,
                         Map<String, Map<String, ModelPrice>> providers) {

    public static final Path DEFAULT_FILE = Path.of("config", "preise.json");

    /**
     * Preise eines Modells in {@link #currency()} je Million Tokens.
     *
     * @param inputPerMTok      Eingabe
     * @param outputPerMTok     Ausgabe
     * @param cacheWritePerMTok Schreiben in den Prompt-Cache (5 Minuten)
     * @param cacheReadPerMTok  Lesen aus dem Prompt-Cache
     * @param note              Hinweis, z. B. Preisstufen (optional)
     */
    public record ModelPrice(Double inputPerMTok, Double outputPerMTok, Double cacheWritePerMTok,
                             Double cacheReadPerMTok, String note) {

        boolean valid() {
            return valid(inputPerMTok) && valid(outputPerMTok) && valid(cacheWritePerMTok) && valid(cacheReadPerMTok);
        }

        private static boolean valid(Double value) {
            return value != null && value >= 0 && !value.isNaN() && !value.isInfinite();
        }
    }

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public PriceTable {
        providers = providers == null ? Map.of() : Map.copyOf(providers);
    }

    public static PriceTable read(Path file) {
        PriceTable table;
        try {
            table = MAPPER.readValue(file.toFile(), PriceTable.class);
        } catch (NoSuchFileException | java.io.FileNotFoundException e) {
            throw new JsonFormatException("Preistabelle nicht gefunden: " + file);
        } catch (IOException e) {
            throw new JsonFormatException("Preistabelle " + file + " ist ungültig: " + e.getMessage(), e);
        }
        List<String> errors = table.validate();
        if (!errors.isEmpty()) {
            throw new JsonFormatException("Preistabelle " + file + " ist ungültig:\n - " + String.join("\n - ", errors));
        }
        return table;
    }

    List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (currency == null || currency.isBlank()) {
            errors.add("Feld 'currency' fehlt.");
        }
        if (source == null || source.isBlank()) {
            errors.add("Feld 'source' (Quelle der Preise) fehlt.");
        }
        if (providers.isEmpty()) {
            errors.add("Feld 'providers' fehlt oder ist leer.");
        }
        if (retrieved == null || retrieved.isBlank()) {
            errors.add("Feld 'retrieved' (Abrufdatum) fehlt.");
        }
        providers.forEach((provider, models) -> models.forEach((model, price) -> {
            if (price == null || !price.valid()) {
                errors.add(provider + "/" + model + ": inputPerMTok, outputPerMTok, cacheWritePerMTok und "
                        + "cacheReadPerMTok müssen angegeben und >= 0 sein.");
            }
        }));
        return errors;
    }

    public Optional<ModelPrice> price(String provider, String model) {
        return Optional.ofNullable(providers.getOrDefault(provider, Map.of()).get(model));
    }

    /** Kosten eines Aufrufs; leer, wenn das Modell nicht in der Tabelle steht. */
    public Optional<Double> cost(TokenUsage usage) {
        return price(usage.provider(), usage.model()).map(p ->
                (usage.inputTokens() * p.inputPerMTok()
                        + usage.outputTokens() * p.outputPerMTok()
                        + usage.cacheWriteTokens() * p.cacheWritePerMTok()
                        + usage.cacheReadTokens() * p.cacheReadPerMTok()) / 1_000_000.0);
    }
}
