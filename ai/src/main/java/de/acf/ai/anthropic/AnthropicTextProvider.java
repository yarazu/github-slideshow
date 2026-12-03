package de.acf.ai.anthropic;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.JsonOutputFormat;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.Usage;
import com.anthropic.models.models.ModelInfo;
import de.acf.ai.AiException;
import de.acf.ai.AiException.Kind;
import de.acf.ai.ChatMessage;
import de.acf.ai.TextProvider;
import de.acf.ai.TextRequest;
import de.acf.ai.TextResponse;
import de.acf.ai.TokenUsage;
import de.acf.core.task.CancellationToken;
import de.acf.core.task.CancelledException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

/**
 * Texterzeugung mit Claude über das offizielle Anthropic-Java-SDK
 * (com.anthropic:anthropic-java, https://platform.claude.com/docs/en/api/sdks/java).
 *
 * <ul>
 *   <li>Messages API {@code POST /v1/messages}: https://platform.claude.com/docs/en/api/messages</li>
 *   <li>Strukturierte Ausgabe {@code output_config.format} (JSON-Schema):
 *       https://platform.claude.com/docs/en/build-with-claude/structured-outputs</li>
 *   <li>Aufwand {@code output_config.effort}; Claude Opus 5.5 denkt immer adaptiv, deshalb wird
 *       {@code thinking} nicht gesetzt.</li>
 *   <li>Verbindungstest über {@code GET /v1/models/{id}} (verbraucht keine Tokens):
 *       https://platform.claude.com/docs/en/api/models</li>
 *   <li>Fehlerarten: https://platform.claude.com/docs/en/api/errors</li>
 * </ul>
 *
 * Der Client wird ausdrücklich konfiguriert (kein {@code fromEnv()}), damit keine fremden
 * Umgebungsvariablen wie {@code ANTHROPIC_BASE_URL} unbemerkt greifen.
 */
public final class AnthropicTextProvider implements TextProvider, AutoCloseable {

    public static final String PROVIDER = "anthropic";
    private static final Logger LOG = LoggerFactory.getLogger(AnthropicTextProvider.class);
    private static final long POLL_MILLIS = 200;

    private final AnthropicSettings settings;
    private final AnthropicClient client;

    public AnthropicTextProvider(AnthropicSettings settings) {
        this.settings = settings;
        this.client = AnthropicOkHttpClient.builder()
                .apiKey(settings.apiKey())
                .baseUrl(settings.baseUrl())
                .timeout(settings.timeout())
                .maxRetries(settings.maxRetries())
                .build();
    }

    public AnthropicSettings settings() {
        return settings;
    }

    @Override
    public String name() {
        return "Anthropic Claude (" + settings.model() + ")";
    }

    /** Ergebnis des Verbindungstests. */
    public record ConnectionCheck(String modelId, String displayName, double seconds) {
    }

    /**
     * Prüft Schlüssel und Modell mit {@code GET /v1/models/{id}}. Kostet keine Tokens.
     *
     * @throws AiException mit verständlicher Meldung, wenn die Prüfung fehlschlägt
     */
    public ConnectionCheck testConnection(CancellationToken token) {
        long started = System.nanoTime();
        ModelInfo info = await(client.async().models().retrieve(settings.model()), token);
        double seconds = (System.nanoTime() - started) / 1e9;
        LOG.info("Verbindungstest Anthropic erfolgreich: Modell {} ({} s)", info.id(),
                String.format(Locale.ROOT, "%.2f", seconds));
        return new ConnectionCheck(info.id(), info.displayName(), seconds);
    }

