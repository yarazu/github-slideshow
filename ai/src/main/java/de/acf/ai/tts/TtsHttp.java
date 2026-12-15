package de.acf.ai.tts;

import de.acf.ai.AiException;
import de.acf.ai.AiException.Kind;
import de.acf.core.task.CancellationToken;
import de.acf.core.task.CancelledException;

import java.io.IOException;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** HTTP-Hilfen der TTS-Anbieter: abbrechbare Anfragen und verständliche Fehlermeldungen. */
final class TtsHttp {

    private TtsHttp() {
    }

    /** Sendet eine Anfrage; bricht ab, sobald {@code token} abgebrochen wird. */
    static <T> HttpResponse<T> send(HttpClient client, HttpRequest request, HttpResponse.BodyHandler<T> handler,
                                    String provider, CancellationToken token) {
        token.throwIfCancelled();
        CompletableFuture<HttpResponse<T>> future = client.sendAsync(request, handler);
        try {
            while (true) {
                try {
                    return future.get(200, TimeUnit.MILLISECONDS);
                } catch (TimeoutException e) {
                    if (token.isCancelled()) {
                        future.cancel(true);
                        throw new CancelledException();
                    }
                }
            }
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new CancelledException();
        } catch (ExecutionException e) {
            throw network(provider, e.getCause() == null ? e : e.getCause());
        }
    }

    static AiException network(String provider, Throwable cause) {
        for (Throwable t = cause; t != null; t = t.getCause()) {
            if (t instanceof HttpTimeoutException) {
                return new AiException(Kind.TIMEOUT, "Zeitüberschreitung: " + provider + " hat nicht rechtzeitig "
                        + "geantwortet.", cause);
            }
            if (t instanceof UnknownHostException) {
                return new AiException(Kind.NETWORK, provider + " ist nicht erreichbar (Name nicht auflösbar). "
                        + "Bitte Internetverbindung und Proxy prüfen.", cause);
            }
        }
        if (cause instanceof ConnectException || cause instanceof IOException) {
            return new AiException(Kind.NETWORK, "Keine Verbindung zu " + provider + ". Bitte Internetverbindung "
                    + "und Proxy prüfen.", cause);
        }
        return new AiException(Kind.SERVER, "Unerwarteter Fehler beim Aufruf von " + provider + ": "
                + cause.getClass().getSimpleName(), cause);
    }

    /** Verständliche Meldung für einen HTTP-Fehlerstatus. */
    static AiException status(String provider, int status, String apiMessage, String keyHint) {
        String detail = apiMessage == null || apiMessage.isBlank() ? "" : " Meldung der API: " + shorten(apiMessage);
        return switch (status) {
            case 401 -> new AiException(Kind.AUTHENTICATION, "Der " + provider + "-Schlüssel wurde abgelehnt (HTTP 401). "
                    + keyHint + detail);
            case 402 -> new AiException(Kind.BILLING, "Abrechnungsproblem beim " + provider + "-Konto (HTTP 402), "
                    + "z. B. kein Guthaben." + detail);
            case 403 -> new AiException(Kind.PERMISSION, "Der " + provider + "-Schlüssel hat keine Berechtigung für "
                    + "diese Anfrage (HTTP 403)." + detail);
            case 404 -> new AiException(Kind.BAD_REQUEST, "Nicht gefunden bei " + provider + " (HTTP 404) – gibt "
                    + "es die Stimme bzw. das Modell?" + detail);
            case 408, 504 -> new AiException(Kind.TIMEOUT, "Zeitüberschreitung bei " + provider + " (HTTP " + status
                    + ")." + detail);
            case 429 -> new AiException(Kind.RATE_LIMIT, "Zu viele Anfragen oder Kontingent erschöpft bei " + provider
                    + " (HTTP 429)." + detail);
            default -> status >= 500
                    ? new AiException(Kind.SERVER, "Serverfehler bei " + provider + " (HTTP " + status + ")." + detail)
                    : new AiException(Kind.BAD_REQUEST, provider + " hat die Anfrage abgelehnt (HTTP " + status + ")."
                    + detail);
        };
    }

    static String shorten(String text) {
        String clean = text.replaceAll("\\s+", " ").strip();
        return clean.length() > 300 ? clean.substring(0, 300) + "…" : clean;
    }
}
