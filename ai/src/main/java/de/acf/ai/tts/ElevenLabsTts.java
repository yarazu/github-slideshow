package de.acf.ai.tts;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.acf.ai.AiException;
import de.acf.ai.AiException.Kind;
import de.acf.core.task.CancellationToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;


/**
 * Sprachausgabe mit ElevenLabs über die REST-API (es gibt kein offizielles Java-SDK).
 * Quellen (Stand 2026-12-11):
 * <ul>
 *   <li>Endpunkt mit Zeitmarken: {@code POST /v1/text-to-speech/{voice_id}/with-timestamps},
 *       Antwort {@code audio_base64} + {@code alignment.characters / character_start_times_seconds /
 *       character_end_times_seconds} – https://elevenlabs.io/docs/api-reference/text-to-speech/convert-with-timestamps
 *       und offizielles Python-SDK {@code elevenlabs} 2.82.0 ({@code text_to_speech/raw_client.py})</li>
 *   <li>Stimmen: {@code GET /v1/voices} (Feld {@code voices[].voice_id, name, labels}); Schlüsseltest:
 *       {@code GET /v1/user}; Kopfzeile {@code xi-api-key} (SDK {@code core/client_wrapper.py})</li>
 *   <li>Ausgabeformat {@code mp3_44100_128} ist der Standard und in allen Tarifen erlaubt; PCM/WAV mit
 *       44,1 kHz erst ab „Pro“ (Doku-Seite oben)</li>
 *   <li>{@code language_code} wird von {@code eleven_multilingual_v2} nicht unterstützt (Doku-Seite oben)</li>
 * </ul>
 */
public final class ElevenLabsTts implements TtsProvider {

    public static final String ID = "elevenlabs";
    public static final String DEFAULT_BASE_URL = "https://api.elevenlabs.io";
    public static final String DEFAULT_MODEL = "eleven_multilingual_v2";
    /** Ausgabeformat (in allen Tarifen verfügbar). */
    static final String OUTPUT_FORMAT = "mp3_44100_128";
    /** Vorsichtige Grenzen für {@code voice_settings.speed} (die Doku nennt keinen Bereich; 1.0 = normal). */
    static final double MIN_SPEED = 0.7;
    static final double MAX_SPEED = 1.2;
    static final String KEY_HINT = "Bitte Schlüssel unter „Integrationen“ prüfen (https://elevenlabs.io/app/settings/api-keys).";

    private static final Logger LOG = LoggerFactory.getLogger(ElevenLabsTts.class);
    private static final ObjectMapper JSON = JsonMapper.builder().build();

    /** Einstellungen. */
    public record Settings(String apiKey, String baseUrl, String model, Duration timeout) {

        public Settings {
            if (apiKey == null || apiKey.isBlank()) {
                throw new IllegalArgumentException("Kein ElevenLabs-Schlüssel angegeben.");
            }
            baseUrl = baseUrl == null || baseUrl.isBlank() ? DEFAULT_BASE_URL : baseUrl.replaceAll("/+$", "");
            model = model == null || model.isBlank() ? DEFAULT_MODEL : model;
            timeout = timeout == null ? Duration.ofSeconds(120) : timeout;
        }

        public static Settings of(String apiKey) {
            return new Settings(apiKey, null, null, null);
        }
    }

    private final Settings settings;
    private final HttpClient http;

    public ElevenLabsTts(Settings settings) {
        this.settings = settings;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "ElevenLabs";
    }

    @Override
    public String model() {
        return settings.model();
    }

