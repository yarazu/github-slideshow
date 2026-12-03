package de.acf.desktop;

import de.acf.ai.anthropic.AnthropicSettings;
import de.acf.ai.anthropic.AnthropicTextProvider;
import de.acf.ai.cost.PriceTable;
import de.acf.audio.ToolPaths;
import de.acf.core.AcfException;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.VBox;

import java.util.Locale;

/**
 * Einstellungen: zeigt, welche Datenbank, Programme und Preise die App tatsächlich verwendet.
 * In Meilenstein 4 nur zur Anzeige; geändert wird über Umgebungsvariablen bzw. Dateien.
 */
final class SettingsPage implements Page {

    /** Was die Seite anzeigt (im Hintergrund ermittelt). */
    record Info(String database, String tools, boolean toolsOk, String prices) {
    }

    private final AppServices services;
    private final Node view;
    private final VBox database = new VBox(6);
    private final VBox tools = new VBox(6);
    private final VBox prices = new VBox(6);

    SettingsPage(AppServices services) {
        this.services = services;
        Button check = new Button("Erneut prüfen");
        check.setId("einstellungen-pruefen");
        check.setOnAction(e -> shown());
        tools.setId("programme");
        VBox howTo = Ui.card("Ändern",
                Ui.text("Datenbank: Umgebungsvariable ACF_DB (Standard daten/acf.db im Arbeitsordner)."),
                Ui.text("Programme: Ordner tools/ (tools/ffmpeg/bin, tools/piper, tools/voices) oder Umgebungsvariablen "
                        + "ACF_FFMPEG, ACF_FFPROBE, ACF_PIPER, ACF_VOICES; sonst wird im PATH gesucht."),
                Ui.text("Preise: config/preise.json (Quelle und Stand stehen in der Datei)."),
                Ui.text("Protokoll: logs/acf.log (ohne Schlüssel und ohne Prompt-Inhalte)."),
                Ui.muted("Änderungen an Umgebungsvariablen wirken nach einem Neustart der App. Eine Bearbeitung "
                        + "direkt in der App ist noch nicht implementiert."));
        view = Ui.page("Einstellungen", "Was die App gerade verwendet.", check,
                Ui.card("Verlaufsdatenbank", database), Ui.card("Programme", tools),
                Ui.card("KI-Modell und Preise", prices), howTo);
        view.setId("seite-einstellungen");
    }

    @Override
    public Node view() {
        return view;
    }

    @Override
    public void shown() {
        services.load(this::collect, this::show, e -> Dialogs.unexpected(e));
    }

    private Info collect() {
        String db;
        try {
            var database = services.database();
            db = database.file() + "\nSchema-Version " + database.schemaVersion();
        } catch (AcfException e) {
            db = "Nicht verfügbar: " + e.getMessage();
        }
        String toolText;
        boolean ok;
        try {
            ToolPaths paths = services.tools();
            toolText = "FFmpeg:  " + paths.ffmpeg() + "\nFFprobe: " + paths.ffprobe() + "\nPiper:   " + paths.piper()
                    + "\nStimmen: " + paths.voices();
            ok = true;
        } catch (AcfException e) {
            toolText = e.getMessage();
            ok = false;
        }
        String priceText;
        try {
            PriceTable table = services.prices();
            String model = AnthropicSettings.DEFAULT_MODEL;
            priceText = "Modell: " + model + "\n" + table.price(AnthropicTextProvider.PROVIDER, model)
                    .map(p -> String.format(Locale.GERMANY, "Preis: %.2f %s Eingabe / %.2f %s Ausgabe je Million "
                            + "Tokens", p.inputPerMTok(), table.currency(), p.outputPerMTok(), table.currency()))
                    .orElse("Kein Preis für dieses Modell hinterlegt.")
                    + "\nQuelle: " + table.source() + " (Stand " + table.retrieved() + ")\nDatei: "
                    + services.config().priceFile().toAbsolutePath();
        } catch (AcfException e) {
            priceText = "Preistabelle nicht lesbar: " + e.getMessage();
        }
        return new Info(db, toolText, ok, priceText);
    }

    private void show(Info info) {
        database.getChildren().setAll(Ui.text(info.database()));
        tools.getChildren().setAll(info.toolsOk()
                ? Ui.note(Ui.Tone.SUCCESS, "Alle Programme gefunden.")
                : Ui.note(Ui.Tone.ERROR, "Programme fehlen – Videos können erst nach der Installation erzeugt werden."),
                mono(info.tools()));
        prices.getChildren().setAll(mono(info.prices()));
    }

    private static Node mono(String text) {
        var label = Ui.text(text);
        label.getStyleClass().add("mono");
        return label;
    }
}
