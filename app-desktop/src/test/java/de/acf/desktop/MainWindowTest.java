package de.acf.desktop;

import javafx.scene.control.ToggleButton;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Locale;

import static de.acf.desktop.FxTestSupport.onFx;
import static de.acf.desktop.FxTestSupport.run;
import static org.assertj.core.api.Assertions.assertThat;

class MainWindowTest {

    @TempDir
    Path dir;
    private FxTestSupport.App app;

    @BeforeEach
    void open() {
        app = FxTestSupport.open(FxTestSupport.config(dir, new FxTestSupport.MemoryKeyStore(true), null));
    }

    @AfterEach
    void close() {
        app.close();
    }

    @Test
    void allElevenAreasAreReachableAndUnbuiltOnesSayWhenTheyCome() {
        assertThat(Area.values()).hasSize(11);
        for (Area area : Area.values()) {
            String id = "nav-" + area.name().toLowerCase(Locale.ROOT);
            run(() -> app.<ToggleButton>find(id).fire());
            assertThat(onFx(() -> app.window().current())).isEqualTo(area);
            assertThat(onFx(() -> app.<ToggleButton>find(id).isSelected())).isTrue();
            if (!area.implemented()) {
                String page = "seite-" + area.name().toLowerCase(Locale.ROOT);
                assertThat(onFx(() -> FxTestSupport.texts(app.find(page))))
                        .as(area.title)
                        .anySatisfy(t -> assertThat(t).matches("Kommt in Meilenstein \\d+|Noch keinem Meilenstein "
                                + "zugeordnet"));
            }
        }
        assertThat(Area.CHARACTER_STUDIO.milestone).isEqualTo("Meilenstein 5");
        assertThat(Area.LIBRARY.milestone).isEqualTo("Meilenstein 9");
        assertThat(Area.AUTOMATIONS.milestone).isEqualTo("Meilenstein 10");
        assertThat(Area.ANALYTICS.milestone).isEqualTo("Meilenstein 12");
    }

    @Test
    void emptyDashboardShowsZerosAndNoInventedNumbers() {
        FxTestSupport.waitUntil("Kennzahlen", java.time.Duration.ofSeconds(10),
                () -> app.scene().lookup("#kennzahl-videos-gesamt") != null);
        assertThat(onFx(() -> app.<javafx.scene.control.Label>find("kennzahl-videos-gesamt").getText())).isEqualTo("0");
        assertThat(onFx(() -> FxTestSupport.texts(app.find("seite-dashboard"))))
                .contains("Noch keine KI-Aufrufe – bisher sind keine Kosten entstanden.",
                        "Noch keine Läufe gespeichert. Das erste Video im Video Generator erzeugen.");
    }
}
