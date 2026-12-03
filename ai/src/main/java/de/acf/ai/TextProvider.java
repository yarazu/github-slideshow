package de.acf.ai;

import de.acf.core.task.CancellationToken;

/**
 * Anbieter für Texterzeugung mit einem Sprachmodell.
 * Erste Implementierung: {@link de.acf.ai.anthropic.AnthropicTextProvider}.
 */
public interface TextProvider {

    /** Anzeigename, z. B. "Anthropic Claude (claude-opus-5-5)". */
    String name();

    /**
     * Sendet die Anfrage und wartet auf die vollständige Antwort.
     *
     * @throws AiException bei jedem Fehler, mit verständlicher Meldung
     * @throws de.acf.core.task.CancelledException wenn {@code token} abgebrochen wurde
     */
    TextResponse complete(TextRequest request, CancellationToken token);
}
