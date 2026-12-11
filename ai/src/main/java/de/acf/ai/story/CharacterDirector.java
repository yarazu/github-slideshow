package de.acf.ai.story;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import de.acf.ai.AiException;
import de.acf.ai.ChatMessage;
import de.acf.ai.TextProvider;
import de.acf.ai.TextRequest;
import de.acf.ai.TextResponse;
import de.acf.ai.cost.CostLedger;
import de.acf.core.AcfException;
import de.acf.core.character.AgeGroup;
import de.acf.core.character.BodyType;
import de.acf.core.character.BottomStyle;
import de.acf.core.character.CharacterLibrary;
import de.acf.core.character.CharacterPreset;
import de.acf.core.character.CharacterPresets;
import de.acf.core.character.HairStyle;
import de.acf.core.character.TopStyle;
import de.acf.core.json.AcfJson;
import de.acf.core.story.CastMember;
import de.acf.core.story.Story;
import de.acf.core.task.CancellationToken;
import de.acf.core.topic.TopicSimilarity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Besetzt die Figuren einer Story. Claude wählt beim Schreiben vorhandene Figuren oder
 * wünscht sich mit {@code "preset": "neu"} eine neue (mit kurzer Beschreibung). Der Director
 * prüft in normalem Code, ob eine vorhandene Figur passt (gleicher Name oder sehr ähnliche
 * Beschreibung), und lässt nur für die übrigen Wünsche in <b>einem</b> Aufruf neue Figuren
 * gestalten. Neue Figuren werden gespeichert und stehen danach allen Videos zur Verfügung.
 */
public final class CharacterDirector {

    /** Preset-Wert, mit dem eine Story eine neue Figur anfordert. */
    public static final String NEW = "neu";
    /** Höchstens so viele neue Figuren pro Story. */
    public static final int MAX_NEW = 2;
    /** Ab dieser Ähnlichkeit (Trigramme) gilt eine vorhandene Figur als passend. */
    static final double MATCH_THRESHOLD = 0.55;
    static final int MAX_TOKENS = 8_000;

    private static final Logger LOG = LoggerFactory.getLogger(CharacterDirector.class);
    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final Pattern HEX = Pattern.compile("#[0-9a-fA-F]{6}");
    /** Untertitelfarben für neue Figuren (gut lesbar auf dunklem Rand). */
    private static final List<String> SUBTITLE_COLORS = List.of("#FFD166", "#A0E7A0", "#FFB3C7", "#B4C8FF",
            "#FFC48A", "#E0B3FF");
    private static final Map<String, String> DEFAULT_COLORS = Map.of("skin", "#E8B996", "hair", "#3B2A20",
            "top", "#4C9F70", "bottom", "#3A3F58", "shoes", "#F2F2F2", "eyes", "#2A211C");

    /** Wunsch der Story nach einer neuen Figur. */
    public record Wish(String castId, String name, String description) {
    }

    /** Speichert eine neu gestaltete Figur und liefert sie mit ihrer Version zurück. */
    @FunctionalInterface
    public interface Store {
        CharacterPreset save(CharacterPreset preset);
    }

    /**
     * Ergebnis der Besetzung.
     *
     * @param story   Story mit konkreten Figuren (nur gültig, wenn {@code errors} leer ist)
     * @param errors  Fehler, die Claude korrigieren soll (z. B. zu viele neue Figuren)
     * @param created neu angelegte Figuren
     * @param reused  Wünsche, für die eine vorhandene Figur gewählt wurde (Name → Figur)
     */
    public record Casting(Story story, List<String> errors, List<CharacterPreset> created,
                          Map<String, String> reused) {
    }

    private final TextProvider provider;
    private final CostLedger ledger;
    private final List<String> voices;
    private final Store store;
    private CharacterLibrary library;

    /**
     * @param voices verfügbare Stimmen (Piper), mindestens eine
     */
    public CharacterDirector(TextProvider provider, CostLedger ledger, CharacterLibrary library, List<String> voices,
                             Store store) {
        if (voices.isEmpty()) {
            throw new AcfException("Es ist keine Stimme installiert – neue Figuren brauchen eine Stimme.");
        }
        this.provider = provider;
        this.ledger = ledger;
        this.library = library;
        this.voices = List.copyOf(voices);
        this.store = store;
    }

    /** Aktuelle Bibliothek (inklusive der in diesem Lauf angelegten Figuren). */
    public synchronized CharacterLibrary library() {
        return library;
    }

