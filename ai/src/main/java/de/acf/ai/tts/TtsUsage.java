package de.acf.ai.tts;

/**
 * Verbrauch einer Sprachaufnahme.
 *
 * @param provider     Anbieter, z. B. "elevenlabs"
 * @param model        Modell
 * @param characters   gesprochene Zeichen (Grundlage der zeichenbasierten Abrechnung)
 * @param inputTokens  Text-Tokens, falls der Anbieter sie meldet, sonst {@code null}
 * @param outputTokens Audio-Tokens, falls der Anbieter sie meldet, sonst {@code null}
 * @param seconds      Dauer der Anfrage
 */
public record TtsUsage(String provider, String model, int characters, Long inputTokens, Long outputTokens,
                       double seconds) {
}
