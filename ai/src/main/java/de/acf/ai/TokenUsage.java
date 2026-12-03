package de.acf.ai;

/**
 * Verbrauch eines Aufrufs, wie ihn der Anbieter meldet.
 *
 * @param provider         Anbieter, z. B. "anthropic"
 * @param model            Modell-ID laut Antwort
 * @param inputTokens      Eingabe-Tokens (ohne Cache)
 * @param outputTokens     Ausgabe-Tokens (inkl. Denk-Tokens)
 * @param cacheWriteTokens in den Prompt-Cache geschriebene Tokens
 * @param cacheReadTokens  aus dem Prompt-Cache gelesene Tokens
 */
public record TokenUsage(String provider, String model, long inputTokens, long outputTokens,
                         long cacheWriteTokens, long cacheReadTokens) {
}
