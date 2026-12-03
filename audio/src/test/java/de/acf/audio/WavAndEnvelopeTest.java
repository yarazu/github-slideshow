package de.acf.audio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class WavAndEnvelopeTest {

    private static PcmAudio tone(int rate, double seconds, double frequency, double amplitude) {
        float[] samples = new float[(int) Math.round(rate * seconds)];
        for (int i = 0; i < samples.length; i++) {
            samples[i] = (float) (amplitude * Math.sin(2 * Math.PI * frequency * i / rate));
        }
        return new PcmAudio(rate, samples);
    }

    @Test
    void writeAndReadKeepsSamplesWithin16BitPrecision(@TempDir Path dir) {
        PcmAudio original = tone(48_000, 0.5, 440, 0.5);
        Path file = dir.resolve("ton.wav");
        WavFile.write(file, original);
        PcmAudio read = WavFile.read(file);
        assertThat(read.sampleRate()).isEqualTo(48_000);
        assertThat(read.samples()).hasSameSizeAs(original.samples());
        for (int i = 0; i < read.samples().length; i += 97) {
            assertThat((double) read.samples()[i]).isCloseTo(original.samples()[i], within(1.0 / 16_000));
        }
        assertThat(read.duration()).isCloseTo(0.5, within(1e-9));
        assertThat(read.peak()).isCloseTo(0.5, within(0.001));
    }

    @Test
    void stereoFilesAreMixedToMono(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("stereo.wav");
        short[][] frames = {{1000, 3000}, {-2000, 2000}, {16000, 16000}};
        Files.write(file, wav16(2, 22_050, frames));
        PcmAudio audio = WavFile.read(file);
        assertThat(audio.sampleRate()).isEqualTo(22_050);
        assertThat(audio.samples()).hasSize(3);
        assertThat((double) audio.samples()[0]).isCloseTo(2000 / 32768.0, within(1e-4));
        assertThat((double) audio.samples()[1]).isCloseTo(0, within(1e-4));
        assertThat((double) audio.samples()[2]).isCloseTo(16000 / 32768.0, within(1e-4));
    }

    @Test
    void invalidWavHasClearMessage(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("kaputt.wav");
        Files.writeString(file, "keine WAV-Datei");
        assertThatThrownBy(() -> WavFile.read(file)).hasMessageContaining("kaputt.wav");
    }

    @Test
    void envelopeFollowsLoudnessAndIsQuietInSilence() {
        int rate = 16_000;
        float[] samples = new float[rate * 2];
        PcmAudio loud = tone(rate, 1, 200, 0.6);
        System.arraycopy(loud.samples(), 0, samples, 0, loud.samples().length);
        float[] envelope = AmplitudeEnvelope.compute(new PcmAudio(rate, samples));
        assertThat(envelope.length).isCloseTo((int) (2 * AmplitudeEnvelope.RATE), within(2));
        assertThat(envelope[50]).isGreaterThan(0.8f);
        assertThat(envelope[150]).isLessThan(0.05f);
        for (float value : envelope) {
            assertThat(value).isBetween(0f, 1f);
        }
    }

    @Test
    void normalizeSpeechReachesTargetWithoutClipping() {
        PcmAudio quiet = tone(16_000, 1, 300, 0.05);
        PcmAudio normalized = AmplitudeEnvelope.normalizeSpeech(quiet, 0.1, 0.89);
        double rms = Math.sqrt(sumOfSquares(normalized.samples()) / normalized.samples().length);
        assertThat(rms).isCloseTo(0.1, within(0.005));
        PcmAudio loud = tone(16_000, 1, 300, 0.99);
        assertThat(AmplitudeEnvelope.normalizeSpeech(loud, 0.9, 0.89).peak()).isLessThanOrEqualTo(0.8901);
    }

    @Test
    void voiceTrackPlacesPartsAtTheirStartTime() {
        PcmAudio part = new PcmAudio(1000, new float[] {0.5f, 0.5f, 0.5f, 0.5f});
        PcmAudio mixed = VoiceTrack.mix(1000, 0.02, List.of(new VoiceTrack.Part(part, 0.005),
                new VoiceTrack.Part(part, 0.018)));
        assertThat(mixed.samples()).hasSize(20);
        assertThat(mixed.samples()[4]).isZero();
        assertThat(mixed.samples()[5]).isEqualTo(0.5f);
        assertThat(mixed.samples()[8]).isEqualTo(0.5f);
        assertThat(mixed.samples()[9]).isZero();
        // Was über das Ende hinausragt, wird abgeschnitten.
        assertThat(mixed.samples()[19]).isEqualTo(0.5f);
    }

    private static double sumOfSquares(float[] samples) {
        double sum = 0;
        for (float s : samples) {
            sum += s * s;
        }
        return sum;
    }

    /** Baut eine PCM-16-WAV-Datei von Hand (unabhängig von {@link WavFile}). */
    static byte[] wav16(int channels, int rate, short[][] frames) {
        int dataBytes = frames.length * channels * 2;
        ByteBuffer buffer = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN);
        buffer.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + dataBytes);
        buffer.put("WAVE".getBytes(StandardCharsets.US_ASCII));
        buffer.put("fmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16).putShort((short) 1)
                .putShort((short) channels).putInt(rate).putInt(rate * channels * 2)
                .putShort((short) (channels * 2)).putShort((short) 16);
        buffer.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(dataBytes);
        for (short[] frame : frames) {
            for (short sample : frame) {
                buffer.putShort(sample);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(buffer.array());
        return out.toByteArray();
    }
}
