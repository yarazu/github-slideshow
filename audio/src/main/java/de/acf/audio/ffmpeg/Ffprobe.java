package de.acf.audio.ffmpeg;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.acf.audio.ExternalProcess;
import de.acf.audio.ToolException;
import de.acf.core.task.CancellationToken;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Misst Mediendateien mit FFprobe (JSON-Ausgabe).
 * Dokumentation: https://ffmpeg.org/ffprobe.html
 */
public final class Ffprobe {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final Path executable;

    public Ffprobe(Path executable) {
        this.executable = executable;
    }

    public Path executable() {
        return executable;
    }

    /** Liest Container- und Spurinformationen einer Datei. */
    public MediaInfo probe(Path file, CancellationToken token) {
        List<String> command = List.of(executable.toString(), "-v", "error", "-print_format", "json",
                "-show_format", "-show_streams", file.toString());
        ExternalProcess.Result result = ExternalProcess.run("FFprobe", command, null, Duration.ofMinutes(2), token);
        if (result.exitCode() != 0) {
            throw new ToolException("FFprobe konnte die Datei nicht lesen: " + file + "\n"
                    + result.stderrTail(5));
        }
        return parse(result.stdout(), file);
    }

    /** Gemessene Dauer einer Datei in Sekunden. */
    public double duration(Path file, CancellationToken token) {
        MediaInfo info = probe(file, token);
        double duration = info.duration();
        if (Double.isNaN(duration)) {
            duration = info.streams().stream().mapToDouble(MediaInfo.Stream::duration)
                    .filter(d -> !Double.isNaN(d)).max().orElse(Double.NaN);
        }
        if (Double.isNaN(duration) || duration <= 0) {
            throw new ToolException("Die Länge von " + file.getFileName() + " konnte nicht gemessen werden.");
        }
        return duration;
    }

    static MediaInfo parse(String json, Path file) {
        JsonNode root;
        try {
            root = JSON.readTree(json);
        } catch (IOException e) {
            throw new ToolException("Unerwartete Ausgabe von FFprobe für " + file + ": " + e.getMessage(), e);
        }
        JsonNode format = root.path("format");
        List<MediaInfo.Stream> streams = new ArrayList<>();
        for (JsonNode s : root.path("streams")) {
            streams.add(new MediaInfo.Stream(
                    s.path("codec_type").asText(""),
                    s.path("codec_name").asText(""),
                    s.path("pix_fmt").asText(""),
                    s.path("width").asInt(0),
                    s.path("height").asInt(0),
                    rate(s.path("avg_frame_rate").asText("")),
                    s.path("nb_frames").asLong(-1),
                    s.path("sample_rate").asInt(0),
                    s.path("channels").asInt(0),
                    number(s.path("duration"))));
        }
        return new MediaInfo(format.path("format_name").asText(""), number(format.path("duration")), streams);
    }

    private static double number(JsonNode node) {
        if (node.isMissingNode() || node.isNull()) {
            return Double.NaN;
        }
        try {
            return Double.parseDouble(node.asText());
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /** Wandelt "30/1" oder "30000/1001" in eine Zahl um. */
    static double rate(String text) {
        if (text == null || text.isBlank()) {
            return Double.NaN;
        }
        String[] parts = text.split("/");
        try {
            if (parts.length == 2) {
                double denominator = Double.parseDouble(parts[1]);
                return denominator == 0 ? Double.NaN : Double.parseDouble(parts[0]) / denominator;
            }
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