    /** Figuren als Einträge für Prompt und Schema. */
    public synchronized List<StoryCatalog.Option> options() {
        return library.all().stream().map(p -> new StoryCatalog.Option(p.id(), p.name() + " – "
                + p.appearanceSummary() + (p.personality().isBlank() ? "" : "; Persönlichkeit: " + p.personality())))
                .toList();
    }

    /**
     * Ersetzt {@code "neu"} durch passende Figuren.
     */
    public Casting cast(Story story, List<Wish> wishes, StoryGenerator.Listener listener, CancellationToken token) {
        List<CastMember> wanted = story.characters().stream().filter(c -> NEW.equals(c.preset())).toList();
        if (wanted.isEmpty()) {
            return new Casting(story, List.of(), List.of(), Map.of());
        }
        Map<String, Wish> byCast = new LinkedHashMap<>();
        for (Wish wish : wishes) {
            if (wish.castId() != null) {
                byCast.putIfAbsent(wish.castId(), wish);
            }
        }
        List<String> errors = new ArrayList<>();
        for (CastMember member : wanted) {
            Wish wish = byCast.get(member.id());
            if (wish == null || wish.description() == null || wish.description().isBlank()) {
                errors.add("Figur '" + member.id() + "' hat \"preset\": \"neu\", aber in \"newCharacters\" fehlt eine "
                        + "Beschreibung mit \"castId\": \"" + member.id() + "\".");
            }
        }
        if (wanted.size() > MAX_NEW) {
            errors.add("Höchstens " + MAX_NEW + " neue Figuren pro Geschichte; bitte vorhandene Figuren verwenden.");
        }
        if (!errors.isEmpty()) {
            return new Casting(story, errors, List.of(), Map.of());
        }

        Map<String, String> assignment = new LinkedHashMap<>();
        Map<String, String> reused = new LinkedHashMap<>();
        List<CastMember> toCreate = new ArrayList<>();
        Set<String> taken = new HashSet<>();
        story.characters().stream().filter(c -> !NEW.equals(c.preset())).forEach(c -> taken.add(c.preset()));
        for (CastMember member : wanted) {
            Wish wish = byCast.get(member.id());
            Optional<CharacterPreset> match = match(wish, member, taken);
            if (match.isPresent()) {
                assignment.put(member.id(), match.get().id());
                reused.put(member.name(), match.get().name() + " (" + match.get().id() + ")");
                taken.add(match.get().id());
                listener.info("Vorhandene Figur passt: „" + member.name() + "“ → " + match.get().name() + ".");
            } else {
                toCreate.add(member);
            }
        }

        List<CharacterPreset> created = new ArrayList<>();
        if (!toCreate.isEmpty()) {
            listener.step("Neue Figuren gestalten (" + provider.name() + ")");
            List<CharacterPreset> designed = design(story, toCreate, byCast, taken, token);
            for (int i = 0; i < toCreate.size(); i++) {
                CharacterPreset saved = store.save(designed.get(i));
                synchronized (this) {
                    library = library.with(saved);
                }
                created.add(saved);
                assignment.put(toCreate.get(i).id(), saved.id());
                listener.info("Neue Figur angelegt: " + saved.name() + " (" + saved.id() + ", "
                        + saved.appearanceSummary() + ", Stimme " + saved.voice() + ").");
            }
        }
        LOG.info("Besetzung: {} vorhandene Figur(en) gewählt, {} neu angelegt", reused.size(), created.size());
        List<CastMember> cast = story.characters().stream()
                .map(c -> assignment.containsKey(c.id()) ? new CastMember(c.id(), c.name(), assignment.get(c.id())) : c)
                .toList();
        Story resolved = new Story(story.schemaVersion(), story.id(), story.title(), story.language(), story.genre(),
                story.logline(), cast, story.scenes(), story.style());
        return new Casting(resolved, List.of(), List.copyOf(created), Map.copyOf(reused));
    }

    /** Vorhandene Figur mit gleichem Namen oder sehr ähnlicher Beschreibung (nur Menschen, nicht doppelt). */
    Optional<CharacterPreset> match(Wish wish, CastMember member, Set<String> taken) {
        String name = member.name() == null ? "" : member.name().strip();
        CharacterLibrary current = library();
        CharacterPreset best = null;
        double bestScore = 0;
        for (CharacterPreset preset : current.all()) {
            if (taken.contains(preset.id()) || !preset.human()) {
                continue;
            }
            if (!name.isEmpty() && preset.name().equalsIgnoreCase(name)) {
                return Optional.of(preset);
            }
            double score = TopicSimilarity.similarity(wish.description(),
                    preset.description() + " " + preset.personality());
            if (score > bestScore) {
                bestScore = score;
                best = preset;
            }
        }
        return bestScore >= MATCH_THRESHOLD ? Optional.ofNullable(best) : Optional.empty();
    }

