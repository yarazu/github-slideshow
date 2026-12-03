package de.acf.cli;

import de.acf.core.task.CancellationToken;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Führt eine Aufgabe mit Abbruch über Strg+C aus: der Shutdown-Hook setzt das Token und wartet
 * bis zu 15 s, bis die Aufgabe aufgeräumt hat (FFmpeg beendet, halbe Dateien gelöscht,
 * laufende HTTP-Anfrage abgebrochen).
 */
final class Cancellation {

    private Cancellation() {
    }

    static int run(Function<CancellationToken, Integer> task) {
        CancellationToken token = new CancellationToken();
        CountDownLatch finished = new CountDownLatch(1);
        Thread hook = new Thread(() -> {
            token.cancel();
            try {
                finished.await(15, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "abbruch");
        Runtime.getRuntime().addShutdownHook(hook);
        try {
            return task.apply(token);
        } finally {
            finished.countDown();
            try {
                Runtime.getRuntime().removeShutdownHook(hook);
            } catch (IllegalStateException e) {
                // JVM wird bereits beendet
            }
        }
    }
}
