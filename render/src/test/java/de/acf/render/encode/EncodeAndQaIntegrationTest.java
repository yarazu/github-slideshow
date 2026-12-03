package de.acf.render.encode;

import de.acf.audio.PcmAudio;
import de.acf.audio.WavFile;
import de.acf.audio.ffmpeg.Ffmpeg;
import de.acf.audio.ffmpeg.Ffprobe;
import de.acf.audio.ffmpeg.MediaInfo;
import de.acf.core.task.CancellationToken;
import de.acf.core.task.CancelledException;
import de.acf.render.qa.QaCheck;
import de.acf.render.qa.QaReport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.Color;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Kodiert ein kleines Video mit dem echten FFmpeg und prüft es mit der QA.
 * Wird übersprungen, wenn FFmpeg/FFprobe nicht installiert sind.
 */
class EncodeAndQaIntegrationTest {

    private static Path ffmpeg;
    private static Path ffprobe;

    @BeforeAll
    static void findTools() {
        ffmpeg = find("ffmpeg").orElse(null);
        ffprobe = find("ffprobe").orElse(null);
    }

    static Optional<Path> find(String name) {
        List<Path> dirs = new ArrayList<>();
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null && !Files.exists(dir.resolve("settings.gradle.kts"))) {
            dir = dir.getParent();
        }
        if (dir != null) {
            dirs.add(dir.resolve("tools/ffmpeg/bin"));
        }
        for (String entry : System.getenv().getOrDefault("PATH", "").split(File.pathSeparator)) {
            if (!entry.isBlank()) {
                dirs.add(Path.of(entry));
            }
        }
        for (Path d : dirs) {
            for (String file : List.of(name, name + ".exe")) {
                Path candidate = d.resolve(file);
                if (Files.isRegularFile(candidate) && Files.isExecutable(candidate)) {
                    return Optional.of(candidate);
                }
            }
        }
        return Optional.empty();
    }

    private static Path tone(Path dir, double seconds) {
        int rate = 48_000;
        float[] samples = new float[(int) (rate * seconds)];
        for (int i = 0; i < samples.length; i++) {
            samples[i] = (float) (0.4 * Math.sin(2 * Math.PI * 330 * i / rate));
        }
        Path wav = dir.resolve("ton.wav");
        WavFile.write(wav, new PcmAudio(rate, samples));
        return wav;
    }

    /** Hellblauer Hintergrund mit einem Quadrat, das von links nach rechts wandert. */
    private static final FrameSource MOVING_SQUARE = (frame, g) -> {
        g.setColor(new Color(0x9AD0F5));
        g.fillRect(0, 0, 270, 480);
        g.setColor(new Color(0xE8505B));
        g.fillRect(10 + frame * 4, 200, 60, 60);
    };

    @Test
    void encodesPlayableMp4ThatPassesQa(@TempDir Path dir) throws Exception {
        assumeTrue(ffmpeg != null && ffprobe != null, "FFmpeg/FFprobe nicht installiert");
        Path video = dir.resolve("test.mp4");
        EncoderSettings settings = new EncoderSettings(270, 480, 30, 23, "veryfast", "Test",
                "Lokaler Test ohne KI-Anbieter");
        AtomicInteger progress = new AtomicInteger();
        new FfmpegVideoEncoder(ffmpeg).encode(settings, tone(dir, 1.5), video, 45, MOVING_SQUARE, 2,
                progress::set, CancellationToken.none());
        assertThat(progress.get()).isEqualTo(45);

        MediaInfo info = new Ffprobe(ffprobe).probe(video, CancellationToken.none());
        assertThat(info.duration()).isCloseTo(1.5, within(0.1));
        assertThat(info.firstVideo().orElseThrow().width()).isEqualTo(270);
        assertThat(info.firstAudio().orElseThrow().codecName()).isEqualTo("aac");

        Path srt = dir.resolve("test.srt");
        Files.writeString(srt, "1\n00:00:00,100 --> 00:00:01,400\nHallo\n\n");
        QaCheck qa = new QaCheck(new Ffmpeg(ffmpeg), new Ffprobe(ffprobe));
        Path still = dir.resolve("standbild.png");
        qa.extractFrame(video, 0.3, still, CancellationToken.none());
        QaReport report = qa.run(video, srt, new QaCheck.Expectation(270, 480, 30, 1.0, 1.5, 1),
                List.of(0.3), List.of(still), dir, CancellationToken.none());
        assertThat(report.passed()).as(report.toText()).isTrue();
    }

    @Test
    void cancellingStopsEncodingAndRemovesThePartialFile(@TempDir Path dir) {
        assumeTrue(ffmpeg != null, "FFmpeg nicht installiert");
        Path video = dir.resolve("abbruch.mp4");
        CancellationToken token = new CancellationToken();
        EncoderSettings settings = new EncoderSettings(270, 480, 30, 23, "veryfast", "Test", "Test");
        assertThatThrownBy(() -> new FfmpegVideoEncoder(ffmpeg).encode(settings, tone(dir, 10), video, 300,
                MOVING_SQUARE, 2, done -> {
                    if (done == 20) {
                        token.cancel();
                    }
                }, token)).isInstanceOf(CancelledException.class);
        assertThat(video).doesNotExist();
    }

    @Test
    void qaReportsAVideoWithoutMotionOrSound(@TempDir Path dir) {
        assumeTrue(ffmpeg != null && ffprobe != null, "FFmpeg/FFprobe nicht installiert");
        Path video = dir.resolve("still.mp4");
        Path silence = dir.resolve("stille.wav");
        WavFile.write(silence, new PcmAudio(48_000, new float[48_000 * 2]));
        EncoderSettings settings = new EncoderSettings(270, 480, 30, 23, "veryfast", "Test", "Test");
        new FfmpegVideoEncoder(ffmpeg).encode(settings, silence, video, 60, (frame, g) -> {
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, 270, 480);
        }, 2, done -> { }, CancellationToken.none());
        QaCheck qa = new QaCheck(new Ffmpeg(ffmpeg), new Ffprobe(ffprobe));
        Path still = dir.resolve("standbild.png");
        qa.extractFrame(video, 0.5, still, CancellationToken.none());
        Path srt = dir.resolve("leer.srt");
        QaReport report = qa.run(video, srt, new QaCheck.Expectation(270, 480, 30, 60, 2, 1),
                List.of(0.5), List.of(still), dir, CancellationToken.none());
        assertThat(report.passed()).isFalse();
        assertThat(report.items()).filteredOn(i -> !i.passed()).extracting(QaReport.Item::name)
                .contains("Mindestlänge", "Keine Schwarzbilder (blackdetect)", "Ton hörbar (volumedetect)",
                        "Untertiteldatei (SRT)", "Bewegung im Bild");
    }
}
