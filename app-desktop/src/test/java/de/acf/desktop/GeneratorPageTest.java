package de.acf.desktop;

import de.acf.ai.key.ApiKeys;
import de.acf.ai.testing.MockAnthropicServer;
import de.acf.persistence.RunRepository;
import de.acf.persistence.RunStatus;
import de.acf.persistence.VideoRepository;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import static de.acf.desktop.FxTestSupport.onFx;
import static de.acf.desktop.FxTestSupport.run;
import static org.assertj.core.api.Assertions.assertThat;

class GeneratorPageTest {

    /** Kurze Geschichte (eine Szene, zwei Zeilen): echter Lauf in wenigen Sekunden. */
    static final String SHORT_STORY = """
            {
              "schemaVersion": 1, "title": "Kurztest", "language": "de",
              "characters": [ {"id": "max", "name": "Max", "preset": "max"} ],
              "scenes": [ { "number": 1, "background": "wohnzimmer", "camera": "static",
                "characters": [ {"id": "max", "position": 0.5} ],
                "lines": [ {"speaker": "max", "text": "Hallo, das ist ein kurzer Test.", "action": "gesture"},
                           {"speaker": "max", "text": "Und schon vorbei.", "emotion": "happy"} ] } ]
            }
            """;

    @TempDir
    Path dir;
    private FxTestSupport.App app;

    @AfterEach
    void close() {
        if (app != null) {
            app.close();
        }
    }

    private void openGenerator(AppServices.Config config) {
        app = FxTestSupport.open(config);
        run(() -> app.<ToggleButton>find("nav-generator").fire());
    }

    private void waitForResult(Duration timeout) {
        FxTestSupport.waitUntil("Ergebnis", timeout, () -> app.find("ergebnis").isVisible());
    }

    private String resultMessage() {
        return onFx(() -> app.<Label>find("ergebnis-meldung").getText());
    }

    private StepList steps() {
        return app.find("schritte");
    }

    private static long ffmpegProcesses() {
        return ProcessHandle.current().descendants().filter(ProcessHandle::isAlive)
                .filter(p -> p.info().command().orElse("").contains("ffmpeg")).count();
    }

    @Test
    void storyFileBecomesAVideoThatCanBeOpenedAndAppearsOnTheDashboard() throws Exception {
        AppServices.Config config = FxTestSupport.config(dir, new FxTestSupport.MemoryKeyStore(true), null);
        FxTestSupport.assumeTools(config);
        Path story = Files.writeString(dir.resolve("kurz.json"), SHORT_STORY);
        openGenerator(config);
        assertThat(onFx(() -> FxTestSupport.texts(app.find("kostenschaetzung")))).isNotEmpty();

        run(() -> {
            app.<RadioButton>find("quelle-datei").fire();
            app.<TextField>find("story-datei").setText(story.toString());
            app.<Button>find("start").fire();
        });
        assertThat(onFx(() -> app.<Button>find("start").isDisabled())).isTrue();
        assertThat(onFx(() -> app.<Button>find("abbrechen").isDisabled())).isFalse();
        waitForResult(Duration.ofSeconds(120));

        // Kurze Story: Video entsteht, die Mindestlänge von 60 s wird bewusst nicht erreicht.
        assertThat(resultMessage()).startsWith("Video erzeugt, aber die QA-Prüfung ist nicht bestanden");
        assertThat(onFx(() -> steps().states())).containsExactly("CHECK:DONE", "SPEECH:DONE", "FRAMES:DONE",
                "QA:DONE");
        assertThat(onFx(() -> app.<Button>find("start").isDisabled())).isFalse();
        assertThat(onFx(() -> app.<Button>find("abbrechen").isDisabled())).isTrue();

        var video = new VideoRepository(app.services().database()).forRun(1);
        assertThat(video).singleElement().satisfies(v -> assertThat(v.path()).exists());
        Path file = video.get(0).path();
        assertThat(file.getParent().getParent()).isEqualTo(dir.resolve("ausgabe").toAbsolutePath());

        run(() -> app.<Button>find("video-extern").fire());
        run(() -> app.<Button>find("ordner-oeffnen").fire());
        assertThat(app.opened()).containsExactly(file.toUri().toString(), file.getParent().toUri().toString());

        run(() -> app.<ToggleButton>find("nav-dashboard").fire());
        FxTestSupport.waitUntil("Dashboard", Duration.ofSeconds(10),
                () -> app.scene().lookup("#kennzahl-videos-gesamt") instanceof Label l && l.getText().equals("1"));
        assertThat(onFx(() -> app.<Label>find("kennzahl-videos-heute").getText())).isEqualTo("1");
        assertThat(onFx(() -> app.<Label>find("kennzahl-qa").getText())).isEqualTo("1");
        assertThat(onFx(() -> app.<javafx.scene.control.TableView<?>>find("dashboard-laeufe").getItems())).hasSize(1);
    }

