package de.acf.ai;

import java.util.List;
import java.util.Map;

/**
 * Anfrage an einen {@link TextProvider}.
 *
 * @param purpose    Zweck für Kostenaufstellung und Log (z. B. "Story-Entwurf"); nie Inhalte
 * @param system     Systemanweisung
 * @param messages   Gesprächsverlauf, letzte Nachricht vom Nutzer
 * @param maxTokens  Obergrenze der Ausgabe-Tokens
 * @param jsonSchema JSON-Schema, das die Antwort erfüllen muss (optional, {@code null} = freier Text)
 */
public record TextRequest(String purpose, String system, List<ChatMessage> messages, int maxTokens,
                          Map<String, Object> jsonSchema) {

    public TextRequest {
        messages = List.copyOf(messages);
        if (messages.isEmpty() || messages.get(messages.size() - 1).role() != ChatMessage.Role.USER) {
            throw new IllegalArgumentException("Die letzte Nachricht muss vom Nutzer stammen.");
        }
    }
}
