package de.acf.core.json;

import de.acf.core.story.Action;
import de.acf.core.story.CameraMove;
import de.acf.core.story.Emotion;
import de.acf.core.story.Entrance;
import de.acf.core.story.Story;
import de.acf.core.story.StoryValidationException;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StoryJsonTest {

    static Path repoRoot() {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null && !Files.exists(dir.resolve("settings.gradle.kts"))) {
            dir = dir.getParent();
        }
        return dir;
    }

    private static final String MINIMAL = """
            {
              "schemaVersion": 1,
              "title": "Test",
              "language": "de",
              "characters": [ {"id": "max", "name": "Max", "preset": "max"} ],
              "scenes": [ {
                "number": 1,
                "background": "wohnzimmer",
                "camera": "push-in",
                "characters": [ {"id": "max", "position": 0.5, "entrance": "from-left"} ],
                "lines": [ {"speaker": "max", "text": "Hallo!", "emotion": "happy"} ]
              } ]
            }
            """;

    @Test
    void sampleStoryHasSixToEightScenesInGerman() {
        Story story = StoryJson.read(repoRoot().resolve("samples/story-zukunft.json"));
        assertThat(story.language()).isEqualTo("de");
        assertThat(story.scenes()).hasSizeBetween(6, 8);
        assertThat(story.lineCount()).isGreaterThanOrEqualTo(story.scenes().size());
        assertThat(story.characters()).extracting(c -> c.id()).contains("max");
    }

    @Test
    void parsesEnumsInLowercaseWithHyphenAndAppliesDefaults() {
        Story story = StoryJson.parse(MINIMAL);
        var scene = story.scenes().get(0);
        assertThat(scene.camera()).isEqualTo(CameraMove.PUSH_IN);
        assertThat(scene.characters().get(0).entrance()).isEqualTo(Entrance.FROM_LEFT);
        assertThat(scene.lines().get(0).emotion()).isEqualTo(Emotion.HAPPY);
        assertThat(scene.lines().get(0).action()).isEqualTo(Action.TALK);
        assertThat(scene.props()).isEmpty();
    }

    @Test
    void roundTripKeepsContent() {
        Story story = StoryJson.parse(MINIMAL);
        Story again = StoryJson.parse(StoryJson.toJson(story));
        assertThat(again).isEqualTo(story);
        assertThat(StoryJson.toJson(story)).contains("\"push-in\"").contains("\"from-left\"");
    }

    @Test
    void unknownFieldIsReportedWithPosition() {
        String json = MINIMAL.replace("\"camera\": \"push-in\",", "\"kamera\": \"push-in\",");
        assertThatThrownBy(() -> StoryJson.parse(json))
                .isInstanceOf(JsonFormatException.class)
                .hasMessageContaining("Unbekanntes Feld 'kamera'")
                .hasMessageContaining("Zeile");
    }

    @Test
    void invalidEnumValueIsReported() {
        String json = MINIMAL.replace("\"happy\"", "\"wütend\"");
        assertThatThrownBy(() -> StoryJson.parse(json))
                .isInstanceOf(JsonFormatException.class)
                .hasMessageContaining("wütend");
    }

    @Test
    void brokenJsonIsReported() {
        assertThatThrownBy(() -> StoryJson.parse("{ \"title\": "))
                .isInstanceOf(JsonFormatException.class);
    }

    @Test
    void missingFileHasClearMessage() {
        assertThatThrownBy(() -> StoryJson.read(Path.of("gibt-es-nicht.json")))
                .isInstanceOf(JsonFormatException.class)
                .hasMessageContaining("nicht gefunden");
    }

    @Test
    void validationCollectsAllProblems() {
        String json = MINIMAL
                .replace("\"speaker\": \"max\"", "\"speaker\": \"nova\"")
                .replace("\"position\": 0.5", "\"position\": 1.5");
        assertThatThrownBy(() -> StoryJson.parse(json))
                .isInstanceOf(StoryValidationException.class)
                .satisfies(e -> assertThat(((StoryValidationException) e).errors())
                        .anyMatch(m -> m.contains("Sprecher 'nova'"))
                        .anyMatch(m -> m.contains("zwischen 0 und 1")));
    }

    @Test
    void walkNeedsTargetPosition() {
        String json = MINIMAL.replace("\"emotion\": \"happy\"", "\"emotion\": \"happy\", \"action\": \"walk\"");
        assertThatThrownBy(() -> StoryJson.parse(json))
                .isInstanceOf(StoryValidationException.class)
                .hasMessageContaining("'to'");
    }

    @Test
    void propLineMustExist() {
        String json = MINIMAL.replace("\"camera\": \"push-in\",",
                "\"camera\": \"push-in\", \"props\": [ {\"type\": \"portal\", \"appearAtLine\": 3} ],");
        assertThatThrownBy(() -> StoryJson.parse(json))
                .isInstanceOf(StoryValidationException.class)
                .hasMessageContaining("appearAtLine");
    }
}