    @Test
    void cancelStopsTheRunIncludingFfmpeg() {
        AppServices.Config config = FxTestSupport.config(dir, new FxTestSupport.MemoryKeyStore(true), null);
        FxTestSupport.assumeTools(config);
        openGenerator(config);
        run(() -> {
            app.<RadioButton>find("quelle-beispiel").fire();
            app.<Button>find("start").fire();
        });
        FxTestSupport.waitUntil("Bilder rendern", Duration.ofSeconds(120),
                () -> steps().states().contains("FRAMES:RUNNING"));
        FxTestSupport.waitUntil("FFmpeg läuft", Duration.ofSeconds(30), () -> ffmpegProcesses() > 0);
        run(() -> app.<Button>find("abbrechen").fire());
        assertThat(onFx(() -> app.<Button>find("abbrechen").getText())).isEqualTo("Wird abgebrochen …");
        waitForResult(Duration.ofSeconds(30));

        assertThat(resultMessage()).startsWith("Abgebrochen.");
        assertThat(onFx(() -> steps().states())).contains("FRAMES:CANCELLED", "QA:WAITING");
        assertThat(ffmpegProcesses()).as("kein FFmpeg-Prozess mehr").isZero();
        assertThat(new RunRepository(app.services().database()).find(1).orElseThrow().status())
                .isEqualTo(RunStatus.CANCELLED);
        assertThat(onFx(() -> app.window().generator().isRunning())).isFalse();
    }

    @Test
    void withoutKeyTheStartExplainsWhatToDo() {
        openGenerator(FxTestSupport.config(dir, new FxTestSupport.MemoryKeyStore(true), null));
        run(() -> {
            app.<TextField>find("thema").setText("Ein Roboter lernt Kochen");
            app.<Button>find("start").fire();
        });
        assertThat(onFx(() -> app.<Label>find("formular-fehler").getText()))
                .startsWith("Kein Anthropic-API-Schlüssel hinterlegt. Bitte unter „Integrationen“");
        assertThat(onFx(() -> app.window().generator().isRunning())).isFalse();
    }

    @Test
    void missingFfmpegIsReportedWithInstallHints() {
        AppServices.Config base = FxTestSupport.config(dir, new FxTestSupport.MemoryKeyStore(true), null);
        Map<String, String> noPath = new HashMap<>();
        noPath.put("PATH", dir.resolve("leer").toString());
        AppServices.Config config = new AppServices.Config(base.dbFile(), dir.resolve("keine-tools"), noPath,
                base.keyStore(), base.anthropicBaseUrl(), 0, base.priceFile(), base.outputRoot());
        openGenerator(config);
        run(() -> {
            app.<RadioButton>find("quelle-beispiel").fire();
            app.<Button>find("start").fire();
        });
        waitForResult(Duration.ofSeconds(20));
        assertThat(resultMessage()).startsWith("Eingabe oder Einrichtung fehlerhaft: Benötigte Programme fehlen")
                .contains("FFmpeg").contains("winget install Gyan.FFmpeg").contains("Einstellungen")
                .doesNotContain("Exception");
    }

    @Test
    void apiErrorFromClaudeIsShownAsMessageAndRecorded() throws Exception {
        FxTestSupport.MemoryKeyStore store = new FxTestSupport.MemoryKeyStore(true);
        store.save(ApiKeys.ANTHROPIC, "sk-ant-api03-nurfuertestsnichtecht-0123456789-wxyz");
        try (MockAnthropicServer server = new MockAnthropicServer()) {
            server.replyError(401, "authentication_error", "invalid x-api-key");
            AppServices.Config config = FxTestSupport.config(dir, store, server.baseUrl());
            FxTestSupport.assumeTools(config);
            openGenerator(config);
            FxTestSupport.waitUntil("Kostenschätzung", Duration.ofSeconds(10),
                    () -> app.scene().lookup("#kosten-typisch") != null);
            assertThat(onFx(() -> app.<Label>find("kosten-typisch").getText())).matches("ca\\. \\d+,\\d+ USD");
            run(() -> {
                app.<TextField>find("thema").setText("Ein Roboter lernt Kochen");
                app.<Button>find("start").fire();
            });
            waitForResult(Duration.ofSeconds(30));
            assertThat(resultMessage()).startsWith("Fehler bei Claude: Story-Erzeugung: ")
                    .doesNotContain("Exception").doesNotContain("nurfuertests");
            assertThat(onFx(() -> steps().states())).first().isEqualTo("STORY:FAILED");
            assertThat(server.requests()).hasSize(1);
            assertThat(new RunRepository(app.services().database()).find(1).orElseThrow().status())
                    .isEqualTo(RunStatus.FAILED);
        }
    }

    @Test
    void unavailableOptionsAreVisibleButCannotBeChosen() {
        openGenerator(FxTestSupport.config(dir, new FxTestSupport.MemoryKeyStore(true), null));
        for (String id : new String[]{"sprache", "format", "aufloesung", "stil"}) {
            javafx.scene.control.ComboBox<Choice<?>> combo = app.find(id);
            assertThat(onFx(() -> combo.getItems().stream().filter(c -> !c.available()).toList()))
                    .as(id).isNotEmpty()
                    .allSatisfy(c -> assertThat(c.label()).endsWith("– noch nicht implementiert"));
            run(() -> combo.setValue(combo.getItems().get(1)));
            assertThat(onFx(() -> combo.getValue().available())).as(id).isTrue();
        }
    }
}
