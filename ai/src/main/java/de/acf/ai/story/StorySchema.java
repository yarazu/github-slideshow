package de.acf.ai.story;

import de.acf.core.json.AcfJson;
import de.acf.core.story.Action;
import de.acf.core.story.CameraMove;
import de.acf.core.story.Emotion;
import de.acf.core.story.Entrance;
import de.acf.core.story.Gesture;
import de.acf.core.story.HeadMove;
import de.acf.core.story.TimeOfDay;
import de.acf.core.story.Transition;
import de.acf.core.story.Story;
import de.acf.core.story.StoryBeat;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON-Schema des Story-Formats (schemaVersion 1) für die strukturierte Ausgabe von Claude.
 * Verwendet nur die dort unterstützten Schlüsselwörter (type, properties, required, enum,
 * items, additionalProperties=false, description); Wertebereiche wie 0..1 stehen in der
 * Beschreibung und werden lokal von {@link de.acf.core.story.StoryValidator} geprüft.
 * Quelle: https://platform.claude.com/docs/en/build-with-claude/structured-outputs
 */
public final class StorySchema {

    private StorySchema() {
    }

    public static Map<String, Object> build(StoryCatalog catalog) {
        return build(catalog, false);
    }

    /**
     * @param allowNew neue Figuren erlaubt: {@code "preset": "neu"} plus Beschreibung in {@code newCharacters}
     */
    public static Map<String, Object> build(StoryCatalog catalog, boolean allowNew) {
        List<String> presets = new java.util.ArrayList<>(catalog.characterIds());
        if (allowNew) {
            presets.add(CharacterDirector.NEW);
        }
        Map<String, Object> cast = object(props(
                "id", string("Kennung der Figur in dieser Story, klein, z. B. \"max\""),
                "name", string("Anzeigename"),
                "preset", enumOf(allowNew ? "Aussehen und Stimme; \"neu\" = neue Figur (Beschreibung in "
                        + "newCharacters)" : "Aussehen und Stimme", presets)),
                "id", "name", "preset");

        Map<String, Object> placement = object(props(
                "id", string("Kennung aus 'characters'"),
                "position", number("horizontale Position 0 (links) bis 1 (rechts); Sprecher nicht näher als 0.3 "
                        + "zueinander"),
                "entrance", enumOf("Auftritt zu Szenenbeginn (optional, Standard none)", values(Entrance.values()))),
                "id", "position");

        Map<String, Object> prop = object(props(
                "type", enumOf("Element", catalog.propIds()),
                "appearAtLine", integer("erscheint während dieser Zeile (ab 1, optional)")),
                "type");

        Map<String, Object> line = object(props(
                "speaker", string("Kennung der sprechenden Figur (muss in der Szene platziert sein)"),
                "text", string("gesprochener Text, höchstens 160 Zeichen"),
                "emotion", enumOf("Gesichtsausdruck", values(Emotion.values())),
                "action", enumOf("Bewegung beim Sprechen", values(Action.values())),
                "to", number("Zielposition 0..1, nur bei action \"walk\" (sonst \"toward\")"),
                "toward", string("Kennung einer Figur der Szene: Ziel bei action \"walk\" oder \"meet\""),
                "lookAt", string("Kennung der Figur, die der Sprecher anschaut (optional)"),
                "gesture", enumOf("Armgeste (optional)", values(Gesture.values())),
                "head", enumOf("Kopfbewegung (optional)", values(HeadMove.values())),
                "pauseAfter", number("Pause nach der Zeile in Sekunden, 0 bis 2 (optional)")),
                "speaker", "text", "emotion", "action");

        Map<String, Object> scene = object(props(
                "number", integer("laufende Nummer ab 1"),
                "beat", enumOf("Abschnitt der 8-teiligen Struktur", values(StoryBeat.values())),
                "title", string("kurze Beschreibung der Szene"),
                "background", enumOf("Hintergrund", catalog.backgroundIds()),
                "camera", enumOf("Kamerabewegung", values(CameraMove.values())),
                "characters", array(placement, "Figuren im Bild"),
                "props", array(prop, "zusätzliche Elemente (optional)"),
                "lines", array(line, "Dialogzeilen in Sprechreihenfolge"),
                "pauseBefore", number("Pause vor der ersten Zeile in Sekunden, 0 bis 2 (optional)"),
                "pauseAfter", number("Pause nach der letzten Zeile in Sekunden, 0 bis 2 (optional)"),
                "transition", enumOf("Übergang in diese Szene (optional)", values(Transition.values())),
                "time", enumOf("Tageszeit (optional)", values(TimeOfDay.values())),
                "color", string("Hauptfarbe des Hintergrunds #RRGGBB (optional)")),
                "number", "beat", "title", "background", "camera", "characters", "lines");

        Map<String, Object> wish = object(props(
                "castId", string("Kennung der Figur aus 'characters' mit preset \"neu\""),
                "description", string("Aussehen, Alter, Rolle und Persönlichkeit in einem Satz")),
                "castId", "description");
        Map<String, Object> root = object(props(
                "schemaVersion", Map.of("type", "integer", "enum", List.of(Story.CURRENT_SCHEMA_VERSION)),
                "id", string("technische Kennung, klein mit Bindestrichen"),
                "title", string("Titel des Videos"),
                "language", Map.of("type", "string", "enum", List.of(catalog.language())),
                "genre", string("Genre"),
                "logline", string("Ein-Satz-Zusammenfassung"),
                "characters", array(cast, "mitspielende Figuren"),
                "scenes", array(scene, "Szenen in Abspielreihenfolge")),
                "schemaVersion", "id", "title", "language", "genre", "logline", "characters", "scenes");
        if (allowNew) {
            @SuppressWarnings("unchecked")
            Map<String, Object> properties = (Map<String, Object>) root.get("properties");
            properties.put("newCharacters", array(wish, "nur für Figuren mit preset \"neu\", höchstens "
                    + CharacterDirector.MAX_NEW));
        }
        return root;
    }

    /** JSON-Schreibweise der Aufzählungswerte, wie sie {@link AcfJson} liest und schreibt. */
    static List<String> values(Enum<?>[] values) {
        return Arrays.stream(values).map(v -> {
            String json = AcfJson.write(v);
            return json.substring(1, json.length() - 1);
        }).toList();
    }

    private static Map<String, Object> props(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    private static Map<String, Object> object(Map<String, Object> properties, String... required) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("type", "object");
        map.put("properties", properties);
        map.put("required", List.of(required));
        map.put("additionalProperties", false);
        return map;
    }

    private static Map<String, Object> array(Map<String, Object> items, String description) {
        return Map.of("type", "array", "items", items, "description", description);
    }

    private static Map<String, Object> string(String description) {
        return Map.of("type", "string", "description", description);
    }

    private static Map<String, Object> number(String description) {
        return Map.of("type", "number", "description", description);
    }

    private static Map<String, Object> integer(String description) {
        return Map.of("type", "integer", "description", description);
    }

    private static Map<String, Object> enumOf(String description, List<String> values) {
        return Map.of("type", "string", "enum", values, "description", description);
    }
}
