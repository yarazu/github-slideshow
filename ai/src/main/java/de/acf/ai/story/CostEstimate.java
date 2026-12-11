package de.acf.ai.story;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.json.JsonMapper;
import de.acf.ai.TokenUsage;
import de.acf.ai.cost.PriceTable;

import java.util.List;
import java.util.Optional;

/**
 * Schätzt vor dem Start, was die Story-Erzeugung mit {@link StoryGenerator} kostet – ohne Aufruf
 * beim Anbieter. Zwei Werte:
 * <ul>
 *   <li><b>ohne Korrektur</b>: ein einziger Aufruf (Entwurf passt sofort). Eingabe = System-Prompt +
 *       JSON-Schema + Anfrage, gemessen in Zeichen; Ausgabe = Story-JSON für die Ziellänge plus die
 *       gleiche Menge für das Denken des Modells (Annahme – die echte Menge entscheidet das Modell).</li>
 *   <li><b>höchstens</b>: harte Obergrenze. Höchstens {@value #MAX_CALLS} Aufrufe (Entwurf und
 *       {@value StoryGenerator#MAX_LENGTH_ROUNDS} Korrekturrunden, jeweils mit einer Wiederholung bei
 *       ungültiger Antwort), jeder mit höchstens {@value StoryGenerator#MAX_TOKENS} Ausgabe-Tokens
 *       (Denken eingeschlossen); die Eingabe wächst um die mitgeschickten früheren Antworten.</li>
 * </ul>
 * Tokens werden aus Zeichen geschätzt ({@value #CHARS_PER_TOKEN} Zeichen je Token, eher vorsichtig
 * für deutschen Text und JSON). Genaue Zahlen liefert erst der Aufruf selbst; sie stehen danach im
 * Kostenprotokoll.
 */
public final class CostEstimate {

    /** Angenommene Zeichen je Token für deutsche Prosa und JSON (vorsichtig, eher zu viele Tokens). */
    public static final double CHARS_PER_TOKEN = 3.0;
    /**
     * Zeichen Story-JSON je gesprochenem Wort, gemessen an samples/story-zukunft.json
     * (5867 Zeichen, 183 Wörter).
     */
    public static final double JSON_CHARS_PER_WORD = 32.0;
    /** Entwurf + Wiederholung, je Korrekturrunde Anfrage + Wiederholung, dazu einmal neue Figuren gestalten. */
    public static final int MAX_CALLS = 2 + 2 * StoryGenerator.MAX_LENGTH_ROUNDS + 1;
    /** Obergrenze der Eingabe beim Gestalten neuer Figuren (Systemtext, Schema, Wünsche). */
    static final long DESIGN_INPUT_TOKENS = 3_000;

    /**
     * Ergebnis der Schätzung.
     *
     * @param typicalCost Kosten ohne Korrektur; leer, wenn das Modell nicht in der Preistabelle steht
     * @param maxCost     Obergrenze; leer, wenn das Modell nicht in der Preistabelle steht
     */
    public record Estimate(String model, String currency, long typicalInputTokens, long typicalOutputTokens,
                           Optional<Double> typicalCost, int maxCalls, long maxInputTokens, long maxOutputTokens,
                           Optional<Double> maxCost) {
    }

    private CostEstimate() {
    }

    public static Estimate estimate(PriceTable prices, String provider, String model, StoryCatalog catalog,
                                    StoryGenerator.Request request) {
        long system = tokens(StoryPrompts.system(catalog, true).length() + schemaLength(catalog));
        long prompt = tokens(StoryPrompts.draft(request.topic(), request.genre(), request.target(),
                request.avoidTopics()).length());
        long story = tokens((long) Math.ceil(request.target().initialWords() * JSON_CHARS_PER_WORD));

        long typicalInput = system + prompt;
        long typicalOutput = 2 * story;

        long cap = StoryGenerator.MAX_TOKENS;
        // Entwurf: I; Wiederholung: I + frühere Antwort; je Runde: I + Story (≤ cap),
        // Wiederholung: I + Story + frühere Antwort.
        // Dazu ein Aufruf für neue Figuren (nur wenn die Story welche verlangt).
        long storyCalls = MAX_CALLS - 1;
        long maxInput = storyCalls * typicalInput + cap + StoryGenerator.MAX_LENGTH_ROUNDS * 3 * cap
                + DESIGN_INPUT_TOKENS;
        long maxOutput = storyCalls * cap + CharacterDirector.MAX_TOKENS;

        Optional<Double> typicalCost = prices.cost(new TokenUsage(provider, model, typicalInput, typicalOutput, 0, 0));
        Optional<Double> maxCost = prices.cost(new TokenUsage(provider, model, maxInput, maxOutput, 0, 0));
        return new Estimate(model, prices.currency(), typicalInput, typicalOutput, typicalCost, MAX_CALLS, maxInput,
                maxOutput, maxCost);
    }

    /** Für Anzeigen ohne Thema (z. B. leeres Eingabefeld): Platzhalterthema gleicher Größenordnung. */
    public static StoryGenerator.Request placeholderRequest(String genre, LengthTarget target,
                                                           List<String> avoidTopics) {
        return new StoryGenerator.Request("Ein Thema mit etwa sechs Wörtern Länge", genre, target, avoidTopics);
    }

    static long tokens(long chars) {
        return (long) Math.ceil(chars / CHARS_PER_TOKEN);
    }

    private static int schemaLength(StoryCatalog catalog) {
        try {
            return JsonMapper.builder().build().writeValueAsString(StorySchema.build(catalog, true)).length();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("JSON-Schema lässt sich nicht serialisieren", e);
        }
    }
}
