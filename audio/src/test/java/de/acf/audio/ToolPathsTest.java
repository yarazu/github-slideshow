package de.acf.audio;

import de.acf.core.AcfException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisabledOnOs(value = OS.WINDOWS, disabledReason = "Legt ausführbare Dateien mit POSIX-Rechten an.")
class ToolPathsTest {

    private static Path executable(Path dir, String name) throws Exception {
        Files.createDirectories(dir);
        Path file = dir.resolve(name);
        Files.writeString(file, "#!/bin/sh\n");
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rwxr-xr-x"));
        return file;
    }

    @Test
    void findsProgramsInTheToolsFolder(@TempDir Path tools) throws Exception {
        executable(tools.resolve("ffmpeg/bin"), "ffmpeg");
        executable(tools.resolve("ffmpeg/bin"), "ffprobe");
        executable(tools.resolve("piper"), "piper");
        Files.createDirectories(tools.resolve("voices"));
        ToolPaths paths = ToolPaths.resolve(ToolPaths.Overrides.none(), tools, Map.of());
        assertThat(paths.ffmpeg()).isEqualTo(tools.resolve("ffmpeg/bin/ffmpeg"));
        assertThat(paths.ffprobe()).isEqualTo(tools.resolve("ffmpeg/bin/ffprobe"));
        assertThat(paths.piper()).isEqualTo(tools.resolve("piper/piper"));
        assertThat(paths.voices()).isEqualTo(tools.resolve("voices"));
    }

    @Test
    void explicitPathsAndPathVariableAreUsed(@TempDir Path tools, @TempDir Path elsewhere) throws Exception {
        Path ffmpeg = executable(elsewhere.resolve("a"), "ffmpeg");
        executable(elsewhere.resolve("a"), "ffprobe");
        Path piper = executable(elsewhere.resolve("b"), "piper");
        Path voices = Files.createDirectories(elsewhere.resolve("stimmen"));
        ToolPaths paths = ToolPaths.resolve(new ToolPaths.Overrides(ffmpeg, null, null, voices), tools,
                Map.of("PATH", elsewhere.resolve("b").toString()));
        assertThat(paths.ffmpeg()).isEqualTo(ffmpeg);
        assertThat(paths.ffprobe()).isEqualTo(elsewhere.resolve("a/ffprobe"));
        assertThat(paths.piper()).isEqualTo(piper);
        assertThat(paths.voices()).isEqualTo(voices);
    }

    @Test
    void missingProgramsAreListedWithInstallHints(@TempDir Path tools) {
        assertThatThrownBy(() -> ToolPaths.resolve(ToolPaths.Overrides.none(), tools, Map.of("PATH", "")))
                .isInstanceOf(AcfException.class)
                .hasMessageContaining("FFmpeg wurde nicht gefunden")
                .hasMessageContaining("winget install Gyan.FFmpeg")
                .hasMessageContaining("Piper wurde nicht gefunden")
                .hasMessageContaining("Stimmen")
                .hasMessageContaining("README.md");
    }

    @Test
    void wrongExplicitPathIsReported(@TempDir Path tools) {
        assertThatThrownBy(() -> ToolPaths.resolve(new ToolPaths.Overrides(tools.resolve("gibtsnicht"), null,
                null, null), tools, Map.of()))
                .isInstanceOf(AcfException.class)
                .hasMessageContaining("kein ausführbares Programm");
    }
}
