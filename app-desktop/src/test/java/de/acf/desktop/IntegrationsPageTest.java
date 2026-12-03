package de.acf.desktop;

import de.acf.ai.key.ApiKeys;
import de.acf.ai.testing.MockAnthropicServer;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ToggleButton;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;

import static de.acf.desktop.FxTestSupport.onFx;
import static de.acf.desktop.FxTestSupport.run;
import static org.assertj.core.api.Assertions.assertThat;

class IntegrationsPageTest {

    /** Kein echter Schlüssel – nur ein Wert im passenden Format. */
    private static final String KEY = "sk-ant-api03-nurfuertestsnichtecht-0123456789-wxyz";

    @TempDir
    Path dir;
    private FxTestSupport.App app;

    @AfterEach
    void close() {
        Dialogs.setResponder(null);
        if (app != null) {
            app.close();
        }
    }

    private void openIntegrations(FxTestSupport.MemoryKeyStore store, String baseUrl) {
        app = FxTestSupport.open(FxTestSupport.config(dir, store, baseUrl));
        run(() -> app.<ToggleButton>find("nav-integrations").fire());
    }

    private String status() {
        return onFx(() -> app.<Label>find("schluessel-status").getText());
    }

    private String message() {
        return onFx(() -> app.<Label>find("integrationen-meldung").getText());
    }

    @Test
    void keyIsAddedTestedAndRemovedAndNeverShownInFull() throws Exception {
        FxTestSupport.MemoryKeyStore store = new FxTestSupport.MemoryKeyStore(true);
        try (MockAnthropicServer server = new MockAnthropicServer()) {
            server.replyModel("claude-opus-5-5", "Claude Opus 5.5");
            openIntegrations(store, server.baseUrl());
            assertThat(status()).isEqualTo("Kein Schlüssel hinterlegt.");
            assertThat(onFx(() -> app.<Button>find("verbindung-testen").isDisabled())).isTrue();

            run(() -> {
                app.<PasswordField>find("schluessel-eingabe").setText(KEY);
                app.<Button>find("schluessel-speichern").fire();
            });
            assertThat(store.read(ApiKeys.ANTHROPIC)).contains(KEY);
            assertThat(status()).isEqualTo("Hinterlegt: sk-ant-…wxyz  (aus Testablage im Speicher)");
            assertThat(onFx(() -> app.<PasswordField>find("schluessel-eingabe").getText())).isEmpty();
            assertThat(onFx(() -> FxTestSupport.texts(app.scene().getRoot())))
                    .noneSatisfy(t -> assertThat(t).contains("nurfuertests"));

            run(() -> app.<Button>find("verbindung-testen").fire());
            FxTestSupport.waitUntil("Verbindungstest", Duration.ofSeconds(20),
                    () -> !app.<Label>find("integrationen-meldung").getText().contains("läuft"));
            assertThat(message()).startsWith("Verbindung OK: Modell Claude Opus 5.5 (claude-opus-5-5)");
            assertThat(server.requests()).singleElement()
                    .satisfies(r -> assertThat(r.path()).isEqualTo("/v1/models/claude-opus-5-5"));

            Dialogs.setResponder(new Dialogs.Responder() {
                @Override
                public boolean confirm(String title, String text) {
                    assertThat(text).contains("sk-ant-…wxyz").doesNotContain("nurfuertests");
                    return true;
                }

                @Override
                public void show(javafx.scene.control.Alert.AlertType type, String title, String text) {
                }
            });
            run(() -> app.<Button>find("schluessel-entfernen").fire());
            assertThat(store.read(ApiKeys.ANTHROPIC)).isEmpty();
            assertThat(status()).isEqualTo("Kein Schlüssel hinterlegt.");
            assertThat(message()).isEqualTo("Anthropic-Schlüssel entfernt.");
        }
    }

    @Test
    void rejectedKeyGivesAnUnderstandableMessage() throws Exception {
        FxTestSupport.MemoryKeyStore store = new FxTestSupport.MemoryKeyStore(true);
        store.save(ApiKeys.ANTHROPIC, KEY);
        try (MockAnthropicServer server = new MockAnthropicServer()) {
            server.replyError(401, "authentication_error", "invalid x-api-key");
            openIntegrations(store, server.baseUrl());
            run(() -> app.<Button>find("verbindung-testen").fire());
            FxTestSupport.waitUntil("Verbindungstest", Duration.ofSeconds(20),
                    () -> !app.<Label>find("integrationen-meldung").getText().contains("läuft"));
            assertThat(message()).startsWith("Verbindungstest fehlgeschlagen: ").doesNotContain("Exception")
                    .doesNotContain("\tat ");
        }
    }

    @Test
    void withoutSecureStoreSavingIsDisabledWithReasonAndLinkOpensKeyPage() {
        openIntegrations(new FxTestSupport.MemoryKeyStore(false), null);
        assertThat(onFx(() -> app.<Button>find("schluessel-speichern").isDisabled())).isTrue();
        assertThat(onFx(() -> FxTestSupport.texts(app.find("seite-integrationen"))))
                .anySatisfy(t -> assertThat(t).startsWith("Sichere Ablage nicht verfügbar"));
        run(() -> app.<Hyperlink>find("link-schluesselseite").fire());
        assertThat(app.opened()).containsExactly(ApiKeys.ANTHROPIC_KEY_PAGE);
    }
}
