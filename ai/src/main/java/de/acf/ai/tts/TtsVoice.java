package de.acf.ai.tts;

/** Eine Stimme eines Anbieters. */
public record TtsVoice(String id, String name, String description) {

    @Override
    public String toString() {
        return description == null || description.isBlank() ? name : name + " – " + description;
    }
}
