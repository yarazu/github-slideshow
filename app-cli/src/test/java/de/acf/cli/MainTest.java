package de.acf.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class MainTest {

    private final TestConsole console = new TestConsole();

    private int run(String... args) {
        return console.run(args);
    }

    private String output() {
        return console.output();
    }

    @Test
    void helpListsOptionsAndExitCodes() {
        assertThat(run("--help")).isZero();
        assertThat(output()).contains("STORY", "--ffmpeg", "--piper", "--voices", "Rückgabewerte", "offline",
                "generieren", "schluessel", "videos", "laeufe", "--datenbank", "--projekt");
    }

    @Test
    void withoutStoryAndCommandUsageIsShown() {
        assertThat(run()).isEqualTo(Main.INPUT_ERROR);
        assertThat(output()).contains("Befehle:", "generieren");
    }

    @Test
    void missingStoryFileIsAnInputError(@TempDir Path dir) {
        assertThat(run(dir.resolve("gibt-es-nicht.json").toString(), dir.toString())).isEqualTo(Main.INPUT_ERROR);
        assertThat(output()).contains("FEHLER in der Story-Datei").contains("nicht gefunden");
    }

    @Test
    void invalidStoryIsReportedBeforeToolsAreNeeded(@TempDir Path dir) throws Exception {
        Path story = dir.resolve("story.json");
        Files.writeString(story, """
                {
                  "schemaVersion": 1, "title": "T", "language": "de",
                  "characters": [ {"id": "max", "name": "Max", "preset": "max"} ],
                  "scenes": [ { "number": 1, "background": "mondbasis",
                    "characters": [ {"id": "max", "position": 0.5} ],
                    "lines": [ {"speaker": "nova", "text": "Hallo"} ] } ]
                }
                """);
        assertThat(run(story.toString(), dir.resolve("out").toString(), "--ffmpeg", "/gibt/es/nicht"))
                .isEqualTo(Main.INPUT_ERROR);
        assertThat(output()).contains("Sprecher 'nova'").doesNotContain("FFmpeg:");
    }

    @Test
    void unknownBackgroundIsAnInputError(@TempDir Path dir) throws Exception {
        Path story = dir.resolve("story.json");
        Files.writeString(story, """
                {
                  "schemaVersion": 1, "title": "T", "language": "de",
                  "characters": [ {"id": "max", "name": "Max", "preset": "max"} ],
                  "scenes": [ { "number": 1, "background": "mondbasis",
                    "characters": [ {"id": "max", "position": 0.5} ],
                    "lines": [ {"speaker": "max", "text": "Hallo"} ] } ]
                }
                """);
        assertThat(run(story.toString(), dir.resolve("out").toString())).isEqualTo(Main.INPUT_ERROR);
        assertThat(output()).contains("mondbasis").contains("wohnzimmer");
    }

    @Test
    void missingToolsAreAnInputError(@TempDir Path dir) {
        Path sample = Path.of("samples/story-zukunft.json");
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve(sample))) {
            root = root.getParent();
        }
        assertThat(run(root.resolve(sample).toString(), dir.toString(), "--ffmpeg", dir.resolve("ffmpeg").toString()))
                .isEqualTo(Main.INPUT_ERROR);
        assertThat(output()).contains("FFmpeg: angegebener Pfad ist kein ausführbares Programm");
    }

    @Test
    void invalidCrfIsRejected(@TempDir Path dir) {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("samples/story-zukunft.json"))) {
            root = root.getParent();
        }
        assertThat(run(root.resolve("samples/story-zukunft.json").toString(), dir.toString(), "--crf", "99"))
                .isEqualTo(Main.INPUT_ERROR);
        assertThat(output()).contains("CRF muss zwischen 0 und 51 liegen");
    }
}
