package de.acf.audio;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Liest einen Ausgabestrom eines Prozesses in einem eigenen Thread vollständig aus,
 * damit der Prozess nie wegen eines vollen Puffers hängen bleibt.
 * Bei Überschreiten von {@code limit} Bytes bleiben nur die letzten Bytes erhalten.
 */
final class StreamCollector {

    private final Thread thread;
    private final int limit;
    private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    private volatile boolean truncated;

    private StreamCollector(InputStream in, String name, int limit) {
        this.limit = limit;
        this.thread = Thread.ofPlatform().daemon().name(name).unstarted(() -> pump(in));
    }

    static StreamCollector start(InputStream in, String name, int limit) {
        StreamCollector collector = new StreamCollector(in, name, limit);
        collector.thread.start();
        return collector;
    }

    private void pump(InputStream in) {
        byte[] chunk = new byte[8192];
        try (in) {
            int n;
            while ((n = in.read(chunk)) >= 0) {
                synchronized (buffer) {
                    buffer.write(chunk, 0, n);
                    if (buffer.size() > 2 * limit) {
                        byte[] all = buffer.toByteArray();
                        buffer.reset();
                        buffer.write(all, all.length - limit, limit);
                        truncated = true;
                    }
                }
            }
        } catch (IOException e) {
            // Strom wurde geschlossen (z. B. Prozess beendet) – vorhandene Ausgabe bleibt erhalten.
        }
    }

    /** Wartet, bis der Strom vollständig gelesen ist. */
    void await() {
        try {
            thread.join(10_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    String text() {
        synchronized (buffer) {
            byte[] all = buffer.toByteArray();
            int from = Math.max(0, all.length - limit);
            String text = new String(all, from, all.length - from, StandardCharsets.UTF_8);
            return truncated || from > 0 ? "…" + text : text;
        }
    }
}
