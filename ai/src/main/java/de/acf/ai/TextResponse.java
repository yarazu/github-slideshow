package de.acf.ai;

/**
 * Antwort eines {@link TextProvider}.
 *
 * @param text    Text der Antwort (bei JSON-Schema: das JSON)
 * @param usage   gemeldeter Verbrauch
 * @param seconds Dauer des Aufrufs in Sekunden
 */
public record TextResponse(String text, TokenUsage usage, double seconds) {
}
