package de.acf.core.character;

import de.acf.core.AcfException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CharacterPresetsTest {

    /** Max im Format von Meilenstein 1 (ohne formatVersion, Farben mit Schattierungen). */
    static final String MAX_V1 = """
            {"presetVersion": 1, "id": "max", "name": "Max", "rig": "human",
             "description": "25 Jahre", "voice": "thorsten", "scale": 1.0, "subtitleColor": "#FFFFFF",
             "hairStyle": "spiky", "outlineWidth": 7,
             "colors": {"outline": "#1E1B2E", "skin": "#F6C9A4", "skinShade": "#E3A982", "hair": "#6B3B22",
                        "hairShade": "#4E2A17", "shirt": "#2F80ED", "shirtShade": "#2164C4", "pants": "#2A2C3A",
                        "pantsShade": "#1D1E28", "shoes": "#F7F7F7", "shoeSole": "#C9CED8", "eyeWhite": "#FFFFFF",
                        "pupil": "#2A211C", "mouth": "#6B1F2E", "tongue": "#EE7A8A", "teeth": "#FFFFFF",
                        "blush": "#FF8F8F"}}
            """;

    @Test
    void builtInPresetsAreValid() {
        CharacterPreset max = CharacterPresets.builtIn("max");
        assertThat(max.rig()).isEqualTo(CharacterPreset.RIG_HUMAN);
        assertThat(max.formatVersion()).isEqualTo(CharacterPreset.FORMAT_VERSION);
        assertThat(max.voice()).isEqualTo("thorsten");
        assertThat(max.color("top")).isEqualTo("#2F80ED");
        assertThat(max.appearanceSummary()).contains("Erwachsen", "Strubbelig", "T-Shirt", "Lange Hose");
        CharacterPreset nova = CharacterPresets.builtIn("nova");
        assertThat(nova.rig()).isEqualTo(CharacterPreset.RIG_DRONE);
        assertThat(nova.hairStyle()).isNull();
    }

    @Test
    void formatOneIsUpgradedOnRead() {
        CharacterPreset max = CharacterPresets.parse(MAX_V1, "Test");
        assertThat(max.formatVersion()).isEqualTo(2);
        assertThat(max.presetVersion()).isEqualTo(1);
        assertThat(max.body()).isEqualTo(BodyType.AVERAGE);
        assertThat(max.age()).isEqualTo(AgeGroup.ADULT);
        assertThat(max.hairStyle()).isEqualTo(HairStyle.SPIKY);
        assertThat(max.top()).isEqualTo(TopStyle.TSHIRT);
        assertThat(max.bottom()).isEqualTo(BottomStyle.PANTS);
        assertThat(max.colors()).containsEntry("top", "#2F80ED").containsEntry("bottom", "#2A2C3A")
                .containsEntry("eyes", "#2A211C").doesNotContainKeys("shirt", "skinShade", "teeth");
    }

    @Test
    void newerFormatIsRejectedWithHint() {
        assertThatThrownBy(() -> CharacterPresets.parse("{\"formatVersion\": 9}", "Test"))
                .isInstanceOf(AcfException.class).hasMessageContaining("Format 9").hasMessageContaining("aktualisieren");
    }

    @Test
    void jsonRoundTripKeepsEverything() {
        CharacterPreset max = CharacterPresets.builtIn("max");
        String json = CharacterPresets.toJson(max);
        assertThat(json).contains("\"hairStyle\" : \"spiky\"", "\"top\" : \"tshirt\"");
        assertThat(CharacterPresets.parse(json, "Test")).isEqualTo(max);
        assertThat(CharacterPresets.toJson(CharacterPresets.parse(json, "Test"))).isEqualTo(json);
    }

    @Test
    void humanNeedsAllPartsAndColorsAndDronesHaveNoClothes() {
        CharacterPreset max = CharacterPresets.builtIn("max");
        CharacterPreset broken = new CharacterPreset(2, 1, "x", "X", "human", "", "", "thorsten", "#FFFFFF", 1, 7,
                null, null, null, null, null, java.util.Map.of("skin", "#FFFFFF"));
        assertThat(CharacterPresets.validate(broken)).anySatisfy(e -> assertThat(e).contains("Körperform"))
                .anySatisfy(e -> assertThat(e).contains("Frisur"))
                .anySatisfy(e -> assertThat(e).contains("'top' fehlt"));
        CharacterPreset drone = new CharacterPreset(2, 1, "d", "D", "drone", "", "", "kerstin", "#FFFFFF", 1, 7,
                max.body(), null, null, null, null, java.util.Map.of());
        assertThat(CharacterPresets.validate(drone)).anySatisfy(e -> assertThat(e).contains("Drohnen"));
    }

    @Test
    void rejectsUnknownOrInvalidIds() {
        assertThatThrownBy(() -> CharacterPresets.builtIn("gibtsnicht")).isInstanceOf(AcfException.class)
                .hasMessageContaining("nicht vorhanden");
        assertThatThrownBy(() -> CharacterPresets.builtIn("../max")).isInstanceOf(AcfException.class)
                .hasMessageContaining("Ungültige Preset-ID");
    }

    @Test
    void missingColorHasClearMessageAndOptionalColorsHaveDefaults() {
        CharacterPreset max = CharacterPresets.builtIn("max");
        assertThatThrownBy(() -> max.color("umhang")).isInstanceOf(AcfException.class).hasMessageContaining("umhang");
        CharacterPreset noEyes = CharacterPresets.parse(CharacterPresets.toJson(max).replace(
                "\"eyes\" : \"#2A211C\",", ""), "Test");
        assertThat(noEyes.color("eyes")).isEqualTo(CharacterPreset.DEFAULT_COLORS.get("eyes"));
    }

    @Test
    void invalidPresetFileIsRejected(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("kaputt.json");
        Files.writeString(file, """
                {"formatVersion": 2, "presetVersion": 1, "id": "x", "name": "X", "rig": "dino", "description": "",
                 "personality": "", "voice": "thorsten", "scale": 9, "subtitleColor": "weiss",
                 "outlineWidth": 5, "colors": {}}
                """);
        assertThatThrownBy(() -> CharacterPresets.read(file)).isInstanceOf(AcfException.class)
                .hasMessageContaining("rig").hasMessageContaining("scale").hasMessageContaining("subtitleColor");
    }

    @Test
    void slugsAndLibrary() {
        assertThat(CharacterPresets.slug("Lena Müller")).isEqualTo("lena-mueller");
        assertThat(CharacterPresets.slug("  !! ")).isEqualTo("figur");
        CharacterPreset lena = CharacterPresets.builtIn("max").copyAs("lena", "Lena");
        CharacterLibrary library = CharacterLibrary.of(List.of(lena));
        assertThat(library.get("lena").name()).isEqualTo("Lena");
        assertThat(library.isBuiltIn("max")).isTrue();
        assertThat(library.isBuiltIn("lena")).isFalse();
        assertThat(library.freeId("Lena")).isEqualTo("lena-2");
        assertThat(library.freeId("Max")).isEqualTo("max-2");
        assertThatThrownBy(() -> library.get("otto")).hasMessageContaining("gibt es nicht").hasMessageContaining("lena");
        assertThatThrownBy(() -> CharacterLibrary.of(List.of(lena.copyAs("max", "Max 2"))))
                .hasMessageContaining("reserviert");
    }
}
