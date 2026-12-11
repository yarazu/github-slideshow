package de.acf.core.direction;

import de.acf.core.json.StoryJson;
import de.acf.core.story.Action;
import de.acf.core.story.CameraMove;
import de.acf.core.story.DialogLine;
import de.acf.core.story.Gesture;
import de.acf.core.story.HeadMove;
import de.acf.core.story.Scene;
import de.acf.core.story.Story;
import de.acf.core.story.StoryValidator;
import de.acf.core.story.Transition;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SceneDirectorTest {

    static final String STORY = """
            {"schemaVersion": 1, "title": "Regie", "language": "de",
             "characters": [{"id": "lena", "name": "Lena", "preset": "max"}, {"id": "mia", "name": "Mia", "preset": "max"}],
             "scenes": [
               {"number": 1, "beat": "hook", "background": "wohnzimmer",
                "characters": [{"id": "lena", "position": 0.3}, {"id": "mia", "position": 0.7}],
                "lines": [
                  {"speaker": "lena", "text": "Hallo Mia, schön dich zu sehen!", "emotion": "happy"},
                  {"speaker": "mia", "text": "Schau mal, da drüben fliegt etwas.", "emotion": "surprised"},
                  {"speaker": "lena", "text": "Ja, ich sehe es auch.", "emotion": "neutral"},
                  {"speaker": "mia", "text": "Ich habe Angst.", "emotion": "scared"},
                  {"speaker": "mia", "text": "Immer noch Angst.", "emotion": "scared"},
                  {"speaker": "lena", "text": "Warum fliegt das hier herum?", "emotion": "confused"},
                  {"speaker": "mia", "text": "Nein, das ist bestimmt nur ein Vogel.", "emotion": "angry"},
                  {"speaker": "lena", "text": "Ich zeige nichts.", "emotion": "angry", "gesture": "none", "head": "turn"}
                ]},
               {"number": 2, "beat": "konflikt", "background": "wohnzimmer",
                "characters": [{"id": "lena", "position": 0.3}],
                "lines": [{"speaker": "lena", "text": "Gleicher Raum."}]},
               {"number": 3, "beat": "spannungsaufbau", "background": "park", "time": "day",
                "characters": [{"id": "lena", "position": 0.3, "entrance": "from-left"}],
                "lines": [{"speaker": "lena", "text": "Neuer Ort."}]},
               {"number": 4, "beat": "hoehepunkt", "background": "strand", "time": "day",
                "characters": [{"id": "lena", "position": 0.3}],
                "lines": [{"speaker": "lena", "text": "Höhepunkt."}]},
               {"number": 5, "beat": "aufloesung", "background": "kueche", "time": "night", "camera": "static",
                "transition": "wipe", "characters": [{"id": "lena", "position": 0.3}],
                "lines": [{"speaker": "lena", "text": "Ausdrücklich gewählt."}]},
               {"number": 6, "beat": "abschluss", "background": "park", "time": "night",
                "characters": [{"id": "lena", "position": 0.3}],
                "lines": [{"speaker": "lena", "text": "Ende."}]}
             ]}
            """;

    @Test
    void rulesFillOnlyWhatTheStoryLeavesOpen() {
        Story directed = SceneDirector.direct(StoryJson.parse(STORY));
        List<DialogLine> lines = directed.scenes().get(0).lines();
        assertThat(lines.get(0).gesture()).as("Begrüßung").isEqualTo(Gesture.WAVE);
        assertThat(lines.get(0).lookAt()).as("Name genannt").isEqualTo("mia");
        assertThat(lines.get(1).gesture()).as("Hinweiswort").isEqualTo(Gesture.POINT);
        assertThat(lines.get(2).head()).as("Ja").isEqualTo(HeadMove.NOD);
        assertThat(lines.get(3).action()).as("erstes Mal verängstigt").isEqualTo(Action.STARTLE);
        assertThat(lines.get(3).head()).isEqualTo(HeadMove.TURN);
        assertThat(lines.get(4).action()).as("nur einmal erschrecken").isEqualTo(Action.TALK);
        assertThat(lines.get(5).gesture()).as("verwirrt/warum").isEqualTo(Gesture.SHRUG);
        assertThat(lines.get(6).head()).as("Nein").isEqualTo(HeadMove.SHAKE);
        assertThat(lines.get(6).gesture()).as("wütend mit Gegenüber").isEqualTo(Gesture.POINT);
        assertThat(lines.get(7).gesture()).as("ausdrücklich keine Geste").isEqualTo(Gesture.NONE);
        assertThat(lines.get(7).head()).as("ausdrücklich gewählt").isEqualTo(HeadMove.TURN);

        List<Scene> scenes = directed.scenes();
        assertThat(scenes).extracting(Scene::camera).containsExactly(CameraMove.PUSH_IN, CameraMove.PUSH_IN,
                CameraMove.PAN_RIGHT, CameraMove.PUSH_IN, CameraMove.STATIC, CameraMove.PULL_OUT);
        assertThat(scenes).extracting(Scene::transition).containsExactly(Transition.CUT, Transition.CUT,
                Transition.WIPE, Transition.ZOOM, Transition.WIPE, Transition.FADE);
        assertThat(StoryValidator.validate(directed)).isEmpty();
    }

    @Test
    void sameStoryGivesTheSameDirection() {
        Story story = StoryJson.parse(STORY);
        assertThat(SceneDirector.direct(story)).isEqualTo(SceneDirector.direct(story));
        Story twice = SceneDirector.direct(SceneDirector.direct(story));
        assertThat(twice).isEqualTo(SceneDirector.direct(story));
    }

    @Test
    void newFieldsAreValidatedAndSurviveJson() {
        Story story = StoryJson.parse("""
                {"schemaVersion": 1, "title": "T", "language": "de", "style": "comic",
                 "characters": [{"id": "a", "name": "A", "preset": "max"}, {"id": "b", "name": "B", "preset": "max"}],
                 "scenes": [{"number": 1, "background": "park", "time": "night", "color": "#123456", "transition": "fade",
                   "characters": [{"id": "a", "position": 0.2}, {"id": "b", "position": 0.8}],
                   "lines": [{"speaker": "a", "text": "x", "action": "meet", "toward": "b", "gesture": "wave",
                              "head": "nod", "lookAt": "b", "emotion": "confused"}]}]}
                """);
        assertThat(StoryJson.parse(StoryJson.toJson(story))).isEqualTo(story);
        assertThat(StoryValidator.validate(story)).isEmpty();

        String bad = """
                {"schemaVersion": 1, "title": "T", "language": "de",
                 "characters": [{"id": "a", "name": "A", "preset": "max"}],
                 "scenes": [{"number": 1, "background": "park", "color": "lila",
                   "characters": [{"id": "a", "position": 0.2}],
                   "lines": [{"speaker": "a", "text": "x", "action": "meet"},
                             {"speaker": "a", "text": "y", "action": "walk", "toward": "a"},
                             {"speaker": "a", "text": "z", "lookAt": "otto"},
                             {"speaker": "a", "text": "w", "action": "cheer", "gesture": "wave"},
                             {"speaker": "a", "text": "v", "action": "sit", "toward": "a"}]}]}
                """;
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> StoryJson.parse(bad))
                .isInstanceOfSatisfying(de.acf.core.story.StoryValidationException.class, e -> assertThat(e.errors())
                        .anySatisfy(m -> assertThat(m).contains("'color' muss eine Farbe"))
                        .anySatisfy(m -> assertThat(m).contains("Bei action 'meet' fehlt die Figur 'toward'"))
                        .anySatisfy(m -> assertThat(m).contains("'toward' darf nicht die sprechende Figur"))
                        .anySatisfy(m -> assertThat(m).contains("'lookAt': Figur 'otto'"))
                        .anySatisfy(m -> assertThat(m).contains("Geste doppelt"))
                        .anySatisfy(m -> assertThat(m).contains("'toward' ist nur bei action 'walk' oder 'meet'")));
}
}