    @Override
    public TtsResult synthesize(TtsRequest request, CancellationToken token) {
        ObjectNode body = JSON.createObjectNode();
        String text = request.text().replaceAll("\\s+", " ").strip();
        body.put("text", text);
        body.put("model_id", settings.model());
        if (!settings.model().startsWith("eleven_multilingual_v2") && request.language() != null) {
            body.put("language_code", request.language());
        }
        double speed = Math.max(MIN_SPEED, Math.min(MAX_SPEED, request.speed()));
        if (Math.abs(speed - 1) > 1e-6) {
            body.putObject("voice_settings").put("speed", speed);
        }
        URI uri = URI.create(settings.baseUrl() + "/v1/text-to-speech/" + encode(request.voiceId())
                + "/with-timestamps?output_format=" + OUTPUT_FORMAT);
        HttpRequest http = HttpRequest.newBuilder(uri)
                .timeout(settings.timeout())
                .header("xi-api-key", settings.apiKey())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();
        long started = System.nanoTime();
        HttpResponse<String> response = TtsHttp.send(this.http, http,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8), "ElevenLabs", token);
        double seconds = (System.nanoTime() - started) / 1e9;
        if (response.statusCode() / 100 != 2) {
            LOG.info("ElevenLabs-Fehler HTTP {}", response.statusCode());
            throw TtsHttp.status("ElevenLabs", response.statusCode(), apiMessage(response.body()), KEY_HINT);
        }
        JsonNode root;
        try {
            root = JSON.readTree(response.body());
        } catch (IOException e) {
            throw new AiException(Kind.INVALID_OUTPUT, "ElevenLabs hat keine gültige Antwort geliefert (kein JSON).", e);
        }
        String audio = root.path("audio_base64").asText("");
        if (audio.isEmpty()) {
            throw new AiException(Kind.INCOMPLETE, "ElevenLabs hat keine Audiodaten geliefert.");
        }
        Path file = request.output().resolveSibling(request.output().getFileName() + ".mp3");
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.write(file, Base64.getDecoder().decode(audio));
        } catch (IOException e) {
            throw new UncheckedIOException("Audiodatei konnte nicht gespeichert werden: " + file, e);
        } catch (IllegalArgumentException e) {
            throw new AiException(Kind.INVALID_OUTPUT, "ElevenLabs hat ungültige Audiodaten geliefert.", e);
        }
        CharacterAlignment alignment = alignment(root.path("alignment"));
        LOG.info("ElevenLabs: {} Zeichen in {} s, Zeitmarken: {}", text.length(),
                String.format(Locale.ROOT, "%.1f", seconds), alignment != null);
        return new TtsResult(file, alignment, new TtsUsage(ID, settings.model(), text.length(), null, null,
                seconds));
    }

    static CharacterAlignment alignment(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        List<String> chars = new ArrayList<>();
        List<Double> starts = new ArrayList<>();
        List<Double> ends = new ArrayList<>();
        node.path("characters").forEach(c -> chars.add(c.asText()));
        node.path("character_start_times_seconds").forEach(v -> starts.add(v.asDouble()));
        node.path("character_end_times_seconds").forEach(v -> ends.add(v.asDouble()));
        if (chars.isEmpty() || chars.size() != starts.size() || chars.size() != ends.size()) {
            return null;
        }
        return new CharacterAlignment(chars, starts, ends);
    }

    @Override
    public List<TtsVoice> voices(CancellationToken token) {
        JsonNode root = get("/v1/voices", token);
        List<TtsVoice> voices = new ArrayList<>();
        for (JsonNode voice : root.path("voices")) {
            String id = voice.path("voice_id").asText("");
            if (id.isEmpty()) {
                continue;
            }
            List<String> labels = new ArrayList<>();
            voice.path("labels").properties().forEach(e -> labels.add(e.getValue().asText()));
            voices.add(new TtsVoice(id, voice.path("name").asText(id), String.join(", ", labels)));
        }
        return voices;
    }

    @Override
    public String testConnection(CancellationToken token) {
        long started = System.nanoTime();
        get("/v1/user", token);
        return String.format(Locale.GERMANY, "Verbindung OK: ElevenLabs erreichbar, Schlüssel gültig (%.1f s).",
                (System.nanoTime() - started) / 1e9);
    }

    private JsonNode get(String path, CancellationToken token) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(settings.baseUrl() + path))
                .timeout(Duration.ofSeconds(30))
                .header("xi-api-key", settings.apiKey())
                .header("Accept", "application/json")
                .GET().build();
        HttpResponse<String> response = TtsHttp.send(http, request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8), "ElevenLabs", token);
        if (response.statusCode() / 100 != 2) {
            throw TtsHttp.status("ElevenLabs", response.statusCode(), apiMessage(response.body()), KEY_HINT);
        }
        try {
            return JSON.readTree(response.body());
        } catch (IOException e) {
            throw new AiException(Kind.INVALID_OUTPUT, "ElevenLabs hat keine gültige Antwort geliefert.", e);
        }
    }

    /** Fehlermeldung aus {@code {"detail": {"message": …}}} bzw. {@code {"detail": "…"}}. */
    static String apiMessage(String body) {
        try {
            JsonNode detail = JSON.readTree(body).path("detail");
            if (detail.isTextual()) {
                return detail.asText();
            }
            if (detail.has("message")) {
                return detail.path("message").asText();
            }
            if (detail.isArray() && !detail.isEmpty()) {
                return detail.get(0).path("msg").asText(detail.toString());
            }
            return detail.isMissingNode() ? body : detail.toString();
        } catch (IOException | RuntimeException e) {
            return body;
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

}
