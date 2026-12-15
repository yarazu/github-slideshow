package de.acf.ai.tts;

import de.acf.core.task.CancellationToken;

import java.util.List;

/**
 * Cloud-Sprachausgabe (ElevenLabs, OpenAI). Die Offline-Stimme Piper wird in der
 * Render-Pipeline angebunden und ist immer der Fallback.
 */
public interface TtsProvider extends AutoCloseable {

    /** Kennung wie in der Figur, z. B. "elevenlabs" (Teil von {@code cloudVoice = "elevenlabs:<stimme>"}). */
    String id();

    /** Anzeigename, z. B. "ElevenLabs". */
    String displayName();

    /** Verwendetes Modell (für Kosten und Protokoll). */
    String model();

    /**
     * Spricht einen Text und speichert die Aufnahme in {@code request.output()}.
     *
     * @throws de.acf.ai.AiException mit verständlicher Meldung bei Fehlern des Anbieters
     * @throws de.acf.core.task.CancelledException bei Abbruch
     */
    TtsResult synthesize(TtsRequest request, CancellationToken token);

    /** Verfügbare Stimmen (kann eine Anfrage an den Anbieter sein). */
    List<TtsVoice> voices(CancellationToken token);

    /** Prüft den Schlüssel mit einer kostenlosen Anfrage; liefert eine kurze Erfolgsmeldung. */
    String testConnection(CancellationToken token);

    @Override
    default void close() {
    }
}
