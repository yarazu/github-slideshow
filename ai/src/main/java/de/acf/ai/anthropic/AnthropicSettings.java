package de.acf.ai.anthropic;

import de.acf.ai.key.ApiKeys;

import java.time.Duration;

/**
 * Einstellungen für den Anthropic-Zugang. Der Schlüssel wird nie geloggt;
 * {@link #toString()} zeigt ihn nur maskiert.
 *
 * @param apiKey     Anthropic-API-Schlüssel
 * @param baseUrl    Basis-Adresse der API (Standard {@value #DEFAULT_BASE_URL}; in Tests ein Mock-Server)
 * @param model      Modell-ID, z. B. {@value #DEFAULT_MODEL}
 * @param timeout    Zeitlimit je Anfrage
 * @param maxRetries automatische Wiederholungen des SDK bei Verbindungsfehlern, 408, 409, 429, 5xx
 * @param effort     Aufwandsstufe {@code low|medium|high|xhigh|max}
 */
public record AnthropicSettings(String apiKey, String baseUrl, String model, Duration timeout, int maxRetries,
                                String effort) {

    /** Offizielle API-Adresse (https://platform.claude.com/docs/en/api/overview). */
    public static final String DEFAULT_BASE_URL = "https://api.anthropic.com";
    /** Standardmodell; Modell-IDs: https://platform.claude.com/docs/en/about-claude/models/overview */
    public static final String DEFAULT_MODEL = "claude-opus-5-5";
    public static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(10);
    public static final int DEFAULT_MAX_RETRIES = 2;
    public static final String DEFAULT_EFFORT = "medium";

    public AnthropicSettings {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("Kein API-Schlüssel angegeben.");
        }
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("Kein Modell angegeben.");
        }
        baseUrl = baseUrl == null || baseUrl.isBlank() ? DEFAULT_BASE_URL : baseUrl;
        timeout = timeout == null ? DEFAULT_TIMEOUT : timeout;
        effort = effort == null || effort.isBlank() ? DEFAULT_EFFORT : effort;
    }

    public static AnthropicSettings defaults(String apiKey, String model) {
        return new AnthropicSettings(apiKey, DEFAULT_BASE_URL, model == null ? DEFAULT_MODEL : model,
                DEFAULT_TIMEOUT, DEFAULT_MAX_RETRIES, DEFAULT_EFFORT);
    }

    @Override
    public String toString() {
        return "AnthropicSettings[apiKey=" + ApiKeys.mask(apiKey) + ", baseUrl=" + baseUrl + ", model=" + model
                + ", timeout=" + timeout + ", maxRetries=" + maxRetries + ", effort=" + effort + "]";
    }
}