    @Override
    public TextResponse complete(TextRequest request, CancellationToken token) {
        token.throwIfCancelled();
        MessageCreateParams.Builder params = MessageCreateParams.builder()
                .model(settings.model())
                .maxTokens(request.maxTokens())
                .system(request.system());
        for (ChatMessage message : request.messages()) {
            if (message.role() == ChatMessage.Role.USER) {
                params.addUserMessage(message.text());
            } else {
                params.addAssistantMessage(message.text());
            }
        }
        OutputConfig.Builder output = OutputConfig.builder().effort(OutputConfig.Effort.of(settings.effort()));
        if (request.jsonSchema() != null) {
            JsonOutputFormat.Schema.Builder schema = JsonOutputFormat.Schema.builder();
            for (Map.Entry<String, Object> entry : request.jsonSchema().entrySet()) {
                schema.putAdditionalProperty(entry.getKey(), JsonValue.from(entry.getValue()));
            }
            output.format(JsonOutputFormat.builder().schema(schema.build()).build());
        }
        params.outputConfig(output.build());

        long started = System.nanoTime();
        LOG.info("Anthropic-Aufruf '{}' mit Modell {} gestartet", request.purpose(), settings.model());
        Message message = await(client.async().messages().create(params.build()), token);
        double seconds = (System.nanoTime() - started) / 1e9;

        Usage usage = message.usage();
        TokenUsage tokens = new TokenUsage(PROVIDER, message.model().asString(), usage.inputTokens(),
                usage.outputTokens(), usage.cacheCreationInputTokens().orElse(0L),
                usage.cacheReadInputTokens().orElse(0L));
        StopReason stop = message.stopReason().orElse(null);
        LOG.info("Anthropic-Aufruf '{}' beendet: {} s, {} Eingabe-/{} Ausgabe-Tokens, stop_reason={}",
                request.purpose(), String.format(Locale.ROOT, "%.1f", seconds), tokens.inputTokens(),
                tokens.outputTokens(), stop);
        String text = message.content().stream()
                .flatMap(block -> block.text().stream())
                .map(textBlock -> textBlock.text())
                .collect(Collectors.joining());
        TextResponse response = new TextResponse(text, tokens, seconds);
        if (StopReason.REFUSAL.equals(stop)) {
            throw new AiException(Kind.REFUSAL, "Claude hat die Anfrage abgelehnt (stop_reason "
                    + "\"refusal\"). Bitte Thema umformulieren.", response);
        }
        if (StopReason.MAX_TOKENS.equals(stop)) {
            throw new AiException(Kind.INCOMPLETE, "Die Antwort wurde nach " + request.maxTokens()
                    + " Ausgabe-Tokens abgeschnitten (stop_reason \"max_tokens\").", response);
        }
        if (text.isBlank()) {
            throw new AiException(Kind.INCOMPLETE, "Claude hat keinen Text geliefert (stop_reason "
                    + stop + ").", response);
        }
        return response;
    }

    /** Wartet auf das Ergebnis und bricht die HTTP-Anfrage ab, sobald {@code token} abgebrochen wird. */
    private static <T> T await(CompletableFuture<T> future, CancellationToken token) {
        try {
            while (true) {
                if (token.isCancelled()) {
                    future.cancel(true);
                    throw new CancelledException();
                }
                try {
                    return future.get(POLL_MILLIS, TimeUnit.MILLISECONDS);
                } catch (TimeoutException e) {
                    // weiter warten und Abbruch prüfen
                }
            }
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new CancelledException();
        } catch (ExecutionException e) {
            throw translate(e.getCause() == null ? e : e.getCause());
        }
    }

