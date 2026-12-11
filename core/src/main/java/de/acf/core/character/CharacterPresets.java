package de.acf.core.character;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.acf.core.AcfException;
import de.acf.core.json.AcfJson;
import de.acf.core.json.JsonFormatException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Lädt, prüft und schreibt Figuren-Presets. Dateien im alten Format (Version 1, ohne
 * {@code formatVersion}) werden beim Lesen in das aktuelle Format umgewandelt.
 */
public final class CharacterPresets {

    public static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9_-]{0,63}");
    private static final Pattern HEX_COLOR = Pattern.compile("#[0-9a-fA-F]{6}");

    /** Kennungen aller mitgelieferten Presets (Dateien unter {@code characters/}). */
    public static final List<String> BUILT_IN = List.of("max", "nova");

    private CharacterPresets() {
    }

    /** Lädt ein mitgeliefertes Preset aus dem Klassenpfad ({@code characters/<id>.json}). */
    public static CharacterPreset builtIn(String id) {
        if (id == null || !ID.matcher(id).matches()) {
            throw new AcfException("Ungültige Preset-ID '" + id + "'.");
        }
        String resource = "characters/" + id + ".json";
        try (InputStream in = CharacterPresets.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new AcfException("Character-Preset '" + id + "' ist nicht vorhanden.");
            }
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8), "Character-Preset '" + id + "'");
        } catch (IOException e) {
            throw new JsonFormatException("Character-Preset '" + id + "' konnte nicht gelesen werden.", e);
        }
    }

    /** Lädt ein Preset aus einer Datei. */
    public static CharacterPreset read(Path file) {
        String json;
        try {
            json = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new JsonFormatException("Character-Preset nicht lesbar: " + file + " (" + e.getMessage() + ")", e);
        }
        return parse(json, "Character-Preset " + file);
    }

    /**
     * Liest ein Preset aus JSON, wandelt ältere Formate um und prüft es.
     *
     * @param source Herkunft für Fehlermeldungen
     */
    public static CharacterPreset parse(String json, String source) {
        JsonNode node;
        try {
            node = AcfJson.mapper().readTree(json);
        } catch (JsonProcessingException e) {
            throw new JsonFormatException(source + ": kein gültiges JSON (" + e.getOriginalMessage() + ")", e);
        }
        if (!(node instanceof ObjectNode object)) {
            throw new JsonFormatException(source + ": ein JSON-Objekt wird erwartet.");
        }
        int format = object.path("formatVersion").asInt(1);
        if (format > CharacterPreset.FORMAT_VERSION) {
            throw new AcfException(source + " hat das Format " + format + "; diese Programmversion kennt höchstens "
                    + CharacterPreset.FORMAT_VERSION + ". Bitte das Programm aktualisieren.");
        }
        if (format < 2) {
            upgradeFromV1(object);
        }
        return validated(AcfJson.parse(object.toString(), CharacterPreset.class, source));
    }

    /**
     * Format 1 (Meilenstein 1): feste Kleidung (T-Shirt, lange Hose), Farben mit eigenen
     * Schattierungen ("shirt", "pants", "pupil", "…Shade").
     */
    private static void upgradeFromV1(ObjectNode node) {
        node.put("formatVersion", CharacterPreset.FORMAT_VERSION);
        boolean human = CharacterPreset.RIG_HUMAN.equals(node.path("rig").asText());
        String hair = node.path("hairStyle").asText("");
        node.remove("hairStyle");
        if (!node.has("personality")) {
            node.put("personality", "");
        }
        ObjectNode colors = node.withObject("/colors");
        if (human) {
            node.put("body", "average");
            node.put("age", "adult");
            node.put("hairStyle", hair.isBlank() ? "spiky" : hair);
            node.put("top", "tshirt");
            node.put("bottom", "pants");
            rename(colors, "shirt", "top");
            rename(colors, "pants", "bottom");
            rename(colors, "pupil", "eyes");
            for (Iterator<String> keys = colors.fieldNames(); keys.hasNext(); ) {
                String key = keys.next();
                if (!CharacterPreset.HUMAN_COLORS.contains(key) && !CharacterPreset.DEFAULT_COLORS.containsKey(key)) {
                    keys.remove();
                }
            }
        }
    }

    private static void rename(ObjectNode colors, String from, String to) {
        if (colors.has(from) && !colors.has(to)) {
            colors.set(to, colors.get(from));
        }
        colors.remove(from);
    }

    /** JSON im aktuellen Format (für Datenbank und Export). */
    public static String toJson(CharacterPreset preset) {
        return AcfJson.write(preset);
    }

    public static CharacterPreset validated(CharacterPreset preset) {
        List<String> errors = validate(preset);
        if (!errors.isEmpty()) {
            throw new AcfException("Figur '" + preset.id() + "' ist ungültig:\n - " + String.join("\n - ", errors));
        }
        return preset;
    }

    public static List<String> validate(CharacterPreset preset) {
        List<String> errors = new ArrayList<>();
        if (preset.formatVersion() != CharacterPreset.FORMAT_VERSION) {
            errors.add("'formatVersion' muss " + CharacterPreset.FORMAT_VERSION + " sein.");
        }
        if (preset.presetVersion() < 1) {
            errors.add("'presetVersion' muss mindestens 1 sein.");
        }
        if (preset.id() == null || !ID.matcher(preset.id()).matches()) {
            errors.add("'id' fehlt oder enthält ungültige Zeichen (erlaubt: a-z, 0-9, _ und -).");
        }
        if (preset.name() == null || preset.name().isBlank()) {
            errors.add("Der Name fehlt.");
        } else if (preset.name().length() > 40) {
            errors.add("Der Name ist zu lang (höchstens 40 Zeichen).");
        }
        if (preset.personality().length() > 300) {
            errors.add("Die Persönlichkeit ist zu lang (höchstens 300 Zeichen).");
        }
        if (preset.description().length() > 300) {
            errors.add("Die Beschreibung ist zu lang (höchstens 300 Zeichen).");
        }
        boolean human = CharacterPreset.RIG_HUMAN.equals(preset.rig());
        if (!human && !CharacterPreset.RIG_DRONE.equals(preset.rig())) {
            errors.add("'rig' muss \"human\" oder \"drone\" sein.");
        }
        if (preset.voice() == null || preset.voice().isBlank()) {
            errors.add("Die Stimme fehlt.");
        }
        if (preset.scale() < 0.3 || preset.scale() > 3.0) {
            errors.add("'scale' muss zwischen 0.3 und 3.0 liegen.");
        }
        if (preset.outlineWidth() < 0 || preset.outlineWidth() > 30) {
            errors.add("'outlineWidth' muss zwischen 0 und 30 liegen.");
        }
        if (preset.subtitleColor() == null || !HEX_COLOR.matcher(preset.subtitleColor()).matches()) {
            errors.add("'subtitleColor' muss eine Farbe im Format #RRGGBB sein.");
        }
        if (human) {
            if (preset.body() == null) {
                errors.add("Die Körperform fehlt ('body').");
            }
            if (preset.age() == null) {
                errors.add("Die Altersdarstellung fehlt ('age').");
            }
            if (preset.hairStyle() == null) {
                errors.add("Die Frisur fehlt ('hairStyle').");
            }
            if (preset.top() == null) {
                errors.add("Das Oberteil fehlt ('top').");
            }
            if (preset.bottom() == null) {
                errors.add("Das Unterteil fehlt ('bottom').");
            }
            for (String key : CharacterPreset.HUMAN_COLORS) {
                if (!preset.colors().containsKey(key)) {
                    errors.add("Die Farbe '" + key + "' fehlt.");
                }
            }
        } else if (preset.body() != null || preset.age() != null || preset.hairStyle() != null
                || preset.top() != null || preset.bottom() != null) {
            errors.add("Drohnen haben keine Körperform, Frisur oder Kleidung.");
        }
        for (Map.Entry<String, String> color : preset.colors().entrySet()) {
            if (color.getValue() == null || !HEX_COLOR.matcher(color.getValue()).matches()) {
                errors.add("Farbe '" + color.getKey() + "' muss im Format #RRGGBB angegeben sein.");
            }
        }
        return errors;
    }

    /**
     * Macht aus einem Namen eine gültige Kennung, z. B. "Lena Müller" → "lena-mueller".
     * Kollisionen löst der Aufrufer (z. B. mit angehängter Zahl).
     */
    public static String slug(String name) {
        String s = name == null ? "" : name.strip().toLowerCase(java.util.Locale.ROOT)
                .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss");
        s = s.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (s.isEmpty()) {
            s = "figur";
        }
        return s.length() > 40 ? s.substring(0, 40).replaceAll("-+$", "") : s;
    }
}
