package de.acf.render.qa;

import de.acf.audio.ExternalProcess;
import de.acf.audio.ToolException;
import de.acf.audio.ffmpeg.Ffmpeg;
import de.acf.audio.ffmpeg.Ffprobe;
import de.acf.audio.ffmpeg.MediaInfo;
import de.acf.core.task.CancellationToken;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Automatische Qualitätsprüfung eines fertigen Videos mit FFprobe und FFmpeg:
 * Lesbarkeit, Dauer, Auflösung, Bildrate, Codecs, Tonspur, Schwarzbilder (blackdetect),
 * Dekodierfehler, Untertiteldatei und Bewegung im Bild.
 * Filter laut https://ffmpeg.org/ffmpeg-filters.html (blackdetect, volumedetect).
 */
public final class QaCheck {

    /**
     * Erwartete Eigenschaften.
     *
     * @param width            Breite in Pixeln
     * @param height           Höhe in Pixeln
     * @param fps              Bildrate
     * @param minDuration      Mindestdauer in Sekunden
     * @param expectedDuration Dauer laut Zeitplan
     * @param subtitleCues     Anzahl Untertitel-Einträge
     */
    public record Expectation(int width, int height, int fps, double minDuration, double expectedDuration,
                              int subtitleCues) {
    }

    private static final Pattern BLACK = Pattern.compile("black_start:\\s*([0-9.]+)\\s+black_end:\\s*([0-9.]+)");
    private static final Pattern MEAN_VOLUME = Pattern.compile("mean_volume:\\s*(-?[0-9.]+|-inf) dB");
    private static final Pattern MAX_VOLUME = Pattern.compile("max_volume:\\s*(-?[0-9.]+|-inf) dB");
    private static final Pattern SRT_TIME = Pattern.compile(
            "(\\d{2}):(\\d{2}):(\\d{2}),(\\d{3}) --> (\\d{2}):(\\d{2}):(\\d{2}),(\\d{3})");
    /** Mindeständerung (0..255) in mindestens einem Bildblock, damit ein Bildpaar als bewegt gilt. */
    static final double MOTION_THRESHOLD = 4.0;

    private final Ffmpeg ffmpeg;
    private final Ffprobe ffprobe;

    public QaCheck(Ffmpeg ffmpeg, Ffprobe ffprobe) {
        this.ffmpeg = ffmpeg;
        this.ffprobe = ffprobe;
    }

    /**
     * Prüft das Video.
     *
     * @param stillTimes Zeitpunkte der Standbilder (für die Bewegungsprüfung)
     * @param stills     bereits extrahierte Standbilder zu {@code stillTimes}
     * @param workDir    Ordner für Zwischenbilder
     */
    public QaReport run(Path video, Path srt, Expectation expected, List<Double> stillTimes, List<Path> stills,
                        Path workDir, CancellationToken token) {
        List<QaReport.Item> items = new ArrayList<>();
        long size = sizeOf(video);
        items.add(new QaReport.Item("Datei vorhanden", size > 0,
                size > 0 ? String.format(Locale.ROOT, "%s (%.1f MB)", video.getFileName(), size / 1e6)
                        : "fehlt oder ist leer: " + video));
        if (size <= 0) {
            return new QaReport(items);
        }
        MediaInfo info;
        try {
            info = ffprobe.probe(video, token);
            items.add(new QaReport.Item("Mit ffprobe lesbar", info.formatName().contains("mp4"),
                    "Format: " + info.formatName()));
        } catch (ToolException e) {
            items.add(new QaReport.Item("Mit ffprobe lesbar", false, e.getMessage()));
            return new QaReport(items);
        }
        double duration = info.duration();
        items.add(new QaReport.Item("Mindestlänge", duration >= expected.minDuration(),
                String.format(Locale.ROOT, "%.2f s gemessen (mindestens %.0f s)", duration, expected.minDuration())));
        items.add(new QaReport.Item("Länge passt zum Zeitplan",
                Math.abs(duration - expected.expectedDuration()) <= 0.25,
                String.format(Locale.ROOT, "%.2f s gemessen, %.2f s geplant", duration, expected.expectedDuration())));

        MediaInfo.Stream v = info.firstVideo().orElse(null);
        if (v == null) {
            items.add(new QaReport.Item("Videospur", false, "keine Videospur gefunden"));
        } else {
            items.add(new QaReport.Item("Auflösung", v.width() == expected.width() && v.height() == expected.height(),
                    v.width() + "x" + v.height() + " (erwartet " + expected.width() + "x" + expected.height() + ")"));
            items.add(new QaReport.Item("Bildrate", Math.abs(v.frameRate() - expected.fps()) < 0.01,
                    String.format(Locale.ROOT, "%.3f fps (erwartet %d)", v.frameRate(), expected.fps())));
            items.add(new QaReport.Item("Videocodec", "h264".equals(v.codecName()) && "yuv420p".equals(v.pixelFormat()),
                    v.codecName() + ", " + v.pixelFormat() + " (erwartet h264, yuv420p)"));
        }
        MediaInfo.Stream a = info.firstAudio().orElse(null);
        items.add(a == null ? new QaReport.Item("Audiospur", false, "keine Audiospur gefunden")
                : new QaReport.Item("Audiospur", "aac".equals(a.codecName()) && a.sampleRate() == 48000,
                a.codecName() + ", " + a.sampleRate() + " Hz, " + a.channels() + " Kanäle (erwartet aac, 48000 Hz)"));

        analyzePictureAndSound(video, items, token);
        items.add(decodeCheck(video, token));
        items.add(subtitleCheck(srt, expected, duration));
        items.add(motionCheck(video, stillTimes, stills, workDir, token));
        return new QaReport(items);
    }

