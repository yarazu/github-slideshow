package de.acf.core.character;

import de.acf.core.AcfException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Aussehen, Stimme und Persönlichkeit einer Figur. Gespeichert als JSON (mitgelieferte
 * Figuren unter {@code core/src/main/resources/characters/}, eigene Figuren in der Datenbank).
 *
 * <p>Menschen ({@link #RIG_HUMAN}) werden aus parametrisierbaren Vektorteilen zusammengesetzt:
 * Körperform, Altersdarstellung, Frisur, Ober- und Unterteil, dazu die Grundfarben
 * {@code skin}, {@code hair}, {@code top}, {@code bottom}, {@code shoes} und optional
 * {@code eyes} und {@code outline}. Schattierungen werden daraus berechnet. Drohnen
 * ({@link #RIG_DRONE}) haben eigene Farben und keine Kleidung.
 *
 * @param formatVersion Version des Dateiformats ({@link #FORMAT_VERSION}); ältere Dateien werden beim Lesen umgewandelt
 * @param presetVersion Version dieser Figur; wird bei jeder gespeicherten Änderung erhöht
 * @param id            Kennung, z. B. "max" (a–z, 0–9, _ und -)
 * @param name          Anzeigename
 * @param rig           Bauart: "human" (Mensch) oder "drone" (schwebender Roboter)
 * @param description   kurze Beschreibung des Aussehens
 * @param personality   Persönlichkeit (geht in den Story-Prompt)
 * @param voice         Offline-Stimme (Piper), fest für diese Figur
 * @param subtitleColor Farbe der Untertitel dieser Figur (#RRGGBB)
 * @param scale         Größenfaktor (1.0 = Standardgröße; Kinder werden zusätzlich kleiner gezeichnet)
 * @param outlineWidth  Strichstärke der Konturen in Pixeln
 * @param body          Körperform (nur Menschen)
 * @param age           Altersdarstellung (nur Menschen)
 * @param hairStyle     Frisur (nur Menschen)
 * @param top           Oberteil (nur Menschen)
 * @param bottom        Unterteil (nur Menschen)
 * @param colors        benannte Farben (#RRGGBB)
 */
public record CharacterPreset(
        int formatVersion,
        int presetVersion,
        String id,
        String name,
        String rig,
        String description,
        String personality,
        String voice,
        String subtitleColor,
        double scale,
        double outlineWidth,
        BodyType body,
        AgeGroup age,
        HairStyle hairStyle,
        TopStyle top,
        BottomStyle bottom,
        Map<String, String> colors) {

    public static final int FORMAT_VERSION = 2;
    public static final String RIG_HUMAN = "human";
    public static final String RIG_DRONE = "drone";

    /** Pflichtfarben einer menschlichen Figur. */
    public static final java.util.List<String> HUMAN_COLORS = java.util.List.of("skin", "hair", "top", "bottom",
            "shoes");
    /** Standardwerte für optionale Farben. */
    public static final Map<String, String> DEFAULT_COLORS = Map.of("eyes", "#2A211C", "outline", "#1E1B2E");

    public CharacterPreset {
        colors = colors == null ? Map.of() : java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(colors));
        description = description == null ? "" : description;
        personality = personality == null ? "" : personality;
    }

    public boolean human() {
        return RIG_HUMAN.equals(rig);
    }

    /** Liefert eine benannte Farbe als #RRGGBB (mit Standardwert für optionale Farben). */
    public String color(String key) {
        String value = colors.get(key);
        if (value == null) {
            value = DEFAULT_COLORS.get(key);
        }
        if (value == null) {
            throw new AcfException("In der Figur '" + id + "' fehlt die Farbe '" + key + "'.");
        }
        return value;
    }

    /** Kopie mit anderer Kennung, anderem Namen und Version 1 (zum Duplizieren). */
    public CharacterPreset copyAs(String newId, String newName) {
        return new CharacterPreset(FORMAT_VERSION, 1, newId, newName, rig, description, personality, voice,
                subtitleColor, scale, outlineWidth, body, age, hairStyle, top, bottom, colors);
    }

    /** Kopie mit Version {@code version}. */
    public CharacterPreset withVersion(int version) {
        return new CharacterPreset(FORMAT_VERSION, version, id, name, rig, description, personality, voice,
                subtitleColor, scale, outlineWidth, body, age, hairStyle, top, bottom, colors);
    }

    /** Kopie mit einer geänderten Farbe. */
    public CharacterPreset withColor(String key, String hex) {
        Map<String, String> changed = new LinkedHashMap<>(colors);
        changed.put(key, hex);
        return new CharacterPreset(formatVersion, presetVersion, id, name, rig, description, personality, voice,
                subtitleColor, scale, outlineWidth, body, age, hairStyle, top, bottom, changed);
    }

    /** Kurzbeschreibung des Aussehens für den Story-Prompt, z. B. "Mensch, Erwachsen, schlank, Lang, …". */
    public String appearanceSummary() {
        if (!human()) {
            return "schwebende Drohne (kann nicht gehen, schwebt)";
        }
        return "Mensch (" + age.label() + ", " + body.label() + "), Frisur " + hairStyle.label() + ", "
                + top.label() + ", " + bottom.label();
    }
}
