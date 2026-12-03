package de.acf.audio;

import de.acf.core.task.CancellationToken;
import de.acf.core.task.CancelledException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Startet echte Prozesse – die laufende Java-Installation dient als plattformunabhängiges Testprogramm. */
class ExternalProcessTest {

    private static final String JAVA = ProcessHandle.current().info().command().orElse("java");

    private static Path program(Path dir, String body) throws Exception {
        Path file = dir.resolve("Prog.java");
        Files.writeString(file, "public class Prog { public static void main(String[] a) throws Exception { "
                + body + " } }");
        return file;
    }

    @Test
    void passesStdinAndCollectsOutput(@TempDir Path dir) throws Exception {
        Path prog = program(dir, "byte[] in = System.in.readAllBytes();"
                + "System.out.print(new String(in).toUpperCase()); System.err.print(\"fehler\"); System.exit(3);");
        ExternalProcess.Result result = ExternalProcess.run("Test", List.of(JAVA, prog.toString()),
                "hallo".getBytes(StandardCharsets.UTF_8), Duration.ofSeconds(60), CancellationToken.none());
        assertThat(result.exitCode()).isEqualTo(3);
        assertThat(result.stdout()).isEqualTo("HALLO");
        // Die JVM kann zusätzlich Hinweise wie "Picked up JAVA_TOOL_OPTIONS" ausgeben.
        assertThat(result.stderrTail(5)).endsWith("fehler");
    }

    @Test
    void failedRunIsReportedWithStderr(@TempDir Path dir) throws Exception {
        Path prog = program(dir, "System.err.println(\"etwas ging schief\"); System.exit(1);");
        assertThatThrownBy(() -> ExternalProcess.runChecked("Testprogramm", List.of(JAVA, prog.toString()), null,
                Duration.ofSeconds(60), CancellationToken.none()))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("Testprogramm")
                .hasMessageContaining("etwas ging schief");
    }

    @Test
    void cancellationStopsTheProcess(@TempDir Path dir) throws Exception {
        Path prog = program(dir, "Thread.sleep(120_000);");
        CancellationToken token = new CancellationToken();
        ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
        try {
            timer.schedule(token::cancel, 300, TimeUnit.MILLISECONDS);
            long start = System.nanoTime();
            assertThatThrownBy(() -> ExternalProcess.run("Test", List.of(JAVA, prog.toString()), null,
                    Duration.ofSeconds(120), token)).isInstanceOf(CancelledException.class);
            assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(20));
        } finally {
            timer.shutdownNow();
        }
    }

    @Test
    void timeoutIsReported(@TempDir Path dir) throws Exception {
        Path prog = program(dir, "Thread.sleep(120_000);");
        assertThatThrownBy(() -> ExternalProcess.run("Test", List.of(JAVA, prog.toString()), null,
                Duration.ofSeconds(2), CancellationToken.none()))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("Zeitlimit");
    }

    @Test
    void missingProgramIsReported() {
        assertThatThrownBy(() -> ExternalProcess.run("Gibtsnicht", List.of("/gibt/es/nicht/programm"), null,
                Duration.ofSeconds(5), CancellationToken.none()))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("konnte nicht gestartet werden");
    }
}