    private void analyzePictureAndSound(Path video, List<QaReport.Item> items, CancellationToken token) {
        try {
            ExternalProcess.Result result = ffmpeg.analyze(List.of("-i", video.toString(),
                    "-vf", "blackdetect=d=0.1:pix_th=0.10", "-af", "volumedetect", "-f", "null", "-"),
                    Duration.ofMinutes(20), token);
            String log = result.stderr();
            List<String> black = new ArrayList<>();
            Matcher m = BLACK.matcher(log);
            while (m.find()) {
                black.add(m.group(1) + "–" + m.group(2) + " s");
            }
            items.add(new QaReport.Item("Keine Schwarzbilder (blackdetect)", black.isEmpty(),
                    black.isEmpty() ? "keine schwarzen Abschnitte gemeldet" : "schwarz: " + String.join(", ", black)));
            double mean = volume(MEAN_VOLUME, log);
            double max = volume(MAX_VOLUME, log);
            items.add(new QaReport.Item("Ton hörbar (volumedetect)", mean > -45 && max > -20,
                    String.format(Locale.ROOT, "mittlere Lautstärke %.1f dB, Spitze %.1f dB", mean, max)));
        } catch (ToolException e) {
            items.add(new QaReport.Item("Keine Schwarzbilder (blackdetect)", false, e.getMessage()));
        }
    }

    private static double volume(Pattern pattern, String log) {
        Matcher m = pattern.matcher(log);
        if (!m.find() || m.group(1).equals("-inf")) {
            return Double.NEGATIVE_INFINITY;
        }
        return Double.parseDouble(m.group(1));
    }

    private QaReport.Item decodeCheck(Path video, CancellationToken token) {
        try {
            ExternalProcess.Result result = ffmpeg.run(List.of("-i", video.toString(), "-f", "null", "-"),
                    Duration.ofMinutes(20), token);
            boolean clean = result.stderr().isBlank();
            return new QaReport.Item("Fehlerfrei dekodierbar", clean,
                    clean ? "keine Dekodierfehler" : result.stderrTail(3));
        } catch (ToolException e) {
            return new QaReport.Item("Fehlerfrei dekodierbar", false, e.getMessage());
        }
    }

