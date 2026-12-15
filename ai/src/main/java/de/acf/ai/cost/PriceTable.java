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
     * Preise eines Modells in {@link #currency()}: je Million Tokens (Sprachmodelle,
     * tokenbasierte Sprachausgabe) oder je Million Zeichen (zeichenbasierte Sprachausgabe).
     *
     * @param inputPerMTok          Eingabe
     * @param outputPerMTok         Ausgabe
     * @param cacheWritePerMTok     Schreiben in den Prompt-Cache (5 Minuten; optional)
     * @param cacheReadPerMTok      Lesen aus dem Prompt-Cache (optional)
     * @param note                  Hinweis, z. B. Preisstufen (optional)
     * @param perMillionCharacters  Preis je Million gesprochener Zeichen (Sprachausgabe; optional)
     */
    public record ModelPrice(Double inputPerMTok, Double outputPerMTok, Double cacheWritePerMTok,
                             Double cacheReadPerMTok, String note, Double perMillionCharacters) {

        public ModelPrice(Double inputPerMTok, Double outputPerMTok, Double cacheWritePerMTok,
                          Double cacheReadPerMTok, String note) {
            this(inputPerMTok, outputPerMTok, cacheWritePerMTok, cacheReadPerMTok, note, null);
        }

        boolean valid() {
            if (perMillionCharacters != null) {
                return valid(perMillionCharacters) && inputPerMTok == null && outputPerMTok == null;
            }
            return valid(inputPerMTok) && valid(outputPerMTok) && optional(cacheWritePerMTok)
                    && optional(cacheReadPerMTok);
        }

        private static boolean optional(Double value) {
            return value == null || valid(value);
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
                errors.add(provider + "/" + model + ": entweder perMillionCharacters oder inputPerMTok und "
                        + "outputPerMTok (dazu optional cacheWritePerMTok, cacheReadPerMTok) angeben, alle >= 0.");
            }
        }));
        return errors;
    }

    public Optional<ModelPrice> price(String provider, String model) {
        return Optional.ofNullable(providers.getOrDefault(provider, Map.of()).get(model));
    }

    /** Kosten eines Aufrufs; leer, wenn das Modell nicht (tokenbasiert) in der Tabelle steht. */
    public Optional<Double> cost(TokenUsage usage) {
        return price(usage.provider(), usage.model()).filter(p -> p.inputPerMTok() != null).flatMap(p -> {
            if ((usage.cacheWriteTokens() > 0 && p.cacheWritePerMTok() == null)
                    || (usage.cacheReadTokens() > 0 && p.cacheReadPerMTok() == null)) {
                return Optional.empty();
            }
            return Optional.of((usage.inputTokens() * p.inputPerMTok()
                    + usage.outputTokens() * p.outputPerMTok()
                    + usage.cacheWriteTokens() * zero(p.cacheWritePerMTok())
                    + usage.cacheReadTokens() * zero(p.cacheReadPerMTok())) / 1_000_000.0);
        });
    }

    /**
     * Kosten einer Sprachausgabe: je Zeichen, wenn so bepreist, sonst nach Tokens; leer, wenn
     * das Modell nicht in der Tabelle steht oder Tokens fehlen.
     */
    public Optional<Double> speechCost(String provider, String model, long characters, Long inputTokens,
                                       Long outputTokens) {
        return price(provider, model).flatMap(p -> {
            if (p.perMillionCharacters() != null) {
                return Optional.of(characters * p.perMillionCharacters() / 1_000_000.0);
            }
            if (inputTokens == null || outputTokens == null) {
                return Optional.empty();
            }
            return Optional.of((inputTokens * p.inputPerMTok() + outputTokens * p.outputPerMTok()) / 1_000_000.0);
        });
    }

    private static double zero(Double value) {
        return value == null ? 0 : value;
    }
}
