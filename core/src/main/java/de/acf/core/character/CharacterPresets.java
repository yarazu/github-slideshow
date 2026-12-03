package de.acf.core.character;

import de.acf.core.AcfException;
import de.acf.core.json.AcfJson;
import de.acf.core.json.JsonFormatException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Lädt und prüft Character-Presets. */
public final class CharacterPresets {

    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9_-]{0,63}");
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
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return validated(AcfJson.parse(json, CharacterPreset.class, "Character-Preset '" + id + "'"));
        } catch (IOException e) {
            throw new JsonFormatException("Character-Preset '" + id + "' konnte nicht gelesen werden.", e);
        }
    }

    /** Lädt ein Preset aus einer Datei. */
    public static CharacterPreset read(Path file) {
        return validated(AcfJson.read(file, CharacterPreset.class, "Character-Preset"));
    }

    static CharacterPreset validated(CharacterPreset preset) {
        List<String> errors = validate(preset);
        if (!errors.isEmpty()) {
            throw new AcfException("Character-Preset '" + preset.id() + "' ist ungültig:\n - "
                    + String.join("\n - ", errors));
        }
        return preset;
    }

    public static List<String> validate(CharacterPreset preset) {
        List<String> errors = new ArrayList<>();
        if (preset.presetVersion() < 1) {
            errors.add("'presetVersion' muss mindestens 1 sein.");
        }
        if (preset.id() == null || !ID.matcher(preset.id()).matches()) {
            errors.add("'id' fehlt oder enthält ungültige Zeichen (erlaubt: a-z, 0-9, _ und -).");
        }
        if (preset.name() == null || preset.name().isBlank()) {
            errors.add("'name' fehlt.");
        }
        if (!CharacterPreset.RIG_HUMAN.equals(preset.rig()) && !CharacterPreset.RIG_DRONE.equals(preset.rig())) {
            errors.add("'rig' muss \"human\" oder \"drone\" sein.");
        }
        if (preset.voice() == null || preset.voice().isBlank()) {
            errors.add("'voice' fehlt.");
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
        for (Map.Entry<String, String> color : preset.colors().entrySet()) {
            if (color.getValue() == null || !HEX_COLOR.matcher(color.getValue()).matches()) {
                errors.add("Farbe '" + color.getKey() + "' muss im Format #RRGGBB angegeben sein.");
            }
        }
        return errors;
    }
}
