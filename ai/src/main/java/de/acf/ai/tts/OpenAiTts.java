package de.acf.ai.tts;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.openai.client.OpenAIClientAsync;
import com.openai.client.okhttp.OpenAIOkHttpClientAsync;
import com.openai.core.http.HttpResponse;
import com.openai.errors.OpenAIIoException;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.audio.speech.SpeechCreateParams;
import de.acf.ai.AiException;
import de.acf.ai.AiException.Kind;
import de.acf.core.task.CancellationToken;
import de.acf.core.task.CancelledException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Sprachausgabe mit OpenAI über das offizielle Java-SDK ({@code com.openai:openai-java}).
 * Quellen (Stand 2026-12-11):
 * <ul>
 *   <li>{@code POST /v1/audio/speech} mit {@code model, input (max. 4096 Zeichen), voice, instructions,
 *       response_format (pcm = 24 kHz, 16 Bit, mono, little-endian, ohne Kopf), speed (0,25–4),
 *       stream_format (sse nicht für tts-1/tts-1-hd)}; SSE-Ereignisse {@code speech.audio.delta}
 *       ({@code audio} Base64) und {@code speech.audio.done} ({@code usage.input_tokens/output_tokens}) –
 *       https://github.com/openai/openai-openapi (openapi.yaml, createSpeech) und
 *       https://developers.openai.com/api/docs/guides/text-to-speech</li>
 *   <li>Keine Zeitmarken je Wort/Zeichen in der Antwort (nur Audio bzw. die beiden Ereignisse)</li>
 *   <li><b>Abschaltung</b>: tts-1, tts-1-hd und gpt-4o-mini-tts am 2027-01-06, Ersatz laut OpenAI
 *       gpt-realtime-2.1-mini über die Realtime API – https://developers.openai.com/api/docs/deprecations</li>
 *   <li>Schlüsseltest: {@code GET /v1/models/{model}} (kostenlos)</li>
 * </ul>
 */
public final class OpenAiTts implements TtsProvider {

    public static final String ID = "openai";
    public static final String DEFAULT_BASE_URL = "https://api.openai.com/v1";
    public static final String DEFAULT_MODEL = "gpt-4o-mini-tts";
    /** Abschaltdatum der Speech-Modelle laut https://developers.openai.com/api/docs/deprecations. */
    public static final String SHUTDOWN_DATE = "2027-01-06";
    /** Eingebaute Stimmen laut Text-to-Speech-Guide (tts-1/tts-1-hd nur die ersten neun ohne ballad, verse). */
    public static final List<String> VOICES = List.of("marin", "cedar", "alloy", "ash", "ballad", "coral", "echo",
            "fable", "nova", "onyx", "sage", "shimmer", "verse");
    static final int PCM_RATE = 24_000;
    static final String KEY_HINT = "Bitte Schlüssel unter „Integrationen“ prüfen (https://platform.openai.com/api-keys).";

    private static final Logger LOG = LoggerFactory.getLogger(OpenAiTts.class);
    private static final ObjectMapper JSON = JsonMapper.builder().build();

    /** Einstellungen. */
    public record Settings(String apiKey, String baseUrl, String model, Duration timeout, int maxRetries) {

        public Settings {
            if (apiKey == null || apiKey.isBlank()) {
                throw new IllegalArgumentException("Kein OpenAI-Schlüssel angegeben.");
            }
            baseUrl = baseUrl == null || baseUrl.isBlank() ? DEFAULT_BASE_URL : baseUrl.replaceAll("/+$", "");
            model = model == null || model.isBlank() ? DEFAULT_MODEL : model;
            timeout = timeout == null ? Duration.ofSeconds(120) : timeout;
        }

        public static Settings of(String apiKey) {
            return new Settings(apiKey, null, null, null, 2);
        }
    }

    private final Settings settings;
    private final OpenAIClientAsync client;

    public OpenAiTts(Settings settings) {
        this.settings = settings;
        this.client = OpenAIOkHttpClientAsync.builder()
                .apiKey(settings.apiKey())
                .baseUrl(settings.baseUrl())
                .timeout(settings.timeout())
                .maxRetries(settings.maxRetries())
                .build();
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "OpenAI";
    }

    @Override
    public String model() {
        return settings.model();
    }

    /** SSE (mit Verbrauchsangabe) geht laut Spezifikation nicht mit tts-1/tts-1-hd. */
    boolean streamsEvents() {
        return !settings.model().startsWith("tts-1");
    }

    @Override
    public TtsResult synthesize(TtsRequest request, CancellationToken token) {
        String text = request.text().replaceAll("\\s+", " ").strip();
        if (text.length() > 4096) {
            throw new AiException(Kind.BAD_REQUEST, "Der Text ist für OpenAI zu lang (höchstens 4096 Zeichen).");
        }
        SpeechCreateParams params = SpeechCreateParams.builder()
                .model(settings.model())
                .voice(request.voiceId())
                .input(text)
                .responseFormat(SpeechCreateParams.ResponseFormat.PCM)
                .speed(Math.max(0.25, Math.min(4.0, request.speed())))
                .streamFormat(streamsEvents() ? SpeechCreateParams.StreamFormat.SSE
                        : SpeechCreateParams.StreamFormat.AUDIO)
                .build();
        long started = System.nanoTime();
        Long inputTokens = null;
        Long outputTokens = null;
        byte[] pcm;
        try (HttpResponse response = await(client.audio().speech().create(params), token)) {
            if (streamsEvents()) {
                ByteArrayOutputStream audio = new ByteArrayOutputStream();
                long[] usage = readEvents(response.body(), audio, token);
                pcm = audio.toByteArray();
                if (usage != null) {
                    inputTokens = usage[0];
                    outputTokens = usage[1];
                }
            } else {
                pcm = readAll(response.body(), token);
            }
        } catch (IOException e) {
            throw TtsHttp.network("OpenAI", e);
        }
        double seconds = (System.nanoTime() - started) / 1e9;
        if (pcm.length < 2) {
            throw new AiException(Kind.INCOMPLETE, "OpenAI hat keine Audiodaten geliefert.");
        }
        Path file = request.output().resolveSibling(request.output().getFileName() + ".wav");
        writeWav(file, pcm);
        LOG.info("OpenAI-Sprachausgabe: {} Zeichen in {} s, Modell {}", text.length(),
                String.format(Locale.ROOT, "%.1f", seconds), settings.model());
        return new TtsResult(file, null, new TtsUsage(ID, settings.model(), text.length(), inputTokens,
                outputTokens, seconds));
    }

