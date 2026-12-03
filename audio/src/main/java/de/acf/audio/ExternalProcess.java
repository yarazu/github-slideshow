package de.acf.audio;

import de.acf.core.task.CancellationToken;
import de.acf.core.task.CancelledException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Startet ein externes Programm, liest seine Ausgaben mit und beachtet Zeitlimit und Abbruch. */
public final class ExternalProcess {

    private static final Logger LOG = LoggerFactory.getLogger(ExternalProcess.class);
    private static final int STDOUT_LIMIT = 32 * 1024 * 1024;
    private static final int STDERR_LIMIT = 64 * 1024;

    /** Ergebnis eines beendeten Programms. */
    public record Result(int exitCode, String stdout, String stderr) {

        /** Die letzten Zeilen der Fehlerausgabe für Fehlermeldungen. */
        public String stderrTail(int lines) {
            return tail(stderr, lines);
        }
    }

    private ExternalProcess() {
    }

    /**
     * Führt ein Programm aus und wartet auf sein Ende.
     *
     * @param tool    Anzeigename für Fehlermeldungen (z. B. "FFprobe")
     * @param command Programm und Argumente
     * @param stdin   Eingabe für das Programm oder {@code null}
     * @param timeout maximale Laufzeit
     * @param token   Abbruch-Signal
     * @throws ToolException      wenn das Programm nicht startet oder das Zeitlimit überschreitet
     * @throws CancelledException wenn der Vorgang abgebrochen wurde
     */
    public static Result run(String tool, List<String> command, byte[] stdin, Duration timeout,
                             CancellationToken token) {
        try (Running running = start(tool, command, token)) {
            try (OutputStream in = running.stdin()) {
                if (stdin != null) {
                    in.write(stdin);
                }
            } catch (IOException e) {
                // Das Programm hat die Eingabe nicht vollständig gelesen; der Exit-Code entscheidet.
                LOG.debug("{}: Eingabe konnte nicht vollständig geschrieben werden: {}", tool, e.getMessage());
            }
            return running.await(timeout, token);
        }
    }

    /**
     * Startet ein Programm, ohne auf sein Ende zu warten (z. B. um große Datenmengen
     * in seine Standardeingabe zu schreiben). Die Ausgaben werden im Hintergrund gelesen.
     */
    public static Running start(String tool, List<String> command, CancellationToken token) {
        token.throwIfCancelled();
        LOG.debug("Starte {}: {}", tool, command);
        Process process;
        try {
            process = new ProcessBuilder(command).start();
        } catch (IOException e) {
            throw new ToolException(tool + " konnte nicht gestartet werden (" + command.get(0) + "): "
                    + e.getMessage(), e);
        }
        return new Running(tool, process);
    }

    /** Ein laufendes externes Programm. {@link #close()} beendet es, falls es noch läuft. */
    public static final class Running implements AutoCloseable {

        private final String tool;
        private final Process process;
        private final StreamCollector out;
        private final StreamCollector err;

        private Running(String tool, Process process) {
            this.tool = tool;
            this.process = process;
            this.out = StreamCollector.start(process.getInputStream(), tool + "-stdout", STDOUT_LIMIT);
            this.err = StreamCollector.start(process.getErrorStream(), tool + "-stderr", STDERR_LIMIT);
        }

        /** Standardeingabe des Programms. */
        public OutputStream stdin() {
            return process.getOutputStream();
        }

        public boolean isAlive() {
            return process.isAlive();
        }

        /** Bisherige Fehlerausgabe (letzte Zeilen). */
        public String stderrTail(int lines) {
            return tail(err.text(), lines);
        }

        /**
         * Wartet auf das Ende des Programms.
         *
         * @throws ToolException      bei Überschreiten des Zeitlimits
         * @throws CancelledException bei Abbruch
         */
        public Result await(Duration timeout, CancellationToken token) {
            long deadline = System.nanoTime() + timeout.toNanos();
            try {
                while (!process.waitFor(100, TimeUnit.MILLISECONDS)) {
                    if (token.isCancelled()) {
                        stop(process);
                        throw new CancelledException();
                    }
                    if (System.nanoTime() > deadline) {
                        stop(process);
                        throw new ToolException(tool + " wurde nach " + timeout.toSeconds()
                                + " Sekunden ohne Ergebnis beendet (Zeitlimit).");
                    }
                }
            } catch (InterruptedException e) {
                stop(process);
                Thread.currentThread().interrupt();
                throw new CancelledException();
            }
            out.await();
            err.await();
            Result result = new Result(process.exitValue(), out.text(), err.text());
            LOG.debug("{} beendet mit Code {}", tool, result.exitCode());
            return result;
        }

        @Override
        public void close() {
            if (process.isAlive()) {
                stop(process);
            }
        }
    }

    /** Wie {@link #run}, wirft aber eine {@link ToolException}, wenn der Exit-Code nicht 0 ist. */
    public static Result runChecked(String tool, List<String> command, byte[] stdin, Duration timeout,
                                    CancellationToken token) {
        Result result = run(tool, command, stdin, timeout, token);
        if (result.exitCode() != 0) {
            throw new ToolException(tool + " ist mit Fehlercode " + result.exitCode() + " beendet worden."
                    + describe(result.stderrTail(8)));
        }
        return result;
    }

    /** Beendet einen Prozess, zuerst freundlich, dann erzwungen. */
    public static void stop(Process process) {
        process.destroy();
        try {
            if (!process.waitFor(2, TimeUnit.SECONDS)) {
                process.destroyForcibly();
            }
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
        }
    }

    static String describe(String stderrTail) {
        return stderrTail.isBlank() ? "" : "\nMeldung des Programms:\n" + stderrTail;
    }

    static String tail(String text, int lines) {
        String[] all = text.strip().split("\\R");
        int from = Math.max(0, all.length - lines);
        return String.join("\n", java.util.Arrays.copyOfRange(all, from, all.length));
    }
}
