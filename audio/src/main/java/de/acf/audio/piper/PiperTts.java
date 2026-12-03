package de.acf.audio.piper;

import de.acf.audio.ExternalProcess;
import de.acf.audio.ToolException;
import de.acf.core.task.CancellationToken;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Offline-Sprachausgabe mit dem Piper-Kommandozeilenprogramm (Text über die Standardeingabe,
 * Ausgabe als WAV-Datei). Optionen laut {@code piper --help} der Version 2023.11.14-2,
 * Projekt: https://github.com/rhasspy/piper
 */
public final class PiperTts {

    private final Path executable;

    public PiperTts(Path executable) {
        this.executable = executable;
    }

    /**
     * Spricht einen Text und speichert die Aufnahme als WAV.
     *
     * @throws ToolException wenn Piper scheitert oder keine Aufnahme entsteht
     */
    public void synthesize(PiperVoice voice, String text, Path output, CancellationToken token) {
        String clean = text.replaceAll("\\s+", " ").strip();
        if (clean.isEmpty()) {
            throw new IllegalArgumentException("Leerer Text kann nicht gesprochen werden.");
        }
        try {
            Files.createDirectories(output.toAbsolutePath().getParent());
            Files.deleteIfExists(output);
        } catch (IOException e) {
            throw new ToolException("Ausgabedatei für Piper kann nicht angelegt werden: " + output, e);
        }
        List<String> command = new ArrayList<>(List.of(executable.toString(),
                "--model", voice.model().toString(),
                "--config", voice.config().toString(),
                "--output_file", output.toString()));
        Path espeakData = executable.toAbsolutePath().getParent().resolve("espeak-ng-data");
        if (Files.isDirectory(espeakData)) {
            command.add("--espeak_data");
            command.add(espeakData.toString());
        }
        ExternalProcess.Result result = ExternalProcess.run("Piper", command,
                (clean + "\n").getBytes(StandardCharsets.UTF_8), Duration.ofMinutes(2), token);
        long size = 0;
        try {
            size = Files.isRegularFile(output) ? Files.size(output) : 0;
        } catch (IOException e) {
            // size bleibt 0 und führt unten zu einer verständlichen Meldung
        }
        if (result.exitCode() != 0 || size <= 44) {
            throw new ToolException("Piper konnte keine Sprachaufnahme mit der Stimme '" + voice.name()
                    + "' erzeugen (Fehlercode " + result.exitCode() + ").\n" + result.stderrTail(6));
        }
    }
}
