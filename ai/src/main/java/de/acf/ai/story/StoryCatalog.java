package de.acf.ai.story;

import java.util.List;

/**
 * Was die Render-Pipeline darstellen kann: Figuren-Presets, Hintergründe und Elemente.
 * Der Story-Prompt und das JSON-Schema werden daraus erzeugt, damit Claude nur
 * Verfügbares verwendet.
 *
 * @param language    Sprache der Dialoge (ISO-Code; Stimmen gibt es derzeit nur für "de")
 * @param characters  verfügbare Figuren-Presets
 * @param backgrounds verfügbare Hintergründe
 * @param props       verfügbare Elemente (z. B. "portal")
 */
public record StoryCatalog(String language, List<Option> characters, List<Option> backgrounds,
                           List<Option> props) {

    /** Ein wählbarer Eintrag mit Kennung und kurzer Beschreibung für den Prompt. */
    public record Option(String id, String description) {
    }

    public StoryCatalog {
        characters = List.copyOf(characters);
        backgrounds = List.copyOf(backgrounds);
        props = List.copyOf(props);
    }

    /** Gleicher Katalog mit anderen Figuren. */
    public StoryCatalog withCharacters(List<Option> newCharacters) {
        return new StoryCatalog(language, newCharacters, backgrounds, props);
    }

    public List<String> characterIds() {
        return characters.stream().map(Option::id).toList();
    }

    public List<String> backgroundIds() {
        return backgrounds.stream().map(Option::id).toList();
    }

    public List<String> propIds() {
        return props.stream().map(Option::id).toList();
    }
}
