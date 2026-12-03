package de.acf.audio;

import de.acf.core.AcfException;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pfade der externen Programme. Suchreihenfolge je Programm:
 * <ol>
 *     <li>ausdrücklich angegebener Pfad (z. B. Kommandozeilen-Option)</li>
 *     <li>Umgebungsvariable ({@code ACF_FFMPEG}, {@code ACF_FFPROBE}, {@code ACF_PIPER}, {@code ACF_VOICES})</li>
 *     <li>Projektordner {@code tools/} (wird von {@code scripts/setup-cloud.sh} befüllt)</li>
 *     <li>Suchpfad des Systems ({@code PATH})</li>
 * </ol>
 *
 * @param ffmpeg  FFmpeg-Programm
 * @param ffprobe FFprobe-Programm
 * @param piper   Piper-Programm
 * @param voices  Ordner mit Piper-Stimmen (*.onnx und *.onnx.json)
 */
public record ToolPaths(Path ffmpeg, Path ffprobe, Path piper, Path voices) {

    /** Vom Nutzer angegebene Pfade; jeder Eintrag darf {@code null} sein. */
    public record Overrides(Path ffmpeg, Path ffprobe, Path piper, Path voices) {

        public static Overrides none() {
            return new Overrides(null, null, null, null);
        }
    }

    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT)
            .startsWith("windows");

    /**
     * Sucht alle Programme.
     *
     * @param overrides ausdrücklich angegebene Pfade
     * @param toolsDir  Projektordner {@code tools}
     * @param env       Umgebungsvariablen (in Tests austauschbar)
     * @throws AcfException mit Installationshinweisen, wenn etwas fehlt
     */
    public static ToolPaths resolve(Overrides overrides, Path toolsDir, Map<String, String> env) {
        List<String> problems = new ArrayList<>();
        Path ffmpeg = find("FFmpeg", "ffmpeg", overrides.ffmpeg(), env.get("ACF_FFMPEG"),
                List.of(toolsDir.resolve("ffmpeg").resolve("bin"), toolsDir.resolve("ffmpeg")), env, problems,
                "Windows: winget install Gyan.FFmpeg – Linux: sudo apt-get install ffmpeg – "
                        + "oder Pfad mit --ffmpeg angeben.");
        Path ffprobe = find("FFprobe", "ffprobe", overrides.ffprobe(), env.get("ACF_FFPROBE"),
                ffmpeg != null ? List.of(ffmpeg.getParent()) : List.of(), env, problems,
                "FFprobe gehört zu FFmpeg und liegt normalerweise im selben Ordner – oder Pfad mit --ffprobe angeben.");
        Path piper = find("Piper", "piper", overrides.piper(), env.get("ACF_PIPER"),
                List.of(toolsDir.resolve("piper")), env, problems,
                "Piper von https://github.com/rhasspy/piper/releases herunterladen und nach tools/piper/ "
                        + "entpacken – oder Pfad mit --piper angeben.");
        Path voices = findVoices(overrides.voices(), env.get("ACF_VOICES"), toolsDir.resolve("voices"), problems);
        if (!problems.isEmpty()) {
            throw new AcfException("Benötigte Programme fehlen:\n - " + String.join("\n - ", problems)
                    + "\nAnleitung: README.md, Abschnitt \"Installation unter Windows\".");
        }
        return new ToolPaths(ffmpeg, ffprobe, piper, voices);
    }

    private static Path find(String name, String executable, Path explicit, String fromEnv, List<Path> localDirs,
                             Map<String, String> env, List<String> problems, String hint) {
        if (explicit != null) {
            if (isExecutable(explicit)) {
                return explicit.toAbsolutePath();
            }
            problems.add(name + ": angegebener Pfad ist kein ausführbares Programm: " + explicit);
            return null;
        }
        if (fromEnv != null && !fromEnv.isBlank()) {
            Path path = Path.of(fromEnv.strip());
            if (isExecutable(path)) {
                return path.toAbsolutePath();
            }
            problems.add(name + ": Umgebungsvariable zeigt auf kein ausführbares Programm: " + path);
            return null;
        }
        for (Path dir : localDirs) {
            Path candidate = inDirectory(dir, executable);
            if (candidate != null) {
                return candidate.toAbsolutePath();
            }
        }
        String pathVariable = env.getOrDefault("PATH", env.getOrDefault("Path", ""));
        for (String entry : pathVariable.split(File.pathSeparator)) {
            if (entry.isBlank()) {
                continue;
            }
            Path candidate = inDirectory(Path.of(entry.strip()), executable);
            if (candidate != null) {
                return candidate.toAbsolutePath();
            }
        }
        problems.add(name + " wurde nicht gefunden. " + hint);
        return null;
    }

    private static Path findVoices(Path explicit, String fromEnv, Path local, List<String> problems) {
        Path dir = explicit != null ? explicit
                : fromEnv != null && !fromEnv.isBlank() ? Path.of(fromEnv.strip()) : local;
        if (Files.isDirectory(dir)) {
            return dir.toAbsolutePath();
        }
        problems.add("Ordner mit Piper-Stimmen nicht gefunden: " + dir
                + " (Stimmen von https://huggingface.co/rhasspy/piper-voices dort ablegen "
                + "oder Ordner mit --voices angeben).");
        return null;
    }

    private static Path inDirectory(Path dir, String executable) {
        if (dir == null) {
            return null;
        }
        Path plain = dir.resolve(executable);
        if (isExecutable(plain)) {
            return plain;
        }
        if (WINDOWS) {
            Path exe = dir.resolve(executable + ".exe");
            if (isExecutable(exe)) {
                return exe;
            }
        }
        return null;
    }

    private static boolean isExecutable(Path path) {
        return Files.isRegularFile(path) && Files.isExecutable(path);
    }
}