    /** Ein Aufruf an das Sprachmodell für alle neuen Figuren. */
    private List<CharacterPreset> design(Story story, List<CastMember> members, Map<String, Wish> wishes,
                                         Set<String> taken, CancellationToken token) {
        StringBuilder prompt = new StringBuilder("Geschichte: „").append(story.title()).append("“");
        if (story.logline() != null && !story.logline().isBlank()) {
            prompt.append(" – ").append(story.logline());
        }
        prompt.append("\n\nGestalte diese neuen Figuren (Reihenfolge beibehalten, \"castId\" übernehmen):\n");
        for (CastMember member : members) {
            prompt.append("- castId \"").append(member.id()).append("\", Name „").append(member.name()).append("“: ")
                    .append(wishes.get(member.id()).description().strip()).append('\n');
        }
        prompt.append("\nSchon vergeben (bitte deutlich anders aussehen lassen):\n");
        for (String id : taken) {
            library().find(id).ifPresent(p -> prompt.append("- ").append(p.name()).append(": ")
                    .append(p.appearanceSummary()).append(", Farben ").append(p.colors()).append('\n'));
        }
        String purpose = "Neue Figuren gestalten";
        TextResponse response;
        try {
            response = provider.complete(new TextRequest(purpose, system(), List.of(ChatMessage.user(prompt.toString())),
                    MAX_TOKENS, schema()), token);
        } catch (AiException e) {
            e.response().ifPresent(r -> ledger.record(purpose, r));
            throw e;
        }
        ledger.record(purpose, response);
        return parse(response.text(), members, taken);
    }

    /** Baut aus der Antwort gültige Presets; fehlerhafte Einzelwerte werden durch Standardwerte ersetzt. */
    List<CharacterPreset> parse(String text, List<CastMember> members, Set<String> taken) {
        JsonNode root;
        try {
            root = JSON.readTree(StoryGenerator.stripCodeFence(text));
        } catch (Exception e) {
            throw new AiException(AiException.Kind.INVALID_OUTPUT, "Die Antwort zu den neuen Figuren ist kein gültiges "
                    + "JSON: " + e.getMessage());
        }
        Map<String, JsonNode> byCast = new LinkedHashMap<>();
        for (JsonNode figure : root.path("figures")) {
            byCast.putIfAbsent(figure.path("castId").asText(), figure);
        }
        List<CharacterPreset> result = new ArrayList<>();
        Set<String> usedIds = new HashSet<>();
        Set<String> usedSubtitles = new HashSet<>();
        for (String id : taken) {
            library().find(id).ifPresent(p -> usedSubtitles.add(p.subtitleColor().toUpperCase(Locale.ROOT)));
        }
        int index = 0;
        for (CastMember member : members) {
            JsonNode node = byCast.get(member.id());
            if (node == null) {
                node = index < root.path("figures").size() ? root.path("figures").get(index) : JSON.createObjectNode();
            }
            index++;
            String name = text(node, "name", member.name());
            String id = library().freeId(name);
            while (usedIds.contains(id)) {
                id = id + "-x";
            }
            usedIds.add(id);
            Map<String, String> colors = new LinkedHashMap<>();
            for (Map.Entry<String, String> color : DEFAULT_COLORS.entrySet()) {
                String value = node.path("colors").path(color.getKey()).asText("");
                colors.put(color.getKey(), HEX.matcher(value).matches() ? value.toUpperCase(Locale.ROOT)
                        : color.getValue());
            }
            String subtitle = SUBTITLE_COLORS.stream().filter(c -> !usedSubtitles.contains(c)).findFirst()
                    .orElse(SUBTITLE_COLORS.get(0));
            usedSubtitles.add(subtitle);
            String voice = text(node, "voice", "");
            if (!voices.contains(voice)) {
                voice = voices.get(0);
            }
            CharacterPreset preset = new CharacterPreset(CharacterPreset.FORMAT_VERSION, 1, id, shorten(name, 40),
                    CharacterPreset.RIG_HUMAN, shorten(text(node, "description", ""), 300),
                    shorten(text(node, "personality", ""), 300), voice, subtitle, 1.0, 7,
                    enumValue(BodyType.class, node, "body", BodyType.AVERAGE),
                    enumValue(AgeGroup.class, node, "age", AgeGroup.ADULT),
                    enumValue(HairStyle.class, node, "hairStyle", HairStyle.SHORT),
                    enumValue(TopStyle.class, node, "top", TopStyle.TSHIRT),
                    enumValue(BottomStyle.class, node, "bottom", BottomStyle.PANTS), colors);
            result.add(CharacterPresets.validated(preset));
        }
        return result;
    }

