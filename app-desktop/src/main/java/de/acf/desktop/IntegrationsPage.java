package de.acf.desktop;

import de.acf.ai.AiException;
import de.acf.ai.anthropic.AnthropicSettings;
import de.acf.ai.anthropic.AnthropicTextProvider;
import de.acf.ai.key.ApiKeyStore;
import de.acf.ai.key.ApiKeys;
import de.acf.core.AcfException;
import de.acf.core.task.CancellationToken;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

/**
 * Integrationen: Anthropic-Schlüssel hinzufügen, ändern, entfernen (immer maskiert) und die
 * Verbindung testen. Gespeichert wird nur in der sicheren Ablage des Betriebssystems.
 */
final class IntegrationsPage implements Page {

    private final AppServices services;
    private final Node view;
    private final Label keyStatus = new Label();
    private final Label storeStatus = Ui.muted("");
    private final PasswordField input = new PasswordField();
    private final Button save = new Button("Speichern");
    private final Button remove = new Button("Schlüssel entfernen");
    private final Button test = new Button("Verbindung testen");
    private final Label message = Ui.note(Ui.Tone.INFO, "");

    IntegrationsPage(AppServices services) {
        this.services = services;

        keyStatus.setId("schluessel-status");
        keyStatus.getStyleClass().add("key-status");
        keyStatus.setWrapText(true);
        input.setId("schluessel-eingabe");
        input.setPromptText("sk-ant-…  (Eingabe bleibt verdeckt)");
        HBox.setHgrow(input, Priority.ALWAYS);
        save.setId("schluessel-speichern");
        save.getStyleClass().add("accent");
        save.setOnAction(e -> save());
        input.setOnAction(e -> save());
        remove.setId("schluessel-entfernen");
        remove.getStyleClass().add("danger");
        remove.setOnAction(e -> remove());
        test.setId("verbindung-testen");
        test.setOnAction(e -> testConnection());
        message.setId("integrationen-meldung");
        Ui.show(message, false);

        Hyperlink keyPage = new Hyperlink("Schlüssel in der Claude Console erstellen: " + ApiKeys.ANTHROPIC_KEY_PAGE);
        keyPage.setId("link-schluesselseite");
        keyPage.setOnAction(e -> services.opener().open(ApiKeys.ANTHROPIC_KEY_PAGE));
        Hyperlink billing = new Hyperlink("Guthaben aufladen: https://platform.claude.com/settings/billing");
        billing.setOnAction(e -> services.opener().open("https://platform.claude.com/settings/billing"));

        HBox entry = new HBox(10, input, save);
        entry.setAlignment(Pos.CENTER_LEFT);
        HBox actions = new HBox(10, test, remove);
        actions.setAlignment(Pos.CENTER_LEFT);

        VBox anthropic = Ui.card("Anthropic (Claude) – Skripterzeugung",
                Ui.muted("Schaltet im Video Generator die Skriptquelle „Claude (KI)“ frei: Claude schreibt aus dem "
                        + "Thema die Story. Die Nutzung ist kostenpflichtig je Token (keine Gratisstufe); die "
                        + "Kosten werden vor dem Start geschätzt und nach jedem Lauf gespeichert."),
                keyStatus, storeStatus, entry, actions, message,
                Ui.muted("Der Verbindungstest fragt die Modellinformation ab (GET /v1/models/"
                        + AnthropicSettings.DEFAULT_MODEL + ") und kostet nichts."),
                keyPage, billing);
        VBox later = Ui.card("Weitere Anbieter",
                Ui.muted("Cloud-Stimmen folgen in Meilenstein 7, Plattformen und weitere Dienste im Connector Hub "
                        + "(Meilenstein 11). Bis dahin ist hier nur Anthropic verfügbar."));
        view = Ui.page("Integrationen", "Zugänge zu externen Diensten. Schlüssel werden nur in der sicheren "
                + "Ablage des Betriebssystems gespeichert und immer maskiert angezeigt.", anthropic, later);
        view.setId("seite-integrationen");
    }

    @Override
    public Node view() {
        return view;
    }

    @Override
    public void shown() {
        refresh();
    }

