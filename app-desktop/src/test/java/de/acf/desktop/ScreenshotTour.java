package de.acf.desktop;

import de.acf.ai.key.ApiKeys;
import javafx.scene.control.Button;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;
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
            // Video Generator mit Thema: Kostenschätzung vor dem Start (ohne Schlüssel).
            run(() -> {
                app.<ToggleButton>find("nav-generator").fire();
                app.<TextField>find("thema").setText("Ein Roboter lernt Kochen");
            });
            shot(app, target, "02-video-generator.png");

            // Lauf mit der Beispielgeschichte (lokaler Test ohne KI-Anbieter).
            run(() -> {
                app.<RadioButton>find("quelle-beispiel").fire();
                app.<Button>find("start").fire();
            });
            FxTestSupport.waitUntil("Bilder rendern", Duration.ofMinutes(3),
                    () -> app.<StepList>find("schritte").states().contains("FRAMES:RUNNING"));
            Thread.sleep(8000);
            shot(app, target, "03-generator-fortschritt.png");

            FxTestSupport.waitUntil("Ergebnis", Duration.ofMinutes(15), () -> app.find("ergebnis").isVisible());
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

            run(() -> app.<ToggleButton>find("nav-character_studio").fire());
            shot(app, target, "07-kommt-in-meilenstein.png");
        } finally {
            app.close();
        }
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
