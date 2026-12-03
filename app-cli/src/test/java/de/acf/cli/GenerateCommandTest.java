package de.acf.cli;

import de.acf.ai.key.ApiKeys;
import de.acf.ai.testing.MockAnthropicServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class GenerateCommandTest {

    private final TestConsole console = new TestConsole();

    @Test
    void withoutKeyFallsBackToSampleWithClearNotice(@TempDir Path dir) {
        assertThat(console.run("generieren", "--thema", "Ein Roboter lernt Kochen", dir.toString(),
                "--ffmpeg", dir.resolve("gibt-es-nicht").toString())).isEqualTo(Main.INPUT_ERROR);
        assertThat(console.output()).contains("Kein Anthropic-API-Schlüssel gefunden", "Fallback",
                "story-zukunft.json", "wird NICHT umgesetzt", "Lokaler Test ohne KI-Anbieter",
                "https://platform.claude.com/settings/keys");
    }

    @Test
    void invalidLengthIsRejectedBeforeAnything(@TempDir Path dir) {
        assertThat(console.run("generieren", "--thema", "X", "--laenge", "20", dir.toString()))
                .isEqualTo(Main.INPUT_ERROR);
        assertThat(console.output()).contains("zwischen 60 und 180");
    }

    @Test
    void invalidAnswerTwiceIsAnAiErrorAndCostsAreWritten(@TempDir Path dir) throws Exception {
        Path root = TestConsole.repoRoot();
        Path piper = root.resolve("tools/piper/piper");
        assumeTrue(Files.isExecutable(piper), "Piper nicht installiert (bash scripts/setup-cloud.sh)");
        console.environment.put(ApiKeys.ANTHROPIC_ENV, "sk-ant-test-abcdefghijklmnop");
        try (MockAnthropicServer server = new MockAnthropicServer()) {
            server.replyMessage("kein json", "end_turn", 1000, 200);
            server.replyMessage("immer noch kein json", "end_turn", 1200, 300);
            int code = console.run("generieren", "--thema", "Ein Roboter lernt Kochen", dir.toString(),
                    "--api-url", server.baseUrl(), "--api-wiederholungen", "0",
                    "--preise", root.resolve("config/preise.json").toString(),
                    "--piper", piper.toString(), "--voices", root.resolve("tools/voices").toString());
            assertThat(code).isEqualTo(Main.AI_ERROR);
            assertThat(server.requests()).hasSize(2);
        }
        assertThat(console.output()).contains("keine gültige Story", "Summe: 2 Aufrufe", "USD")
                .doesNotContain("sk-ant-test-abcdefghijklmnop");
        assertThat(dir.resolve("ki-kosten.json")).exists();
        assertThat(Files.readString(dir.resolve("ki-kosten.json"))).contains("\"inputTokens\" : 2200");
        assertThat(dir.resolve("story.json")).doesNotExist();
    }
}