    static QaReport.Item subtitleCheck(Path srt, Expectation expected, double videoDuration) {
        String name = "Untertiteldatei (SRT)";
        String text;
        try {
            text = Files.readString(srt, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return new QaReport.Item(name, false, "nicht lesbar: " + srt);
        }
        String[] blocks = text.strip().split("\\R\\R+");
        double previousEnd = 0;
        int count = 0;
        for (String block : blocks) {
            String[] lines = block.strip().split("\\R");
            if (lines.length < 3) {
                return new QaReport.Item(name, false, "Eintrag " + (count + 1) + " ist unvollständig");
            }
            Matcher m = SRT_TIME.matcher(lines[1]);
            if (!lines[0].strip().equals(Integer.toString(count + 1)) || !m.matches()) {
                return new QaReport.Item(name, false, "Eintrag " + (count + 1) + " hat ein ungültiges Format");
            }
            double start = seconds(m, 1);
            double end = seconds(m, 5);
            if (end <= start || start < previousEnd - 1e-3 || end > videoDuration + 0.05) {
                return new QaReport.Item(name, false, "Eintrag " + (count + 1) + " hat ungültige Zeiten");
            }
            previousEnd = end;
            count++;
        }
        boolean ok = count == expected.subtitleCues() && count > 0;
        return new QaReport.Item(name, ok, count + " Einträge (erwartet " + expected.subtitleCues()
                + "), Zeiten aufsteigend und innerhalb des Videos");
    }

    private static double seconds(Matcher m, int group) {
        return Integer.parseInt(m.group(group)) * 3600 + Integer.parseInt(m.group(group + 1)) * 60
                + Integer.parseInt(m.group(group + 2)) + Integer.parseInt(m.group(group + 3)) / 1000.0;
    }

    private QaReport.Item motionCheck(Path video, List<Double> times, List<Path> stills, Path workDir,
                                      CancellationToken token) {
        List<String> details = new ArrayList<>();
        boolean allMoving = !times.isEmpty();
        for (int i = 0; i < times.size(); i++) {
            Path later = workDir.resolve("bewegung-" + (i + 1) + ".png");
            extractFrame(video, times.get(i) + 0.5, later, token);
            double change = maxBlockDifference(read(stills.get(i)), read(later));
            allMoving &= change >= MOTION_THRESHOLD;
            details.add(String.format(Locale.ROOT, "%.1f s: %.1f", times.get(i), change));
        }
        return new QaReport.Item("Bewegung im Bild", allMoving,
                "stärkste Blockänderung nach 0,5 s (Schwelle " + MOTION_THRESHOLD + "): " + String.join("; ", details));
    }

    /** Extrahiert ein einzelnes Bild als PNG. */
    public void extractFrame(Path video, double time, Path target, CancellationToken token) {
        try {
            Files.createDirectories(target.toAbsolutePath().getParent());
        } catch (IOException e) {
            throw new UncheckedIOException("Ordner für Standbilder kann nicht angelegt werden: " + target, e);
        }
        ffmpeg.run(List.of("-ss", String.format(Locale.ROOT, "%.3f", time), "-i", video.toString(),
                "-frames:v", "1", target.toString()), Duration.ofMinutes(2), token);
    }

    private static BufferedImage read(Path file) {
        try {
            BufferedImage image = ImageIO.read(file.toFile());
            if (image == null) {
                throw new IOException("kein lesbares Bild");
            }
            return image;
        } catch (IOException e) {
            throw new UncheckedIOException("Standbild konnte nicht gelesen werden: " + file, e);
        }
    }

    /**
     * Teilt beide Bilder in 12x20 Blöcke und liefert die größte mittlere Helligkeitsänderung
     * (0..255) eines Blocks. Kleine Bewegungen (Mund, Augen) fallen so auf, auch wenn der Rest ruht.
     */
    static double maxBlockDifference(BufferedImage a, BufferedImage b) {
        int width = Math.min(a.getWidth(), b.getWidth());
        int height = Math.min(a.getHeight(), b.getHeight());
        int columns = 12;
        int rows = 20;
        double max = 0;
        for (int by = 0; by < rows; by++) {
            for (int bx = 0; bx < columns; bx++) {
                int x0 = bx * width / columns;
                int x1 = (bx + 1) * width / columns;
                int y0 = by * height / rows;
                int y1 = (by + 1) * height / rows;
                double sum = 0;
                int n = 0;
                for (int y = y0; y < y1; y += 2) {
                    for (int x = x0; x < x1; x += 2) {
                        sum += Math.abs(luma(a.getRGB(x, y)) - luma(b.getRGB(x, y)));
                        n++;
                    }
                }
                if (n > 0) {
                    max = Math.max(max, sum / n);
                }
            }
        }
        return max;
    }

    private static double luma(int rgb) {
        return 0.299 * ((rgb >> 16) & 0xFF) + 0.587 * ((rgb >> 8) & 0xFF) + 0.114 * (rgb & 0xFF);
    }

    private static long sizeOf(Path file) {
        try {
            return Files.isRegularFile(file) ? Files.size(file) : 0;
        } catch (IOException e) {
            return 0;
        }
    }
}
