package de.acf.cli;

import de.acf.ai.key.ApiKeys;
import de.acf.ai.testing.MockAnthropicServer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Schlüsselverwaltung mit Testablage und Mock-Server (Windows Credential Manager: unter Windows ungetestet). */
class KeyCommandTest {

    private static final String KEY = "sk-ant-api03-geheim-geheim-geheim-9876";

    private final TestConsole console = new TestConsole();

    @Test
    void setStoresKeyFromHiddenInputAndTestsConnection() throws Exception {
        try (MockAnthropicServer server = new MockAnthropicServer()) {
            server.replyModel("claude-opus-5-5", "Claude Opus 5.5");
            console.hidden.add(KEY);
            assertThat(console.run("schluessel", "setzen", "--api-url", server.baseUrl(),
                    "--api-wiederholungen", "0")).isEqualTo(Main.OK);
            assertThat(server.requests()).singleElement()
                    .satisfies(r -> assertThat(r.path()).isEqualTo("/v1/models/claude-opus-5-5"));
        }
        assertThat(console.store.values).containsEntry(ApiKeys.ANTHROPIC, KEY);
        assertThat(console.output()).contains("Eingabe bleibt unsichtbar", "sk-ant-…9876", "Verbindung OK")
                .doesNotContain(KEY);
    }

    @Test
    void setWithoutConsoleRefusesVisibleInput() {
        console.interactive = false;
        assertThat(console.run("schluessel", "setzen")).isEqualTo(Main.INPUT_ERROR);
        assertThat(console.output()).contains("verdeckte Eingabe ist nicht möglich", "--stdin");
        assertThat(console.store.values).isEmpty();
    }

    @Test
    void setFromStdinForScripts() {
        console.interactive = false;
        console.lines.add("  " + KEY + "  ");
        assertThat(console.run("schluessel", "setzen", "--stdin", "--ohne-test")).isEqualTo(Main.OK);
        assertThat(console.store.values).containsEntry(ApiKeys.ANTHROPIC, KEY);
    }

    @Test
    void setIsRefusedWhenStoreIsUnavailable() {
        console.store.available = false;
        console.hidden.add(KEY);
        assertThat(console.run("schluessel", "setzen")).isEqualTo(Main.INPUT_ERROR);
        assertThat(console.output()).contains("Testablage nicht verfügbar", ApiKeys.ANTHROPIC_ENV);
    }

    @Test
    void checkWithoutKeyExplainsWhereToGetOne() {
        assertThat(console.run("schluessel", "pruefen")).isEqualTo(Main.INPUT_ERROR);
        assertThat(console.output()).contains("Kein Anthropic-Schlüssel", "https://platform.claude.com/settings/keys",
                "acf schluessel setzen");
    }

    @Test
    void checkShowsMaskedKeyAndReportsRejectedKey() throws Exception {
        console.store.save(ApiKeys.ANTHROPIC, KEY);
        try (MockAnthropicServer server = new MockAnthropicServer()) {
            server.replyError(401, "authentication_error", "invalid x-api-key");
            assertThat(console.run("schluessel", "pruefen", "--api-url", server.baseUrl(),
                    "--api-wiederholungen", "0")).isEqualTo(Main.AI_ERROR);
        }
        assertThat(console.output()).contains("sk-ant-…9876", "Testablage", "HTTP 401").doesNotContain(KEY);
    }

    @Test
    void checkOfflineUsesEnvironmentVariable() {
        console.store.available = false;
        console.environment.put(ApiKeys.ANTHROPIC_ENV, KEY);
        assertThat(console.run("schluessel", "pruefen", "--ohne-verbindung")).isEqualTo(Main.OK);
        assertThat(console.output()).contains("Umgebungsvariable ANTHROPIC_API_KEY", "sk-ant-…9876");
    }

    @Test
    void deleteAsksForConfirmation() {
        console.store.save(ApiKeys.ANTHROPIC, KEY);
        console.lines.add("n");
        assertThat(console.run("schluessel", "loeschen")).isEqualTo(Main.OK);
        assertThat(console.store.values).containsKey(ApiKeys.ANTHROPIC);
        assertThat(console.output()).contains("wirklich löschen", "Nicht gelöscht");

        console.lines.add("j");
        assertThat(console.run("schluessel", "loeschen")).isEqualTo(Main.OK);
        assertThat(console.store.values).isEmpty();
        assertThat(console.run("schluessel", "loeschen", "--ja")).isEqualTo(Main.OK);
        assertThat(console.output()).contains("kein Anthropic-Schlüssel gespeichert");
    }
}