    private void refresh() {
        ApiKeyStore store = services.config().keyStore();
        boolean available = store.isAvailable();
        storeStatus.setText(available ? "Sichere Ablage: " + store.description()
                : "Sichere Ablage nicht verfügbar: " + store.unavailableReason()
                + " Alternative: Umgebungsvariable " + ApiKeys.ANTHROPIC_ENV + " vor dem Start der App setzen.");
        Optional<ApiKeys.Found> found;
        try {
            found = services.apiKeys().anthropic();
        } catch (AcfException e) {
            keyStatus.setText("Schlüsselablage konnte nicht gelesen werden: " + e.getMessage());
            setDisabled(!available, true);
            return;
        }
        if (found.isEmpty()) {
            keyStatus.setText("Kein Schlüssel hinterlegt.");
            save.setText("Hinzufügen");
            setDisabled(!available, true);
            remove.setDisable(true);
            test.setDisable(true);
            return;
        }
        ApiKeys.Found key = found.get();
        keyStatus.setText("Hinterlegt: " + ApiKeys.mask(key.key()) + "  (aus " + key.location() + ")");
        save.setText(key.source() == ApiKeys.Source.STORE ? "Ändern" : "In sicherer Ablage speichern");
        setDisabled(!available, false);
        remove.setDisable(!available || key.source() != ApiKeys.Source.STORE);
    }

    private void setDisabled(boolean entryDisabled, boolean testDisabled) {
        input.setDisable(entryDisabled);
        save.setDisable(entryDisabled);
        test.setDisable(testDisabled);
    }

    private void save() {
        String key = input.getText() == null ? "" : input.getText().strip();
        input.clear();
        if (key.isEmpty()) {
            Ui.setNote(message, Ui.Tone.ERROR, "Bitte zuerst einen Schlüssel eingeben.");
            return;
        }
        String warning = ApiKeys.formatWarning(key);
        try {
            services.config().keyStore().save(ApiKeys.ANTHROPIC, key);
        } catch (AcfException e) {
            Ui.setNote(message, Ui.Tone.ERROR, "Speichern fehlgeschlagen: " + e.getMessage());
            return;
        }
        refresh();
        Ui.setNote(message, warning == null ? Ui.Tone.SUCCESS : Ui.Tone.WARNING,
                "Gespeichert in " + services.config().keyStore().description() + ": " + ApiKeys.mask(key) + "."
                        + (warning == null ? " Jetzt „Verbindung testen“ wählen." : " Hinweis: " + warning));
    }

    private void remove() {
        ApiKeyStore store = services.config().keyStore();
        Optional<String> stored;
        try {
            stored = store.read(ApiKeys.ANTHROPIC);
        } catch (AcfException e) {
            Ui.setNote(message, Ui.Tone.ERROR, e.getMessage());
            return;
        }
        if (stored.isEmpty()) {
            refresh();
            return;
        }
        if (!Dialogs.confirm(view.getScene() == null ? null : view.getScene().getWindow(), "Schlüssel entfernen",
                "Den Anthropic-Schlüssel " + ApiKeys.mask(stored.get()) + " aus " + store.description()
                        + " löschen? Danach ist die Skripterzeugung mit Claude nicht mehr möglich.", "Entfernen")) {
            return;
        }
        try {
            store.delete(ApiKeys.ANTHROPIC);
        } catch (AcfException e) {
            Ui.setNote(message, Ui.Tone.ERROR, "Entfernen fehlgeschlagen: " + e.getMessage());
            return;
        }
        refresh();
        Ui.setNote(message, Ui.Tone.SUCCESS, "Anthropic-Schlüssel entfernt.");
    }

    private void testConnection() {
        Optional<ApiKeys.Found> found;
        try {
            found = services.apiKeys().anthropic();
        } catch (AcfException e) {
            Ui.setNote(message, Ui.Tone.ERROR, e.getMessage());
            return;
        }
        if (found.isEmpty()) {
            Ui.setNote(message, Ui.Tone.ERROR, "Kein Schlüssel hinterlegt.");
            return;
        }
        AnthropicSettings settings = services.anthropic(found.get().key(), null, Duration.ofSeconds(30));
        test.setDisable(true);
        Ui.setNote(message, Ui.Tone.INFO, "Verbindungstest läuft …");
        services.load(() -> {
            try (AnthropicTextProvider provider = new AnthropicTextProvider(settings)) {
                return provider.testConnection(new CancellationToken());
            }
        }, check -> {
            test.setDisable(false);
            Ui.setNote(message, Ui.Tone.SUCCESS, String.format(Locale.GERMANY,
                    "Verbindung OK: Modell %s (%s) erreichbar, %.1f s.", check.displayName(), check.modelId(),
                    check.seconds()));
        }, e -> {
            test.setDisable(false);
            Ui.setNote(message, Ui.Tone.ERROR, "Verbindungstest fehlgeschlagen: "
                    + (e instanceof AiException ? e.getMessage() : String.valueOf(e.getMessage())));
        });
    }

    /** Nur für Tests: Text der letzten Meldung. */
    String message() {
        return message.isVisible() ? message.getText() : "";
    }
}
