package de.acf.cli;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** {@code acf figuren liste|importieren} und {@code --stil}. */
class FiguresCommandTest {

    private final TestConsole console = new TestConsole();

    @Test
    void importAndListFigures() {
        String file = TestConsole.repoRoot().resolve("demo/m5-figuren/figur-mia.json").toString();
        assertThat(console.run("figuren", "importieren", file)).isEqualTo(Main.OK);
        assertThat(console.output()).contains("Importiert: Mia (mia, Version 1)");
        assertThat(console.run("figuren", "importieren", file)).isEqualTo(Main.OK);
        assertThat(console.output()).contains("Importiert: Mia (mia, Version 2)");
        assertThat(console.run("figuren", "liste")).isEqualTo(Main.OK);
        assertThat(console.output()).contains("max", "(mitgeliefert)", "mia", "Kind, schlank", "Locken");
    }

    @Test
    void brokenFigureFileIsReported() {
        assertThat(console.run("figuren", "importieren",
                TestConsole.repoRoot().resolve("samples/story-zukunft.json").toString())).isEqualTo(Main.INPUT_ERROR);
        assertThat(console.output()).contains("FEHLER");
    }

    @Test
    void unknownStyleIsRejected() {
        assertThat(console.run(TestConsole.repoRoot().resolve("samples/story-zukunft.json").toString(),
                "--stil", "barock")).isEqualTo(Main.INPUT_ERROR);
        assertThat(console.output()).contains("--stil muss modern, minimalist oder comic sein.");
    }
}
