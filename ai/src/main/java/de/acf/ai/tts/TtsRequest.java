package de.acf.ai.tts;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Eine Sprachaufnahme.
 *
 * @param voiceId  Stimme beim Anbieter
 * @param text     gesprochener Text
 * @param language Sprache (ISO 639-1, z. B. "de")
 * @param speed    Sprechtempo (1.0 = normal)
 * @param output   Zieldatei ohne Endung; der Anbieter hängt die passende Endung an
 */
public record TtsRequest(String voiceId, String text, String language, double speed, Path output) {

    public TtsRequest {
        Objects.requireNonNull(voiceId, "voiceId");
        Objects.requireNonNull(output, "output");
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Leerer Text kann nicht gesprochen werden.");
        }
        if (!(speed > 0)) {
            throw new IllegalArgumentException("Das Sprechtempo muss größer als 0 sein.");
        }
    }
}
