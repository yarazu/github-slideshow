package de.acf.desktop;

import de.acf.ai.key.ApiKeys;
import javafx.scene.control.Button;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;
import de.acf.core.character.AgeGroup;
import de.acf.core.character.BodyType;
import de.acf.core.character.BottomStyle;
import de.acf.core.character.HairStyle;
import de.acf.core.character.TopStyle;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.Locale;

import static de.acf.desktop.FxTestSupport.onFx;
import static de.acf.desktop.FxTestSupport.run;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Bedient die App wie ein Nutzer (Beispielgeschichte erzeugen, Ergebnis abspielen) und legt
 * Screenshots der Hauptseiten ab. Läuft nur über {@code gradlew :app-desktop:screenshots}
 * (dauert wegen des vollständigen Videos einige Minuten).
 */
class ScreenshotTour {

    @Test
    void tour() throws Exception {
        String out = System.getProperty("acf.screenshots");
        assumeTrue(out != null, "nur mit gradlew :app-desktop:screenshots");
        Path target = Path.of(out);
        Files.createDirectories(target);
        Path work = Path.of("app-desktop/build/screenshot-tour").toAbsolutePath();
        if (Files.exists(work)) {
            try (var files = Files.walk(work)) {
                files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        Files.createDirectories(work);

        FxTestSupport.MemoryKeyStore store = new FxTestSupport.MemoryKeyStore(true);
        AppServices.Config config = FxTestSupport.config(work, store, null);
        FxTestSupport.assumeTools(config);
        FxTestSupport.App app = FxTestSupport.open(config);
        try {
            // Character Studio: drei Figuren über die Oberfläche anlegen (wie ein Nutzer).
            run(() -> app.<ToggleButton>find("nav-character_studio").fire());
            FxTestSupport.waitUntil("Figurenliste", Duration.ofSeconds(10),
                    () -> app.<javafx.scene.control.ListView<?>>find("figurenliste").getItems().size() == 2);
            createFigure(app, new Figure("Mia", "Kind mit wilden Locken und gelbem Kapuzenpulli",
                    "neugierig, vorlaut, liebt Toast", BodyType.SLIM, AgeGroup.CHILD, HairStyle.CURLY, TopStyle.HOODIE,
                    BottomStyle.SHORTS, "#F5C6A5", "#2B1B14", "#F2C230", "#2F4858", "#E94B3C", "#3B6EA5", "kerstin",
                    "#FFD166"), 3);
            createFigure(app, new Figure("Opa Karl", "älterer Erfinder mit Glatze, Hemd und Hosenträger-Gemüt",
                    "zerstreut, herzlich, erfindet ständig etwas", BodyType.STURDY, AgeGroup.SENIOR, HairStyle.BALD,
                    TopStyle.SHIRT, BottomStyle.PANTS, "#EDBB99", "#BFC5CC", "#7FB3D5", "#5D4E3A", "#4A3428",
                    "#4F6D3A", "thorsten", "#A0E7A0"), 4);
            createFigure(app, new Figure("Lena", "junge Mutter mit langen roten Haaren und Ringelpulli",
                    "vernünftig, trocken humorvoll", BodyType.AVERAGE, AgeGroup.ADULT, HairStyle.LONG,
                    TopStyle.SWEATER, BottomStyle.SKIRT, "#C68E6A", "#A8432A", "#2E86AB", "#33334D", "#F7F7F7",
                    "#3F2A1E", "kerstin", "#FFB3C7"), 5);
            run(() -> {
                app.<ToggleButton>find("test-talk").fire();
                app.<ToggleButton>find("vorschau-abspielen").fire();
            });
            Thread.sleep(1500);
            shot(app, target, "08-character-studio.png");
            run(() -> app.<ToggleButton>find("vorschau-abspielen").fire());

            // Video Generator mit Thema: Kostenschätzung vor dem Start (ohne Schlüssel).
            run(() -> {
                app.<ToggleButton>find("nav-generator").fire();
                app.<TextField>find("thema").setText("Ein Roboter lernt Kochen");
            });
            shot(app, target, "02-video-generator.png");

            // Lauf mit der Story der drei neuen Figuren (lokaler Test ohne KI-Anbieter).
            Path story = FxTestSupport.root().resolve("demo/m5-figuren/story.json");
            run(() -> {
                app.<RadioButton>find("quelle-datei").fire();
                app.<TextField>find("story-datei").setText(story.toString());
                app.<Button>find("start").fire();
            });
            FxTestSupport.waitUntil("Bilder rendern", Duration.ofMinutes(3),
                    () -> app.<StepList>find("schritte").states().contains("FRAMES:RUNNING"));
            Thread.sleep(8000);
            shot(app, target, "03-generator-fortschritt.png");

            FxTestSupport.waitUntil("Ergebnis", Duration.ofMinutes(15), () -> app.find("ergebnis").isVisible());
            System.out.println("ERGEBNIS: " + onFx(() -> app.<javafx.scene.control.Label>find("ergebnis-meldung")
                    .getText()));
            new de.acf.persistence.VideoRepository(app.services().database()).forRun(1)
                    .forEach(v -> System.out.println("VIDEO: " + v.path()));
            VideoPlayerPane player = app.find("videoplayer");
            boolean playable = onFx(player::playable);
            if (playable) {
                run(() -> app.<Button>find("video-abspielen").fire());
                FxTestSupport.waitUntil("Wiedergabe", Duration.ofSeconds(30), () -> player.position() > 4);
                run(() -> app.<Button>find("video-abspielen").fire());
            }
            System.out.println("IN-APP-WIEDERGABE: " + (playable ? "ok, Position " + onFx(player::position) + " s"
                    : "nicht möglich"));
            shot(app, target, "04-generator-ergebnis.png");

            run(() -> app.<ToggleButton>find("nav-dashboard").fire());
            FxTestSupport.waitUntil("Dashboard", Duration.ofSeconds(10),
                    () -> app.scene().lookup("#kennzahl-videos-gesamt") instanceof javafx.scene.control.Label l
                            && l.getText().equals("1"));
            shot(app, target, "01-dashboard.png");

            store.save(ApiKeys.ANTHROPIC, "sk-ant-api03-nurfuerdenscreenshot-nichtecht-wxyz");
            run(() -> app.<ToggleButton>find("nav-integrations").fire());
            shot(app, target, "05-integrationen.png");

            run(() -> app.<ToggleButton>find("nav-settings").fire());
            FxTestSupport.waitUntil("Einstellungen", Duration.ofSeconds(10),
                    () -> !FxTestSupport.texts(app.find("programme")).isEmpty());
            shot(app, target, "06-einstellungen.png");

            run(() -> app.<ToggleButton>find("nav-library").fire());
            shot(app, target, "07-kommt-in-meilenstein.png");
        } finally {
            app.close();
        }
    }

    record Figure(String name, String description, String personality, BodyType body, AgeGroup age,
                  HairStyle hair, TopStyle top, BottomStyle bottom, String skin, String hairColor, String topColor,
                  String bottomColor, String shoes, String eyes, String voice, String subtitle) {
    }

    private static <T> void choose(FxTestSupport.App app, String id, T value) {
        javafx.scene.control.ComboBox<Choice<T>> combo = app.find(id);
        combo.setValue(combo.getItems().stream().filter(c -> c.value() == value).findFirst().orElseThrow());
    }

    private static void color(FxTestSupport.App app, String id, String hex) {
        app.<javafx.scene.control.ColorPicker>find(id).setValue(javafx.scene.paint.Color.web(hex));
    }

    /** Legt eine Figur im Character Studio an, so wie ein Nutzer es tun würde. */
    private static void createFigure(FxTestSupport.App app, Figure f, int expectedCount) {
        run(() -> {
            app.<Button>find("figur-neu").fire();
            app.<TextField>find("figur-name").setText(f.name());
            app.<TextField>find("figur-beschreibung").setText(f.description());
            app.<TextField>find("figur-persoenlichkeit").setText(f.personality());
            choose(app, "koerperform", f.body());
            choose(app, "alter", f.age());
            choose(app, "frisur", f.hair());
            choose(app, "oberteil", f.top());
            choose(app, "unterteil", f.bottom());
            color(app, "farbe-skin", f.skin());
            color(app, "farbe-hair", f.hairColor());
            color(app, "farbe-top", f.topColor());
            color(app, "farbe-bottom", f.bottomColor());
            color(app, "farbe-shoes", f.shoes());
            color(app, "farbe-eyes", f.eyes());
            color(app, "farbe-untertitel", f.subtitle());
            app.<javafx.scene.control.ComboBox<String>>find("figur-stimme").setValue(f.voice());
            app.<Button>find("figur-speichern").fire();
        });
        FxTestSupport.waitUntil("Figur gespeichert", Duration.ofSeconds(10),
                () -> app.<javafx.scene.control.ListView<?>>find("figurenliste").getItems().size() == expectedCount);
    }

    /** Fenster so hoch wie die Seite, dann Bild der ganzen Szene. */
    private static void shot(FxTestSupport.App app, Path dir, String name) throws Exception {
        for (int pass = 0; pass < 3; pass++) {
            run(() -> {
                app.scene().getRoot().applyCss();
                app.scene().getRoot().layout();
                ScrollPane page = (ScrollPane) app.window().root().lookup(".page-scroll");
                Region content = (Region) page.getContent();
                double height = Math.max(860, content.getHeight() + 2);
                app.stage().setHeight(Math.min(height, 2600));
            });
            Thread.sleep(200);
        }
        Thread.sleep(300);
        WritableImage image = onFx(() -> app.scene().snapshot(null));
        Path file = dir.resolve(name);
        javax.imageio.ImageIO.write(toBufferedImage(image), "png", file.toFile());
        System.out.println(String.format(Locale.ROOT, "Screenshot %s (%.0fx%.0f)", file, image.getWidth(),
                image.getHeight()));
        assertThat(file).exists();
    }

    private static java.awt.image.BufferedImage toBufferedImage(WritableImage image) {
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        java.awt.image.BufferedImage result = new java.awt.image.BufferedImage(w, h,
                java.awt.image.BufferedImage.TYPE_INT_RGB);
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            image.getPixelReader().getPixels(0, y, w, 1, javafx.scene.image.PixelFormat.getIntArgbInstance(), row,
                    0, w);
            result.setRGB(0, y, w, 1, row, 0, w);
        }
        return result;
    }
}
