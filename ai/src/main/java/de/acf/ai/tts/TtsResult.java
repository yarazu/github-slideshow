package de.acf.ai.tts;

import java.nio.file.Path;

/**
 * Ergebnis einer Sprachaufnahme.
 *
 * @param audio     Audiodatei (WAV oder MP3)
 * @param alignment Zeitmarken je Zeichen, falls der Anbieter sie liefert, sonst {@code null}
 * @param usage     Verbrauch für die Kostenerfassung
 */
public record TtsResult(Path audio, CharacterAlignment alignment, TtsUsage usage) {
}