    /** Übersetzt SDK-Fehler in verständliche Meldungen (https://platform.claude.com/docs/en/api/errors). */
    static AiException translate(Throwable error) {
        Throwable cause = error;
        while (cause instanceof java.util.concurrent.CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof AiException ai) {
            return ai;
        }
        if (cause instanceof AnthropicServiceException service) {
            int status = service.statusCode();
            String detail = service.apiMessage().map(m -> " Meldung der API: " + shorten(m)).orElse("");
            String requestId = service.requestId().map(id -> " (request-id " + id + ")").orElse("");
            LOG.info("Anthropic-API-Fehler HTTP {}{}", status, requestId);
            String code = service.errorCode().orElse("");
            return switch (status) {
                case 401 -> new AiException(Kind.AUTHENTICATION, "Der Anthropic-Schlüssel wurde abgelehnt (HTTP 401). "
                        + "Bitte Schlüssel prüfen oder neu setzen (Desktop-App: Integrationen; Kommandozeile: "
                        + "acf schluessel setzen)." + detail, cause);
                case 402 -> new AiException(Kind.BILLING, "Abrechnungsproblem beim Anthropic-Konto (HTTP 402), z. B. "
                        + "kein Guthaben. Siehe https://platform.claude.com/settings/billing." + detail, cause);
                case 403 -> new AiException(Kind.PERMISSION, "Der Schlüssel hat keine Berechtigung für diese Anfrage "
                        + "(HTTP 403)." + detail, cause);
                case 404 -> new AiException(Kind.BAD_REQUEST, "Nicht gefunden (HTTP 404) – ist die Modell-ID richtig?"
                        + detail, cause);
                case 408, 504 -> new AiException(Kind.TIMEOUT, "Zeitüberschreitung bei der Anthropic-API (HTTP "
                        + status + ")." + detail, cause);
                case 429 -> "enforced_spend_limit_reached".equals(code)
                        ? new AiException(Kind.BILLING, "Das monatliche Ausgabenlimit des Anthropic-Kontos ist "
                        + "erreicht (HTTP 429)." + detail, cause)
                        : new AiException(Kind.RATE_LIMIT, "Zu viele Anfragen (HTTP 429) – bitte später erneut "
                        + "versuchen." + detail, cause);
                case 529 -> new AiException(Kind.SERVER, "Die Anthropic-API ist überlastet (HTTP 529) – bitte später "
                        + "erneut versuchen." + detail, cause);
                default -> status >= 500
                        ? new AiException(Kind.SERVER, "Serverfehler bei der Anthropic-API (HTTP " + status + ")."
                        + detail, cause)
                        : new AiException(Kind.BAD_REQUEST, "Die Anthropic-API hat die Anfrage abgelehnt (HTTP "
                        + status + ")." + detail, cause);
            };
        }
        if (isTimeout(cause)) {
            return new AiException(Kind.TIMEOUT, "Zeitüberschreitung: Die Anthropic-API hat nicht rechtzeitig "
                    + "geantwortet.", cause);
        }
        if (cause instanceof AnthropicIoException || cause instanceof java.io.IOException) {
            String what = hasCause(cause, UnknownHostException.class)
                    ? "Der Server ist nicht erreichbar (Name nicht auflösbar)."
                    : "Keine Verbindung zur Anthropic-API.";
            return new AiException(Kind.NETWORK, what + " Bitte Internetverbindung und Proxy prüfen.", cause);
        }
        return new AiException(Kind.SERVER, "Unerwarteter Fehler beim Aufruf der Anthropic-API: "
                + cause.getClass().getSimpleName(), cause);
    }

    private static boolean isTimeout(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof SocketTimeoutException || t instanceof java.net.http.HttpTimeoutException) {
                return true;
            }
            if (t instanceof InterruptedIOException && t.getMessage() != null
                    && t.getMessage().toLowerCase(Locale.ROOT).contains("timeout")) {
                return true;
            }
            if (t.getMessage() != null && t.getMessage().toLowerCase(Locale.ROOT).contains("timed out")) {
                return true;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return false;
    }

    private static boolean hasCause(Throwable error, Class<? extends Throwable> type) {
        for (Throwable t = error; t != null && t.getCause() != t; t = t.getCause()) {
            if (type.isInstance(t)) {
                return true;
            }
        }
        return false;
    }

    private static String shorten(String text) {
        return text.length() > 300 ? text.substring(0, 300) + "…" : text;
    }

    @Override
    public void close() {
        client.close();
    }
}
