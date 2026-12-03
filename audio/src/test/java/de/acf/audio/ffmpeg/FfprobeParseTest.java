package de.acf.audio.ffmpeg;

import de.acf.audio.ToolException;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class FfprobeParseTest {

    /** Auszug aus einer echten Ausgabe von {@code ffprobe -print_format json -show_format -show_streams}. */
    private static final String JSON = """
            {
              "streams": [
                { "index": 0, "codec_name": "h264", "codec_type": "video", "width": 1080, "height": 1920,
                  "pix_fmt": "yuv420p", "r_frame_rate": "30/1", "avg_frame_rate": "30/1",
                  "duration": "100.466667", "nb_frames": "3014" },
                { "index": 1, "codec_name": "aac", "codec_type": "audio", "sample_rate": "48000",
                  "channels": 2, "duration": "100.469333" }
              ],
              "format": { "format_name": "mov,mp4,m4a,3gp,3g2,mj2", "duration": "100.469333" }
            }
            """;

    @Test
    void parsesStreamsAndFormat() {
        MediaInfo info = Ffprobe.parse(JSON, Path.of("video.mp4"));
        assertThat(info.formatName()).contains("mp4");
        assertThat(info.duration()).isCloseTo(100.469333, within(1e-6));
        MediaInfo.Stream video = info.firstVideo().orElseThrow();
        assertThat(video.codecName()).isEqualTo("h264");
        assertThat(video.width()).isEqualTo(1080);
        assertThat(video.height()).isEqualTo(1920);
        assertThat(video.pixelFormat()).isEqualTo("yuv420p");
        assertThat(video.frameRate()).isCloseTo(30, within(1e-9));
        MediaInfo.Stream audio = info.firstAudio().orElseThrow();
        assertThat(audio.sampleRate()).isEqualTo(48_000);
        assertThat(audio.channels()).isEqualTo(2);
        assertThat(info.count("audio")).isEqualTo(1);
    }

    @Test
    void frameRatesAreParsedFromFractions() {
        assertThat(Ffprobe.rate("30000/1001")).isCloseTo(29.97, within(0.001));
        assertThat(Ffprobe.rate("25")).isEqualTo(25);
        assertThat(Ffprobe.rate("0/0")).isNaN();
    }

    @Test
    void brokenOutputIsReported() {
        assertThatThrownBy(() -> Ffprobe.parse("kein json", Path.of("x.mp4")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("x.mp4");
    }
}
