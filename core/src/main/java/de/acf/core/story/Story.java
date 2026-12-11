package de.acf.core.story;

import java.util.List;
import java.util.Optional;

/**
 * Eine vollständige Geschichte: Figuren und Szenen mit Dialogzeilen.
 * Austauschformat ist JSON (siehe {@code samples/story-zukunft.json}).
 *
 * @param schemaVersion Version des JSON-Formats (aktuell {@value #CURRENT_SCHEMA_VERSION})
 * @param id            technische Kennung
 * @param title         Titel des Videos
 * @param language      Sprache als ISO-Code (z. B. "de")
 * @param genre         Genre (z. B. "comedy")
 * @param logline       Ein-Satz-Zusammenfassung (optional)
 * @param characters    mitspielende Figuren
 * @param scenes        Szenen in Abspielreihenfolge
 */
public record Story(
        int schemaVersion,
        String id,
        String title,
        String language,
        String genre,
        String logline,
        List<CastMember> characters,
        List<Scene> scenes,
        AnimationStyle style) {

    public static final int CURRENT_SCHEMA_VERSION = 1;

    public Story {
        characters = characters == null ? List.of() : List.copyOf(characters);
        scenes = scenes == null ? List.of() : List.copyOf(scenes);
    }

    /** Ohne Zeichenstil (Standard: {@link AnimationStyle#MODERN}). */
    public Story(int schemaVersion, String id, String title, String language, String genre, String logline,
                 List<CastMember> characters, List<Scene> scenes) {
        this(schemaVersion, id, title, language, genre, logline, characters, scenes, null);
    }

    /** Zeichenstil; ohne Angabe {@link AnimationStyle#MODERN}. */
    public AnimationStyle styleOrDefault() {
        return style == null ? AnimationStyle.MODERN : style;
    }

    public Story withScenes(List<Scene> newScenes) {
        return new Story(schemaVersion, id, title, language, genre, logline, characters, newScenes, style);
    }

    public Story withStyle(AnimationStyle newStyle) {
        return new Story(schemaVersion, id, title, language, genre, logline, characters, scenes, newStyle);
    }

    public Optional<CastMember> character(String characterId) {
        return characters.stream().filter(c -> c.id().equals(characterId)).findFirst();
    }

    /** Anzahl aller Dialogzeilen über alle Szenen. */
    public int lineCount() {
        return scenes.stream().mapToInt(s -> s.lines().size()).sum();
    }

    /** Anzahl gesprochener Wörter (nur Dialogtexte). */
    public int wordCount() {
        return scenes.stream().flatMap(s -> s.lines().stream())
                .mapToInt(l -> l.text().isBlank() ? 0 : l.text().strip().split("\\s+").length).sum();
    }
}
