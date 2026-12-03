package de.acf.audio.piper;

import de.acf.audio.AmplitudeEnvelope;
import de.acf.audio.PcmAudio;
import de.acf.audio.ToolPaths;
import de.acf.audio.WavFile;
import de.acf.audio.ffmpeg.Ffmpeg;
import de.acf.audio.ffmpeg.Ffprobe;
import de.acf.core.AcfException;
import de.acf.core.task.CancellationToken;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Echte Sprachausgabe mit Piper (offline). Wird übersprungen, wenn Piper, eine deutsche
 * Stimme "thorsten" oder FFmpeg nicht installiert sind (siehe README / scripts/setup-cloud.sh).
 */
class PiperIntegrationTest {

    private static ToolPaths tools() {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle.kts"))) {
            root = root.getParent();
        }
        try {
            return root == null ? null
                    : ToolPaths.resolve(ToolPaths.Overrides.none(), root.resolve("tools"), System.getenv());
        } catch (AcfException e) {
            return null;
        }
    }

    @Test
    void synthesizesGermanSpeechThatFfprobeCanMeasure(@TempDir Path dir) {
        ToolPaths tools = tools();
        assumeTrue(tools != null, "Piper/FFmpeg nicht installiert");
        PiperVoice voice;
        try {
            voice = new PiperVoiceCatalog(tools.voices(), dir).resolve("thorsten", "de");
        } catch (AcfException e) {
            assumeTrue(false, "Stimme 'thorsten' nicht installiert");
            return;
        }
        Path raw = dir.resolve("roh.wav");
        new PiperTts(tools.piper()).synthesize(voice, "Ich bin heute aus Versehen in die Zukunft gereist.", raw,
                CancellationToken.none());
        Path wav = dir.resolve("mono48k.wav");
        new Ffmpeg(tools.ffmpeg()).toMonoWav(raw, wav, 48_000, CancellationToken.none());

        PcmAudio audio = WavFile.read(wav);
        assertThat(audio.sampleRate()).isEqualTo(48_000);
        assertThat(audio.duration()).isBetween(1.5, 8.0);
        assertThat(audio.peak()).isGreaterThan(0.05);
        double measured = new Ffprobe(tools.ffprobe()).duration(wav, CancellationToken.none());
        assertThat(measured).isCloseTo(audio.duration(), within(0.05));

        float[] envelope = AmplitudeEnvelope.compute(audio);
        long loud = 0;
        for (float value : envelope) {
            if (value > 0.3f) {
                loud++;
            }
        }
        // Sprache hat viele laute Abschnitte (Silben), nicht nur Stille.
        assertThat(loud).isGreaterThan(envelope.length / 5);
    }
}
