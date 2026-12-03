package de.acf.core.character;

import de.acf.core.AcfException;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CharacterPresetsTest {

    @Test
    void builtInPresetsAreValid() {
        CharacterPreset max = CharacterPresets.builtIn("max");
        assertThat(max.rig()).isEqualTo(CharacterPreset.RIG_HUMAN);
        assertThat(max.voice()).isNotBlank();
        assertThat(max.color("shirt")).matches("#[0-9A-Fa-f]{6}");
        CharacterPreset nova = CharacterPresets.builtIn("nova");
        assertThat(nova.rig()).isEqualTo(CharacterPreset.RIG_DRONE);
    }

    @Test
    void rejectsUnknownOrInvalidIds() {
        assertThatThrownBy(() -> CharacterPresets.builtIn("gibtsnicht")).isInstanceOf(AcfException.class)
                .hasMessageContaining("nicht vorhanden");
        assertThatThrownBy(() -> CharacterPresets.builtIn("../max")).isInstanceOf(AcfException.class)
                .hasMessageContaining("Ungültige Preset-ID");
    }

    @Test
    void missingColorHasClearMessage() {
        assertThatThrownBy(() -> CharacterPresets.builtIn("max").color("umhang"))
                .isInstanceOf(AcfException.class).hasMessageContaining("umhang");
    }

    @Test
    void invalidPresetFileIsRejected(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception {
        Path file = dir.resolve("kaputt.json");
        Files.writeString(file, """
                {"presetVersion": 1, "id": "x", "name": "X", "rig": "dino", "description": "",
                 "voice": "thorsten", "scale": 9, "subtitleColor": "weiss", "hairStyle": "",
                 "outlineWidth": 5, "colors": {}}
                """);
        assertThatThrownBy(() -> CharacterPresets.read(file)).isInstanceOf(AcfException.class)
                .hasMessageContaining("rig").hasMessageContaining("scale").hasMessageContaining("subtitleColor");
    }
}
