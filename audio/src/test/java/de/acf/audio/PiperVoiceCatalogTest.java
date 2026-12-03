package de.acf.audio;

import de.acf.audio.piper.PiperVoice;
import de.acf.audio.piper.PiperVoiceCatalog;
import de.acf.core.AcfException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PiperVoiceCatalogTest {

    private static final String NEW_CONFIG = """
            {"audio": {"sample_rate": 22050}, "phoneme_id_map": {"c": [5], "ç": [40], "̧": [140]}}
            """;
    private static final String OLD_CONFIG = """
            {"audio": {"sample_rate": 16000}, "phoneme_id_map": {"ç": [40], "a": [14]}}
            """;

    private static void voice(Path dir, String file, String config) throws Exception {
        Files.write(dir.resolve(file), new byte[] {0});
        Files.writeString(dir.resolve(file + ".json"), config);
    }

    @Test
    void prefersBestQualityForTheStoryLanguage(@TempDir Path voices, @TempDir Path work) throws Exception {
        voice(voices, "de_DE-thorsten-low.onnx", NEW_CONFIG);
        voice(voices, "de_DE-thorsten-medium.onnx", NEW_CONFIG);
        voice(voices, "en_US-thorsten-high.onnx", NEW_CONFIG);
        PiperVoice voice = new PiperVoiceCatalog(voices, work).resolve("thorsten", "de");
        assertThat(voice.quality()).isEqualTo("medium");
        assertThat(voice.sampleRate()).isEqualTo(22_050);
        assertThat(voice.patched()).isFalse();
        assertThat(voice.config()).isEqualTo(voices.resolve("de_DE-thorsten-medium.onnx.json"));
    }

    @Test
    void olderVoicesGetTheCedillaFix(@TempDir Path voices, @TempDir Path work) throws Exception {
        voice(voices, "de-kerstin-low.onnx", OLD_CONFIG);
        PiperVoice voice = new PiperVoiceCatalog(voices, work).resolve("kerstin", "de");
        assertThat(voice.patched()).isTrue();
        assertThat(voice.sampleRate()).isEqualTo(16_000);
        assertThat(voice.config()).startsWith(work);
        String patched = Files.readString(voice.config());
        assertThat(patched).contains("\"c\" : [ 40 ]");
        // Die Originaldatei bleibt unverändert.
        assertThat(Files.readString(voices.resolve("de-kerstin-low.onnx.json"))).isEqualTo(OLD_CONFIG);
    }

    @Test
    void missingVoiceExplainsWhereToGetIt(@TempDir Path voices, @TempDir Path work) {
        assertThatThrownBy(() -> new PiperVoiceCatalog(voices, work).resolve("thorsten", "de"))
                .isInstanceOf(AcfException.class)
                .hasMessageContaining("thorsten")
                .hasMessageContaining("huggingface.co/rhasspy/piper-voices");
    }

    @Test
    void voiceWithoutConfigIsIgnored(@TempDir Path voices, @TempDir Path work) throws Exception {
        Files.write(voices.resolve("de_DE-thorsten-medium.onnx"), new byte[] {0});
        assertThatThrownBy(() -> new PiperVoiceCatalog(voices, work).resolve("thorsten", "de"))
                .isInstanceOf(AcfException.class);
    }
}