    private static String text(JsonNode node, String field, String fallback) {
        String value = node.path(field).asText("").strip();
        return value.isEmpty() ? fallback : value;
    }

    private static String shorten(String text, int max) {
        return text.length() > max ? text.substring(0, max) : text;
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, JsonNode node, String field, E fallback) {
        String raw = node.path(field).asText("");
        for (E constant : type.getEnumConstants()) {
            if (AcfJson.jsonName(constant).equals(raw)) {
                return constant;
            }
        }
        return fallback;
    }

    private String system() {
        return """
                Du gestaltest Figuren für ein 2D-Cartoon-Video. Jede Figur wird aus festen Bauteilen \
                zusammengesetzt; wähle für jede Figur passende Bauteile und Farben. Figuren einer Geschichte \
                sollen sich deutlich voneinander unterscheiden (Frisur, Kleidung, Farben). Die Stimme muss \
                zur Figur passen: %s.
                Antworte ausschließlich mit JSON im vorgegebenen Schema. Farben als #RRGGBB. Keine realen \
                Personen, keine Marken.
                """.formatted(String.join(", ", voices.stream().map(v -> "\"" + v + "\""
                + VOICE_HINTS.getOrDefault(v, "")).toList()));
    }

    /** Beschreibung der mitgelieferten Stimmen für die Auswahl. */
    private static final Map<String, String> VOICE_HINTS = Map.of(
            "thorsten", " (männlich)", "kerstin", " (weiblich)");

    Map<String, Object> schema() {
        Map<String, Object> colors = new LinkedHashMap<>();
        colors.put("type", "object");
        Map<String, Object> colorProps = new LinkedHashMap<>();
        for (String key : List.of("skin", "hair", "top", "bottom", "shoes", "eyes")) {
            colorProps.put(key, Map.of("type", "string", "description", "Farbe #RRGGBB"));
        }
        colors.put("properties", colorProps);
        colors.put("required", List.copyOf(colorProps.keySet()));
        colors.put("additionalProperties", false);

        Map<String, Object> props = new LinkedHashMap<>();
        props.put("castId", Map.of("type", "string", "description", "castId aus der Anfrage"));
        props.put("name", Map.of("type", "string", "description", "Anzeigename, höchstens 40 Zeichen"));
        props.put("description", Map.of("type", "string", "description", "Aussehen in einem Satz"));
        props.put("personality", Map.of("type", "string", "description", "Persönlichkeit in wenigen Worten"));
        props.put("body", enumOf(BodyType.values()));
        props.put("age", enumOf(AgeGroup.values()));
        props.put("hairStyle", enumOf(HairStyle.values()));
        props.put("top", enumOf(TopStyle.values()));
        props.put("bottom", enumOf(BottomStyle.values()));
        props.put("voice", Map.of("type", "string", "enum", voices));
        props.put("colors", colors);
        Map<String, Object> figure = new LinkedHashMap<>();
        figure.put("type", "object");
        figure.put("properties", props);
        figure.put("required", List.copyOf(props.keySet()));
        figure.put("additionalProperties", false);
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("type", "object");
        root.put("properties", Map.of("figures", Map.of("type", "array", "items", figure)));
        root.put("required", List.of("figures"));
        root.put("additionalProperties", false);
        return root;
    }

    private static Map<String, Object> enumOf(Enum<?>[] values) {
        return Map.of("type", "string", "enum", Arrays.stream(values).map(AcfJson::jsonName).toList(),
                "description", Arrays.stream(values).map(v -> AcfJson.jsonName(v) + " = " + label(v))
                        .reduce((a, b) -> a + ", " + b).orElse(""));
    }

    private static String label(Enum<?> value) {
        return switch (value) {
            case BodyType b -> b.label();
            case AgeGroup a -> a.label();
            case HairStyle h -> h.label();
            case TopStyle t -> t.label();
            case BottomStyle b -> b.label();
            default -> value.name();
        };
    }
}
