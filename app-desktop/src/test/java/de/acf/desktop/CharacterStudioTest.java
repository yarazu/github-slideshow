package de.acf.desktop;

import de.acf.core.character.CharacterPreset;
import de.acf.core.character.HairStyle;
import de.acf.persistence.CharacterPresetRepository;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static de.acf.desktop.FxTestSupport.onFx;
import static de.acf.desktop.FxTestSupport.run;
import static org.assertj.core.api.Assertions.assertThat;

class CharacterStudioTest {

    @TempDir
    Path dir;
    private FxTestSupport.App app;
    private final List<String> confirmations = new ArrayList<>();

    @BeforeEach
    void open() {
        Dialogs.setResponder(new Dialogs.Responder() {
            @Override
            public boolean confirm(String title, String text) {
                confirmations.add(text);
                return true;
            }

            @Override
            public void show(javafx.scene.control.Alert.AlertType type, String title, String text) {
            }
        });
        app = FxTestSupport.open(FxTestSupport.config(dir, new FxTestSupport.MemoryKeyStore(true), null));
        run(() -> app.<ToggleButton>find("nav-character_studio").fire());
        waitForList(2);
    }

    @AfterEach
    void close() {
        Dialogs.setResponder(null);
        app.close();
    }

    private void waitForList(int size) {
        FxTestSupport.waitUntil("Figurenliste", Duration.ofSeconds(10),
                () -> app.<ListView<?>>find("figurenliste").getItems().size() == size);
    }

    private String status() {
        return onFx(() -> app.<Label>find("figur-status").getText());
    }

    private String message() {
        return onFx(() -> app.<Label>find("studio-meldung").getText());
    }

    private CharacterPresetRepository repo() {
        return new CharacterPresetRepository(app.services().database());
    }

    private Image waitForPreview() {
        FxTestSupport.waitUntil("Vorschau", Duration.ofSeconds(10),
                () -> app.<javafx.scene.image.ImageView>find("figur-vorschau").getImage() != null);
        return onFx(() -> app.<javafx.scene.image.ImageView>find("figur-vorschau").getImage());
    }

    private static int[] pixels(Image image) {
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        int[] data = new int[w * h];
        image.getPixelReader().getPixels(0, 0, w, h, javafx.scene.image.PixelFormat.getIntArgbInstance(), data, 0, w);
        return data;
    }

    @Test
    void builtInFiguresAreReadOnlyButShownInThePreview() {
        assertThat(status()).startsWith("Mitgelieferte Figur (schreibgeschützt)");
        assertThat(onFx(() -> app.<Button>find("figur-speichern").isDisabled())).isTrue();
        assertThat(onFx(() -> app.<Button>find("figur-loeschen").isDisabled())).isTrue();
        assertThat(onFx(() -> app.<Button>find("figur-duplizieren").isDisabled())).isFalse();
        assertThat(waitForPreview().getWidth()).isEqualTo(FigurePreview.WIDTH);
        run(() -> app.<ListView<?>>find("figurenliste").getSelectionModel().select(1));
        assertThat(status()).contains("Drohnen lassen sich noch nicht bearbeiten").contains("noch nicht implementiert");
        assertThat(onFx(() -> app.<Button>find("figur-duplizieren").isDisabled())).isTrue();
    }

    @Test
    void newFigureIsSavedAndEveryChangeIncreasesTheVersion() {
        run(() -> app.<Button>find("figur-neu").fire());
        assertThat(status()).isEqualTo("Neue Figur – noch nicht gespeichert.");
        run(() -> {
            app.<TextField>find("figur-name").setText("Lena");
            app.<TextField>find("figur-persoenlichkeit").setText("mutig und neugierig");
            ComboBox<Choice<HairStyle>> hair = app.find("frisur");
            hair.setValue(hair.getItems().stream().filter(c -> c.value() == HairStyle.LONG).findFirst().orElseThrow());
            app.<ColorPicker>find("farbe-top").setValue(Color.web("#D94F70"));
            app.<Button>find("figur-speichern").fire();
        });
        waitForList(3);
        CharacterPreset lena = repo().find("lena").orElseThrow().preset();
        assertThat(lena.presetVersion()).isEqualTo(1);
        assertThat(lena.hairStyle()).isEqualTo(HairStyle.LONG);
        assertThat(lena.color("top")).isEqualTo("#D94F70");
        assertThat(lena.personality()).isEqualTo("mutig und neugierig");
        assertThat(message()).isEqualTo("Gespeichert: Lena, Version 1.");

        run(() -> app.<TextField>find("figur-beschreibung").setText("trägt immer einen pinken Ringelpulli"));
        assertThat(status()).endsWith("ungespeicherte Änderungen");
        run(() -> app.<Button>find("figur-speichern").fire());
        FxTestSupport.waitUntil("Version 2", Duration.ofSeconds(10),
                () -> app.<Label>find("figur-status").getText().contains("Version 2"));
        assertThat(repo().find("lena").orElseThrow().preset().description()).contains("Ringelpulli");
    }

    @Test
    void emptyNameIsRejectedWithAMessage() {
        run(() -> {
            app.<Button>find("figur-neu").fire();
            app.<TextField>find("figur-name").setText("  ");
            app.<Button>find("figur-speichern").fire();
        });
        assertThat(message()).startsWith("Nicht gespeichert:").contains("Name fehlt");
        assertThat(repo().list()).isEmpty();
    }

    @Test
    void duplicateAndDelete() {
        run(() -> app.<Button>find("figur-duplizieren").fire());
        waitForList(3);
        assertThat(repo().find("max-kopie").orElseThrow().preset().name()).isEqualTo("Max (Kopie)");
        assertThat(status()).contains("max-kopie").contains("Version 1");

        run(() -> app.<Button>find("figur-loeschen").fire());
        waitForList(2);
        assertThat(confirmations).singleElement().satisfies(t -> assertThat(t).contains("Max (Kopie)")
                .contains("in keiner gespeicherten Story"));
        assertThat(repo().list()).isEmpty();
    }

    @Test
    void animationTestMovesTheFigure() throws Exception {
        waitForPreview();
        run(() -> {
            app.<ToggleButton>find("test-walk").fire();
            app.<ToggleButton>find("vorschau-abspielen").fire();
        });
        Thread.sleep(600);
        int[] first = pixels(waitForPreview());
        Thread.sleep(700);
        int[] second = pixels(waitForPreview());
        assertThat(second).isNotEqualTo(first);
        // Wechsel der Seite hält die Animation an
        run(() -> app.<ToggleButton>find("nav-dashboard").fire());
        run(() -> app.<ToggleButton>find("nav-character_studio").fire());
        assertThat(onFx(() -> app.<ToggleButton>find("vorschau-abspielen").isSelected())).isFalse();
    }

    @Test
    void figureFilesCanBeImportedAndKeepTheirIdIfFree() throws Exception {
        Path file = FxTestSupport.root().resolve("demo/m5-figuren/figur-mia.json");
        CharacterStudioPage page = app.window().page(Area.CHARACTER_STUDIO);
        run(() -> page.importFile(file));
        waitForList(3);
        assertThat(repo().find("mia").orElseThrow().preset().name()).isEqualTo("Mia");
        run(() -> page.importFile(file));
        waitForList(4);
        assertThat(repo().find("mia-2")).isPresent();
        Path broken = java.nio.file.Files.writeString(dir.resolve("kaputt.json"), "{ nein");
        run(() -> page.importFile(broken));
        assertThat(message()).startsWith("Import fehlgeschlagen");
    }
}
