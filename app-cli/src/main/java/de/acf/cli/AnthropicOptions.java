package de.acf.cli;

import de.acf.ai.anthropic.AnthropicSettings;
import picocli.CommandLine.Option;

import java.time.Duration;

/** Optionen für den Zugang zu Claude (gemeinsam für 'generieren' und 'schluessel pruefen'). */
final class AnthropicOptions {

    @Option(names = "--modell", paramLabel = "ID", defaultValue = AnthropicSettings.DEFAULT_MODEL,
            description = "Claude-Modell (Standard: ${DEFAULT-VALUE})")
    String model;

    @Option(names = "--zeitlimit", paramLabel = "SEKUNDEN", defaultValue = "600",
            description = "Zeitlimit je Anfrage an Claude (Standard: ${DEFAULT-VALUE})")
    int timeoutSeconds;

    /** Nur für Tests mit einem Mock-Server; im Normalbetrieb immer die offizielle Adresse. */
    @Option(names = "--api-url", hidden = true, defaultValue = AnthropicSettings.DEFAULT_BASE_URL)
    String baseUrl;

    /** Wiederholungen des SDK (Tests setzen 0). */
    @Option(names = "--api-wiederholungen", hidden = true, defaultValue = "" + AnthropicSettings.DEFAULT_MAX_RETRIES)
    int maxRetries;

    AnthropicSettings settings(String apiKey, String effort) {
        if (timeoutSeconds < 1) {
            throw new IllegalArgumentException("--zeitlimit muss mindestens 1 Sekunde sein.");
        }
        return new AnthropicSettings(apiKey, baseUrl, model, Duration.ofSeconds(timeoutSeconds), maxRetries, effort);
    }
}
