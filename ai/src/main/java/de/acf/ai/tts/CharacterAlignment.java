package de.acf.ai.tts;

import java.util.List;

/**
 * Zeitmarken je Zeichen einer Sprachaufnahme (Sekunden ab Beginn der Aufnahme), wie sie
 * ElevenLabs bei {@code /with-timestamps} liefert.
 */
public record CharacterAlignment(List<String> characters, List<Double> starts, List<Double> ends) {

    public CharacterAlignment {
        characters = List.copyOf(characters);
        starts = List.copyOf(starts);
        ends = List.copyOf(ends);
        if (characters.size() != starts.size() || characters.size() != ends.size()) {
            throw new IllegalArgumentException("Zeitmarken unvollständig: " + characters.size() + " Zeichen, "
                    + starts.size() + " Anfangs- und " + ends.size() + " Endzeiten.");
        }
    }

    public int size() {
        return characters.size();
    }

    /** Text aus allen Zeichen. */
    public String text() {
        return String.join("", characters);
    }
}
