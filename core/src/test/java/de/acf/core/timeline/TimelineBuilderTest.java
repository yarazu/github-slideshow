package de.acf.core.timeline;

import de.acf.core.json.StoryJson;
import de.acf.core.story.Story;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class TimelineBuilderTest {

    private static final String STORY = """
            {
              "schemaVersion": 1, "title": "T", "language": "de",
              "characters": [ {"id": "a", "name": "A", "preset": "max"}, {"id": "b", "name": "B", "preset": "nova"} ],
              "scenes": [
                { "number": 1, "background": "wohnzimmer", "pauseBefore": 0.5, "pauseAfter": 1.0,
                  "characters": [ {"id": "a", "position": 0.3}, {"id": "b", "position": 0.7} ],
                  "lines": [ {"speaker": "a", "text": "Eins.", "pauseAfter": 0.2}, {"speaker": "b", "text": "Zwei."} ] },
                { "number": 2, "background": "zeitamt",
                  "characters": [ {"id": "a", "position": 0.5, "entrance": "fall"} ],
                  "lines": [ {"speaker": "a", "text": "Drei."} ] }
              ]
            }
            """;

    @Test
    void sceneDurationIsMeasuredAudioPlusPauses() {
        Story story = StoryJson.parse(STORY);
        Timeline timeline = TimelineBuilder.build(story, new double[][] {{2.0, 3.0}, {1.5}});
        SceneTiming first = timeline.scenes().get(0);
        assertThat(first.start()).isZero();
        assertThat(first.lines().get(0).start()).isCloseTo(0.5, within(1e-9));
        assertThat(first.lines().get(0).end()).isCloseTo(2.5, within(1e-9));
        assertThat(first.lines().get(1).start()).isCloseTo(2.7, within(1e-9));
        assertThat(first.end()).isCloseTo(2.7 + 3.0 + 1.0, within(1e-9));

        SceneTiming second = timeline.scenes().get(1);
        assertThat(second.start()).isEqualTo(first.end());
        // Beim Fallen darf erst nach der Landung gesprochen werden.
        assertThat(second.leadIn()).isCloseTo(Staging.speakableAfter(de.acf.core.story.Entrance.FALL), within(1e-9));
        assertThat(timeline.duration()).isEqualTo(second.end());
    }

    @Test
    void sceneIndexAndFrameCount() {
        Story story = StoryJson.parse(STORY);
        Timeline timeline = TimelineBuilder.build(story, new double[][] {{2.0, 3.0}, {1.5}});
        assertThat(timeline.sceneIndexAt(0)).isZero();
        assertThat(timeline.sceneIndexAt(timeline.scenes().get(1).start() + 0.01)).isEqualTo(1);
        assertThat(timeline.sceneIndexAt(timeline.duration() + 5)).isEqualTo(1);
        assertThat(timeline.frameCount(30)).isEqualTo((int) Math.ceil(timeline.duration() * 30 - 1e-9));
        assertThat(timeline.lines()).hasSize(3);
    }

    @Test
    void rejectsMissingOrInvalidDurations() {
        Story story = StoryJson.parse(STORY);
        assertThatThrownBy(() -> TimelineBuilder.build(story, new double[][] {{2.0}, {1.5}}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TimelineBuilder.build(story, new double[][] {{2.0, Double.NaN}, {1.5}}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ungültige Audiolänge");
    }

    @Test
    void stagingPositions() {
        assertThat(Staging.worldX(0)).isEqualTo((Staging.WORLD_WIDTH - Staging.FRAME_WIDTH) / 2);
        assertThat(Staging.worldX(1) - Staging.worldX(0)).isEqualTo(Staging.FRAME_WIDTH);
        assertThat(Staging.walkDuration(0, 1)).isGreaterThan(Staging.walkDuration(0, 0.5));
    }
}
