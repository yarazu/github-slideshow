package de.acf.audio.ffmpeg;

import de.acf.audio.ExternalProcess;
import de.acf.core.task.CancellationToken;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Aufrufe von FFmpeg als externes Programm.
 * Dokumentation: https://ffmpeg.org/ffmpeg.html
 */
public final class Ffmpeg {

    private final Path executable;

    public Ffmpeg(Path executable) {
        this.executable = executable;
    }

    public Path executable() {
        return executable;
    }

    /** Erste Zeile von {@code ffmpeg -version}. */
    public String version(CancellationToken token) {
        ExternalProcess.Result result = ExternalProcess.runChecked("FFmpeg",
                List.of(executable.toString(), "-hide_banner", "-version"), null, Duration.ofSeconds(30), token);
        return result.stdout().lines().findFirst().orElse("").strip();
    }

    /** Wandelt eine Audiodatei in 16-Bit-PCM-WAV (mono) mit der gewünschten Abtastrate um. */
    public void toMonoWav(Path input, Path output, int sampleRate, CancellationToken token) {
        run(List.of("-i", input.toString(), "-vn", "-ac", "1", "-ar", Integer.toString(sampleRate),
                "-c:a", "pcm_s16le", output.toString()), Duration.ofMinutes(2), token);
    }

    /**
     * Führt FFmpeg mit den angegebenen Argumenten aus (ohne Konsoleneingabe, Dateien werden überschrieben).
     *
     * @throws de.acf.audio.ToolException bei Fehlercode ungleich 0
     */
    public ExternalProcess.Result run(List<String> arguments, Duration timeout, CancellationToken token) {
        return ExternalProcess.runChecked("FFmpeg", command(arguments, "error"), null, timeout, token);
    }

    /** Wie {@link #run}, aber mit Protokollstufe "info" (z. B. für Filter wie blackdetect, die dort berichten). */
    public ExternalProcess.Result analyze(List<String> arguments, Duration timeout, CancellationToken token) {
        return ExternalProcess.runChecked("FFmpeg", command(arguments, "info"), null, timeout, token);
    }

    private List<String> command(List<String> arguments, String logLevel) {
        List<String> command = new ArrayList<>();
        command.add(executable.toString());
        command.add("-nostdin");
        command.add("-hide_banner");
        command.add("-v");
        command.add(logLevel);
        command.add("-y");
        command.addAll(arguments);
        return command;
    }
}
