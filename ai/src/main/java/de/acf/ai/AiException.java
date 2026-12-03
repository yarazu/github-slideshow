package de.acf.ai;

import de.acf.core.AcfException;

/** Fehler bei einem KI-Aufruf mit verständlicher Meldung und Fehlerart für die Oberfläche. */
public final class AiException extends AcfException {

    /** Art des Fehlers; bestimmt, ob ein erneuter Versuch sinnvoll ist. */
    public enum Kind {
        /** Kein Schlüssel vorhanden. */
        NO_KEY,
        /** Schlüssel ungültig oder widerrufen (HTTP 401). */
        AUTHENTICATION,
        /** Schlüssel gültig, aber ohne Berechtigung, z. B. für das Modell (HTTP 403). */
        PERMISSION,
        /** Guthaben/Abrechnung (HTTP 402) oder Ausgabenlimit. */
        BILLING,
        /** Zu viele Anfragen (HTTP 429). */
        RATE_LIMIT,
        /** Anbieter überlastet (HTTP 529) oder Serverfehler (5xx). */
        SERVER,
        /** Anfrage ungültig (HTTP 400/404/413/422), z. B. unbekanntes Modell. */
        BAD_REQUEST,
        /** Zeitüberschreitung. */
        TIMEOUT,
        /** Keine Verbindung (DNS, Proxy, Netzwerk). */
        NETWORK,
        /** Das Modell hat die Anfrage abgelehnt (stop_reason "refusal"). */
        REFUSAL,
        /** Antwort abgeschnitten (stop_reason "max_tokens") oder ohne Text. */
        INCOMPLETE,
        /** Antwort ist kein gültiges Story-JSON bzw. verletzt Regeln (auch nach erneuter Anfrage). */
        INVALID_OUTPUT
    }

    private final Kind kind;
    private final transient TextResponse response;

    public AiException(Kind kind, String message) {
        this(kind, message, (TextResponse) null);
    }

    public AiException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
        this.response = null;
    }

    /**
     * Fehler nach einer Antwort, für die bereits Tokens berechnet wurden (z. B. abgeschnittene
     * Antwort); die Kostenerfassung verbucht den Verbrauch über {@link #response()}.
     */
    public AiException(Kind kind, String message, TextResponse response) {
        super(message);
        this.kind = kind;
        this.response = response;
    }

    public Kind kind() {
        return kind;
    }

    public java.util.Optional<TextResponse> response() {
        return java.util.Optional.ofNullable(response);
    }
}
