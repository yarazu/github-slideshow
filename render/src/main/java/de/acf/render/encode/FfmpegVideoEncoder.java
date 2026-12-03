package de.acf.render.encode;

import de.acf.animation.draw.Draw;
import de.acf.audio.ExternalProcess;
import de.acf.audio.ToolException;
import de.acf.core.AcfException;
import de.acf.core.task.CancellationToken;
import de.acf.core.task.CancelledException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

/**
 * Rendert alle Bilder parallel (Java2D, headless) und schreibt sie in Reihenfolge als Rohdaten
 * über eine Pipe an FFmpeg, das sie zusammen mit der Tonspur als H.264/AAC-MP4 kodiert.
 * Optionen laut https://ffmpeg.org/ffmpeg.html und https://trac.ffmpeg.org/wiki/Encode/H.264
 */
public final class FfmpegVideoEncoder {

    private static final Logger LOG = LoggerFactory.getLogger(FfmpegVideoEncoder.class);

    private final Path ffmpeg;

    public FfmpegVideoEncoder(Path ffmpeg) {
        this.ffmpeg = ffmpeg;
    }

    /** Befehlszeile für FFmpeg (eigene Methode, damit sie getestet werden kann). */
    List<String> command(EncoderSettings s, Path audio, Path output) {
        return List.of(ffmpeg.toString(), "-hide_banner", "-v", "error", "-y",
                "-f", "rawvideo", "-pix_fmt", "bgr0", "-s", s.width() + "x" + s.height(),
                "-framerate", Integer.toString(s.fps()), "-i", "pipe:0",
                "-i", audio.toString(),
                "-map", "0:v:0", "-map", "1:a:0",
                "-c:v", "libx264", "-preset", s.preset(), "-tune", "animation", "-crf", Integer.toString(s.crf()),
                "-pix_fmt", "yuv420p", "-g", Integer.toString(2 * s.fps()), "-r", Integer.toString(s.fps()),
                "-c:a", "aac", "-b:a", "160k", "-ar", "48000", "-ac", "2",
                "-movflags", "+faststart",
                "-metadata", "title=" + s.title(),
                "-metadata", "comment=" + s.comment(),
                output.toString());
    }

    /**
     * Erzeugt das Video.
     *
     * @param settings   Exporteinstellungen
     * @param audio      fertige Tonspur (WAV)
     * @param output     Zieldatei (MP4)
     * @param frameCount Anzahl der Bilder
     * @param source     zeichnet ein Bild
     * @param threads    Anzahl paralleler Zeichen-Threads
     * @param progress   erhält die Anzahl fertig geschriebener Bilder
     * @param token      Abbruch-Signal
     */
    public void encode(EncoderSettings settings, Path audio, Path output, int frameCount, FrameSource source,
                       int threads, IntConsumer progress, CancellationToken token) {
        int width = settings.width();
        int height = settings.height();
        int frameBytes = width * height * 4;
        int window = Math.max(2, threads * 3);
        BlockingQueue<byte[]> buffers = new ArrayBlockingQueue<>(window + threads + 2);
        AtomicInteger threadNumber = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(threads, r -> Thread.ofPlatform().daemon()
                .name("render-" + threadNumber.incrementAndGet()).unstarted(r));
        ThreadLocal<BufferedImage> canvas = ThreadLocal.withInitial(
                () -> new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB));
        Deque<Future<byte[]>> pending = new ArrayDeque<>();
        boolean success = false;
        try (ExternalProcess.Running process = ExternalProcess.start("FFmpeg", command(settings, audio, output),
                token)) {
            OutputStream pipe = new BufferedOutputStream(process.stdin(), 1 << 20);
            int next = 0;
            for (; next < Math.min(window, frameCount); next++) {
                pending.add(submit(pool, next, source, canvas, buffers, frameBytes));
            }
            for (int i = 0; i < frameCount; i++) {
                if (token.isCancelled()) {
                    throw new CancelledException();
                }
                byte[] frame = take(pending.removeFirst(), i);
                try {
                    pipe.write(frame);
                } catch (IOException e) {
                    throw failure(process, "FFmpeg hat die Bilddaten nicht angenommen (Bild " + (i + 1) + ").", e);
                }
                buffers.offer(frame);
                if (next < frameCount) {
                    pending.add(submit(pool, next++, source, canvas, buffers, frameBytes));
                }
                progress.accept(i + 1);
            }
            try {
                pipe.close();
            } catch (IOException e) {
                throw failure(process, "FFmpeg hat die Eingabe vorzeitig geschlossen.", e);
            }
            ExternalProcess.Result result = process.await(Duration.ofMinutes(30), token);
            if (result.exitCode() != 0) {
                throw new ToolException("FFmpeg konnte das Video nicht kodieren (Fehlercode " + result.exitCode()
                        + ").\n" + result.stderrTail(8));
            }
            if (!result.stderr().isBlank()) {
                LOG.warn("Meldungen von FFmpeg beim Kodieren:\n{}", result.stderrTail(20));
            }
            success = true;
        } finally {
            pending.forEach(f -> f.cancel(true));
            pool.shutdownNow();
            if (!success) {
                try {
                    Files.deleteIfExists(output);
                } catch (IOException e) {
                    LOG.debug("Unvollständige Datei konnte nicht gelöscht werden: {}", output);
                }
            }
        }
    }

    private static Future<byte[]> submit(ExecutorService pool, int index, FrameSource source,
                                         ThreadLocal<BufferedImage> canvas, BlockingQueue<byte[]> buffers,
                                         int frameBytes) {
        return pool.submit(() -> {
            BufferedImage image = canvas.get();
            Graphics2D g = image.createGraphics();
            try {
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, image.getWidth(), image.getHeight());
                Draw.quality(g);
                source.render(index, g);
            } finally {
                g.dispose();
            }
            int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
            byte[] bytes = buffers.poll();
            if (bytes == null) {
                bytes = new byte[frameBytes];
            }
            // INT_RGB (0x00RRGGBB) als Little-Endian ergibt die Bytefolge B, G, R, 0 = FFmpeg "bgr0".
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().put(pixels);
            return bytes;
        });
    }

    private static byte[] take(Future<byte[]> future, int index) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CancelledException();
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof AcfException acf) {
                throw acf;
            }
            throw new AcfException("Bild " + (index + 1) + " konnte nicht gezeichnet werden: " + cause, cause);
        }
    }

    private static ToolException failure(ExternalProcess.Running process, String message, IOException cause) {
        try {
            process.await(Duration.ofSeconds(10), CancellationToken.none());
        } catch (RuntimeException ignored) {
            // Prozess wird beim Schließen beendet
        }
        return new ToolException(message + "\n" + process.stderrTail(8), cause);
    }
}
