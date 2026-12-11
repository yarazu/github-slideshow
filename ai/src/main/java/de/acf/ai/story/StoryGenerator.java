package de.acf.ai.story;

import de.acf.ai.AiException;
import de.acf.ai.AiException.Kind;
import de.acf.ai.ChatMessage;
import de.acf.ai.TextProvider;
import de.acf.ai.TextRequest;
import de.acf.ai.TextResponse;
import de.acf.ai.cost.CostLedger;
import de.acf.core.json.AcfJson;
import de.acf.core.json.JsonFormatException;
import de.acf.core.json.StoryJson;
import de.acf.core.story.Scene;
import de.acf.core.story.Story;
import de.acf.core.story.StoryBeat;
import de.acf.core.story.StoryValidationException;
import de.acf.core.task.CancellationToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Erzeugt aus Thema, Genre und Ziellänge eine Story im bestehenden JSON-Format:
 * <ol>
 *   <li>Entwurf per {@link TextProvider} mit JSON-Schema (strukturierte Ausgabe)</li>
 *   <li>Prüfung: JSON-Format, Story-Regeln, 8-teilige Struktur, Darstellbarkeit
 *       ({@link StoryChecker}); bei Fehlern genau eine erneute Anfrage mit Fehlerhinweis</li>
 *   <li>Längensteuerung: echte Länge nach der Sprachausgabe messen ({@link DurationMeter});
 *       weicht sie mehr als die Toleranz ab, höchstens {@value #MAX_LENGTH_ROUNDS} Runden
 *       gezielt kürzen oder erweitern lassen</li>
 * </ol>
 * Jeder Aufruf wird mit Tokens und Kosten im {@link CostLedger} verbucht.
 */
public final class StoryGenerator {

    public static final int MAX_LENGTH_ROUNDS = 2;
    /** Obergrenze der Ausgabe je Aufruf (Story-JSON + adaptives Denken). */
    static final int MAX_TOKENS = 20_000;

    private static final Logger LOG = LoggerFactory.getLogger(StoryGenerator.class);

    /** Zusätzliche Prüfungen der Render-Pipeline (Hintergründe, Presets, Elemente). */
    @FunctionalInterface
    public interface StoryChecker {

        List<String> errors(Story story);
    }

    /** Fortschritt und Hinweise für die Anzeige. */
    public interface Listener {

        void step(String label);

        void info(String message);
    }

    /**
     * Eine Anfrage: freies Thema, Genre und Ziellänge.
     *
     * @param avoidTopics bereits umgesetzte Themen, die nicht wiederholt werden sollen (neueste zuerst)
     */
    public record Request(String topic, String genre, LengthTarget target, List<String> avoidTopics) {

        public Request {
            if (topic == null || topic.isBlank()) {
                throw new IllegalArgumentException("Bitte ein Thema angeben.");
            }
            if (topic.length() > 500) {
                throw new IllegalArgumentException("Das Thema ist zu lang (höchstens 500 Zeichen).");
            }
            genre = genre == null || genre.isBlank() ? "comedy" : genre;
            avoidTopics = avoidTopics == null ? List.of() : List.copyOf(avoidTopics);
        }

        public Request(String topic, String genre, LengthTarget target) {
            this(topic, genre, target, List.of());
        }
    }

    /** Eine gemessene Fassung. */
    public record Version(int round, double measuredSeconds, int words) {
    }

    /**
     * Ergebnis.
     *
     * @param story           letzte (geprüfte) Fassung
     * @param measuredSeconds gemessene Länge der letzten Fassung
     * @param withinTolerance ob die Länge in der Toleranz liegt
     * @param versions        alle gemessenen Fassungen (Runde 0 = Entwurf)
     */
    public record Result(Story story, double measuredSeconds, boolean withinTolerance, List<Version> versions) {
    }

    private final TextProvider provider;
    private final CostLedger ledger;
    private final StoryCatalog catalog;
    private final StoryChecker checker;
    private final CharacterDirector director;

    /** Ohne Character Director: nur die Figuren des Katalogs. */
    public StoryGenerator(TextProvider provider, CostLedger ledger, StoryCatalog catalog, StoryChecker checker) {
        this(provider, ledger, catalog, checker, null);
    }

    /**
     * @param director besetzt die Figuren und legt bei Bedarf neue an ({@code null}: nur vorhandene Figuren
     *                 des Katalogs)
     */
    public StoryGenerator(TextProvider provider, CostLedger ledger, StoryCatalog catalog, StoryChecker checker,
                          CharacterDirector director) {
        this.provider = provider;
        this.ledger = ledger;
        this.catalog = catalog;
        this.checker = checker;
        this.director = director;
    }

    /** Katalog mit den aktuellen Figuren (inklusive der in diesem Lauf neu angelegten). */
    StoryCatalog currentCatalog() {
        return director == null ? catalog : catalog.withCharacters(director.options());
    }

    public Result generate(Request request, DurationMeter meter, Listener listener, CancellationToken token) {
        LengthTarget target = request.target();
        listener.step("Story-Entwurf mit " + provider.name());
        Story story = requestValidStory("Story-Entwurf",
                StoryPrompts.draft(request.topic(), request.genre(), target, request.avoidTopics()), listener, token);
        listener.info(describe(story));

        List<Version> versions = new ArrayList<>();
        listener.step("Länge messen (Sprachausgabe)");
        double measured = meter.measure(story, token);
        versions.add(new Version(0, measured, story.wordCount()));
        listener.info(String.format(Locale.ROOT, "Gemessene Länge: %.1f s, Ziel %s.", measured, target.describe()));

        for (int round = 1; round <= MAX_LENGTH_ROUNDS && !target.accepts(measured); round++) {
            String what = measured < target.lower() ? "erweitern" : "kürzen";
            listener.step("Längenkorrektur " + round + "/" + MAX_LENGTH_ROUNDS + " (" + what + ")");
            story = requestValidStory("Längenkorrektur " + round,
                    StoryPrompts.revise(story, StoryJson.toJson(story), measured, target), listener, token);
            listener.info(describe(story));
            listener.step("Länge messen (Sprachausgabe)");
            measured = meter.measure(story, token);
            versions.add(new Version(round, measured, story.wordCount()));
            listener.info(String.format(Locale.ROOT, "Gemessene Länge: %.1f s, Ziel %s.", measured,
                    target.describe()));
        }
        boolean ok = target.accepts(measured);
        if (!ok) {
            listener.info(String.format(Locale.ROOT, "Hinweis: Auch nach %d Korrekturrunden liegt die Länge "
                    + "(%.1f s) außerhalb von %s. Das Video wird trotzdem erzeugt.", MAX_LENGTH_ROUNDS, measured,
                    target.describe()));
        }
        return new Result(story, measured, ok, List.copyOf(versions));
    }

    /**
     * Fragt eine Story an und prüft sie. Bei Fehlern wird genau einmal mit Fehlerhinweis neu angefragt.
     */
    Story requestValidStory(String purpose, String prompt, Listener listener, CancellationToken token) {
        List<ChatMessage> conversation = new ArrayList<>();
        conversation.add(ChatMessage.user(prompt));
        Attempt first = attempt(purpose, conversation, listener, token);
        if (first.story != null) {
            return first.story;
        }
        LOG.info("{}: Antwort ungültig ({} Fehler), frage einmal neu an", purpose, first.errors.size());
        listener.info("Antwort ungültig (" + first.errors.size() + " Fehler, z. B.: " + first.errors.get(0)
                + ") – frage einmal mit Fehlerhinweis neu an.");
        if (first.text != null && !first.text.isBlank()) {
            conversation.add(ChatMessage.assistant(first.text));
        }
        conversation.add(ChatMessage.user(StoryPrompts.fix(first.errors)));
        Attempt second = attempt(purpose + " (Korrektur)", conversation, listener, token);
        if (second.story != null) {
            return second.story;
        }
        throw new AiException(Kind.INVALID_OUTPUT, "Claude hat auch nach einem Korrekturversuch keine gültige "
                + "Story geliefert:\n - " + String.join("\n - ", second.errors));
    }

    private record Attempt(Story story, String text, List<String> errors) {
    }

    private Attempt attempt(String purpose, List<ChatMessage> conversation, Listener listener,
                            CancellationToken token) {
        StoryCatalog current = currentCatalog();
        boolean allowNew = director != null;
        TextResponse response;
        try {
            response = provider.complete(new TextRequest(purpose, StoryPrompts.system(current, allowNew), conversation,
                    MAX_TOKENS, StorySchema.build(current, allowNew)), token);
        } catch (AiException e) {
            e.response().ifPresent(r -> ledger.record(purpose, r));
            if (e.kind() == Kind.INCOMPLETE) {
                return new Attempt(null, null, List.of(e.getMessage() + " Bitte kürzer antworten."));
            }
            throw e;
        }
        ledger.record(purpose, response);
        List<String> errors = new ArrayList<>();
        Story story = null;
        List<CharacterDirector.Wish> wishes = new ArrayList<>();
        try {
            story = StoryJson.parse(splitWishes(stripCodeFence(response.text()), wishes));
        } catch (JsonFormatException e) {
            errors.add("Kein gültiges JSON im Story-Format: " + e.getMessage());
        } catch (StoryValidationException e) {
            errors.addAll(e.errors());
        }
        if (story != null) {
            errors.addAll(structureErrors(story));
            if (director != null && errors.isEmpty()) {
                CharacterDirector.Casting casting = director.cast(story, wishes, listener, token);
                errors.addAll(casting.errors());
                story = casting.story();
            } else if (director == null && !wishes.isEmpty()) {
                errors.add("Neue Figuren sind nicht möglich; bitte nur vorhandene Presets verwenden.");
            }
            if (errors.isEmpty()) {
                errors.addAll(checker.errors(story));
            }
        }
        return errors.isEmpty() ? new Attempt(story, response.text(), List.of())
                : new Attempt(null, response.text(), List.copyOf(errors));
    }

    /** Prüft die 8-teilige Struktur: alle Abschnitte vorhanden, in Reihenfolge, Hook zuerst, Abschluss zuletzt. */
    static List<String> structureErrors(Story story) {
        List<String> errors = new ArrayList<>();
        Set<StoryBeat> seen = EnumSet.noneOf(StoryBeat.class);
        StoryBeat previous = null;
        for (Scene scene : story.scenes()) {
            if (scene.beat() == null) {
                errors.add("Szene " + scene.number() + ": Feld 'beat' fehlt.");
                continue;
            }
            if (previous != null && scene.beat().ordinal() < previous.ordinal()) {
                errors.add("Szene " + scene.number() + ": Abschnitt '" + StorySchema.values(
                        new StoryBeat[]{scene.beat()}).get(0) + "' steht nach einem späteren Abschnitt; die 8 "
                        + "Abschnitte müssen in Reihenfolge kommen.");
            }
            previous = scene.beat();
            seen.add(scene.beat());
        }
        List<StoryBeat> missing = new ArrayList<>(EnumSet.allOf(StoryBeat.class));
        missing.removeAll(seen);
        if (!missing.isEmpty()) {
            errors.add("Es fehlen Abschnitte der 8-teiligen Struktur: "
                    + String.join(", ", StorySchema.values(missing.toArray(StoryBeat[]::new))) + ".");
        }
        if (!story.scenes().isEmpty()) {
            Scene first = story.scenes().get(0);
            Scene last = story.scenes().get(story.scenes().size() - 1);
            if (first.beat() != null && first.beat() != StoryBeat.HOOK) {
                errors.add("Die erste Szene muss der Abschnitt 'hook' sein.");
            }
            if (last.beat() != null && last.beat() != StoryBeat.ABSCHLUSS) {
                errors.add("Die letzte Szene muss der Abschnitt 'abschluss' sein.");
            }
        }
        return errors;
    }

    /**
     * Trennt die Wünsche nach neuen Figuren ({@code newCharacters}) vom Story-JSON.
     *
     * @return Story-JSON ohne {@code newCharacters}
     */
    static String splitWishes(String json, List<CharacterDirector.Wish> wishes) {
        com.fasterxml.jackson.databind.JsonNode root;
        try {
            root = AcfJson.mapper().readTree(json);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            return json;
        }
        if (root instanceof com.fasterxml.jackson.databind.node.ObjectNode object && object.has("newCharacters")) {
            for (com.fasterxml.jackson.databind.JsonNode wish : object.get("newCharacters")) {
                wishes.add(new CharacterDirector.Wish(wish.path("castId").asText(null), null,
                        wish.path("description").asText("")));
            }
            object.remove("newCharacters");
            return object.toString();
        }
        return json;
    }

    /** Entfernt einen Markdown-Codeblock um das JSON, falls das Modell trotz Schema einen liefert. */
    static String stripCodeFence(String text) {
        String trimmed = text.strip();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            int closing = trimmed.lastIndexOf("```");
            if (firstNewline > 0 && closing > firstNewline) {
                return trimmed.substring(firstNewline + 1, closing).strip();
            }
        }
        return trimmed;
    }

    private static String describe(Story story) {
        return "Story \"" + story.title() + "\": " + story.scenes().size() + " Szenen, " + story.lineCount()
                + " Dialogzeilen, " + story.wordCount() + " Wörter.";
    }

    StoryCatalog catalog() {
        return currentCatalog();
    }
}