    /**
     * Liest {@code data: …}-Zeilen: Audio-Stücke werden angehängt.
     *
     * @return {input_tokens, output_tokens} aus {@code speech.audio.done} oder {@code null}
     */
    static long[] readEvents(InputStream body, OutputStream audio, CancellationToken token) throws IOException {
        long[] usage = null;
        BufferedReader reader = new BufferedReader(new InputStreamReader(body, StandardCharsets.UTF_8));
        String line;
        while ((line = reader.readLine()) != null) {
            token.throwIfCancelled();
            if (!line.startsWith("data:")) {
                continue;
            }
            String data = line.substring(5).strip();
            if (data.isEmpty() || "[DONE]".equals(data)) {
                continue;
            }
            JsonNode event = JSON.readTree(data);
            switch (event.path("type").asText()) {
                case "speech.audio.delta" -> audio.write(Base64.getDecoder().decode(event.path("audio").asText("")));
                case "speech.audio.done" -> usage = new long[] {event.path("usage").path("input_tokens").asLong(),
                        event.path("usage").path("output_tokens").asLong()};
                default -> {
                    // andere Ereignisse sind für uns ohne Bedeutung
                }
            }
        }
        return usage;
    }

    private static byte[] readAll(InputStream body, CancellationToken token) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16384];
        int read;
        while ((read = body.read(buffer)) != -1) {
            token.throwIfCancelled();
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    /** Schreibt rohe PCM-Daten (24 kHz, 16 Bit, mono, little-endian) als WAV-Datei. */
    static void writeWav(Path file, byte[] pcm) {
        int length = pcm.length - (pcm.length % 2);
        ByteBuffer header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        header.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + length)
                .put("WAVE".getBytes(StandardCharsets.US_ASCII))
                .put("fmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16).putShort((short) 1).putShort((short) 1)
                .putInt(PCM_RATE).putInt(PCM_RATE * 2).putShort((short) 2).putShort((short) 16)
                .put("data".getBytes(StandardCharsets.US_ASCII)).putInt(length);
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            try (OutputStream out = Files.newOutputStream(file)) {
                out.write(header.array());
                out.write(pcm, 0, length);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Audiodatei konnte nicht gespeichert werden: " + file, e);
        }
    }

    @Override
    public List<TtsVoice> voices(CancellationToken token) {
        boolean classic = settings.model().startsWith("tts-1");
        return VOICES.stream()
                .filter(v -> !classic || !List.of("ballad", "verse", "marin", "cedar").contains(v))
                .map(v -> new TtsVoice(v, v, v.equals("marin") || v.equals("cedar")
                        ? "laut OpenAI beste Qualität" : "")).toList();
    }

    @Override
    public String testConnection(CancellationToken token) {
        long started = System.nanoTime();
        var model = await(client.models().retrieve(settings.model()), token);
        return String.format(Locale.GERMANY, "Verbindung OK: OpenAI-Modell %s erreichbar (%.1f s). Hinweis: Die "
                + "Sprachmodelle werden laut OpenAI am %s abgeschaltet.", model.id(),
                (System.nanoTime() - started) / 1e9, SHUTDOWN_DATE);
    }

    private <T> T await(CompletableFuture<T> future, CancellationToken token) {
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
            throw translate(e.getCause() == null ? e : e.getCause());
        }
    }

    static AiException translate(Throwable error) {
        Throwable cause = error;
        while (cause instanceof java.util.concurrent.CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof OpenAIServiceException service) {
            String message = null;
            try {
                JsonNode body = service.body().convert(JsonNode.class);
                if (body != null && body.path("error").path("message").isTextual()) {
                    message = body.path("error").path("message").asText();
                }
            } catch (RuntimeException ignored) {
                // Antwort ohne verwertbaren Fehlertext
            }
            LOG.info("OpenAI-Fehler HTTP {}", service.statusCode());
            return TtsHttp.status("OpenAI", service.statusCode(), message, KEY_HINT);
        }
        for (Throwable t = cause; t != null; t = t.getCause()) {
            if (t instanceof SocketTimeoutException || t instanceof java.io.InterruptedIOException) {
                return new AiException(Kind.TIMEOUT, "Zeitüberschreitung: OpenAI hat nicht rechtzeitig geantwortet.",
                        cause);
            }
        }
        if (cause instanceof OpenAIIoException || cause instanceof IOException) {
            return TtsHttp.network("OpenAI", cause);
        }
        return new AiException(Kind.SERVER, "Unerwarteter Fehler beim Aufruf von OpenAI: "
                + cause.getClass().getSimpleName(), cause);
    }

    @Override
    public void close() {
        client.close();
    }
}
