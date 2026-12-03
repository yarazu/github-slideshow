package de.acf.core.character;

import de.acf.core.AcfException;

import java.util.Map;

/**
 * Aussehen und Stimme einer Figur. Gespeichert als JSON
 * (eingebaute Presets unter {@code core/src/main/resources/characters/}).
 *
 * @param presetVersion  Version dieses Presets (wird bei Änderungen erhöht)
 * @param id             Kennung, z. B. "max"
 * @param name           Anzeigename
 * @param rig            Bauart der Figur: "human" (Mensch) oder "drone" (schwebender Roboter)
 * @param description    Beschreibung (Alter, Kleidung, Persönlichkeit)
 * @param voice          Name der Offline-Stimme (z. B. "thorsten" für Piper)
 * @param scale          Größenfaktor (1.0 = Standardgröße)
 * @param subtitleColor  Farbe der Untertitel dieser Figur (#RRGGBB)
 * @param hairStyle      Frisur (M1: "spiky"); bei Drohnen leer
 * @param outlineWidth   Strichstärke der Konturen in Pixeln
 * @param colors         benannte Farben (#RRGGBB), z. B. "skin", "shirt"
 */
public record CharacterPreset(
        int presetVersion,
        String id,
        String name,
        String rig,
        String description,
        String voice,
        double scale,
        String subtitleColor,
        String hairStyle,
        double outlineWidth,
        Map<String, String> colors) {

    public static final String RIG_HUMAN = "human";
    public static final String RIG_DRONE = "drone";

    public CharacterPreset {
        colors = colors == null ? Map.of() : Map.copyOf(colors);
    }

    /** Liefert eine benannte Farbe als #RRGGBB oder wirft eine verständliche Fehlermeldung. */
    public String color(String key) {
        String value = colors.get(key);
        if (value == null) {
            throw new AcfException("Im Preset '" + id + "' fehlt die Farbe '" + key + "'.");
        }
        return value;
    }
}
