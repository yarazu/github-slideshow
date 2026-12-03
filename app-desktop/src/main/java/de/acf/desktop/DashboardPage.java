package de.acf.desktop;

import de.acf.persistence.RunRepository;
import de.acf.persistence.RunStatus;
import de.acf.persistence.StatsRepository;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.ZoneId;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/** Dashboard: echte Kennzahlen aus der Verlaufsdatenbank und die letzten Läufe. */
final class DashboardPage implements Page {

    /** Daten einer Anzeige. */
    record Data(StatsRepository.Stats stats, List<RunRepository.RunRecord> runs) {
    }

    private final AppServices services;
    private final Supplier<String> activeRun;
    private final Runnable openGenerator;
    private final Node view;
    private final FlowPane tiles = new FlowPane(12, 12);
    private final VBox costs = new VBox(6);
    private final Label active = Ui.text("");
    private final Label error = Ui.note(Ui.Tone.ERROR, "");
    private final Label updated = Ui.muted("");
    private final TableView<RunRepository.RunRecord> table = new TableView<>();
    private final Label empty = Ui.muted("Noch keine Läufe gespeichert. Das erste Video im Video Generator erzeugen.");

    DashboardPage(AppServices services, Supplier<String> activeRun, Runnable openGenerator) {
        this.services = services;
        this.activeRun = activeRun;
        this.openGenerator = openGenerator;
        Ui.show(error, false);

        Button refresh = new Button("Aktualisieren");
        refresh.setId("dashboard-aktualisieren");
        refresh.setOnAction(e -> shown());
        Button generate = new Button("Neues Video erzeugen");
        generate.getStyleClass().add("accent");
        generate.setOnAction(e -> openGenerator.run());
        HBox actions = new HBox(10, generate, refresh, updated);
        actions.setAlignment(Pos.CENTER_LEFT);

        buildTable();
        VBox runs = Ui.card("Letzte Läufe", empty, table);
        view = Ui.page("Dashboard", "Kennzahlen aus der Verlaufsdatenbank – nur echte, gespeicherte Läufe.",
                actions, error, Ui.card("Aktive Generierung", active), tiles, Ui.card("KI-Kosten", costs), runs);
        view.setId("seite-dashboard");
    }

    @Override
    public Node view() {
        return view;
    }

    @Override
    public void shown() {
        active.setText(activeRun.get());
        services.load(() -> new Data(
                        new StatsRepository(services.database()).stats(services.clock().instant(), ZoneId.systemDefault()),
                        new RunRepository(services.database()).list(10)),
                this::show,
                e -> Ui.setNote(error, Ui.Tone.ERROR, "Die Verlaufsdatenbank konnte nicht gelesen werden: "
                        + e.getMessage()));
    }

    private void show(Data data) {
        Ui.show(error, false);
        StatsRepository.Stats s = data.stats();
        tiles.getChildren().setAll(
                tile("Videos gesamt", s.videosTotal(), "kennzahl-videos-gesamt"),
                tile("Videos heute", s.videosToday(), "kennzahl-videos-heute"),
                tile("Videos diese Woche", s.videosThisWeek(), "kennzahl-videos-woche"),
                tile("Erfolgreich", s.runsSucceeded(), "kennzahl-erfolgreich"),
                tile("QA nicht bestanden", s.runsQaFailed(), "kennzahl-qa"),
                tile("Fehlgeschlagen", s.runsFailed(), "kennzahl-fehlgeschlagen"),
                tile("Abgebrochen", s.runsCancelled(), "kennzahl-abgebrochen"));
        if (s.runsOpen() > 0) {
            tiles.getChildren().add(tile("Ohne Abschluss", s.runsOpen(), "kennzahl-offen"));
        }

        costs.getChildren().clear();
        if (s.apiCalls() == 0) {
            costs.getChildren().add(Ui.muted("Noch keine KI-Aufrufe – bisher sind keine Kosten entstanden."));
        } else {
            for (StatsRepository.CostSum sum : s.costs()) {
                Label amount = new Label(Formats.money(sum.cost(), sum.currency()));
                amount.getStyleClass().add("metric-value");
                amount.setId("kosten-" + sum.currency());
                costs.getChildren().add(amount);
            }
            costs.getChildren().add(Ui.muted(Formats.integer(s.apiCalls()) + " KI-Aufrufe, "
                    + Formats.integer(s.inputTokens()) + " Eingabe-Tokens, " + Formats.integer(s.outputTokens())
                    + " Ausgabe-Tokens (Summe aller gespeicherten Aufrufe; Preise laut config/preise.json)."));
            if (s.callsWithoutPrice() > 0) {
                costs.getChildren().add(Ui.note(Ui.Tone.WARNING, s.callsWithoutPrice()
                        + " Aufruf(e) ohne bekannten Preis – nicht in der Summe enthalten."));
            }
        }

        table.getItems().setAll(data.runs());
        Ui.show(empty, data.runs().isEmpty());
        Ui.show(table, !data.runs().isEmpty());
        updated.setText("Stand: " + Formats.dateTime(services.clock().instant()));
    }

    private static Node tile(String title, int value, String id) {
        Label number = new Label(Formats.integer(value));
        number.getStyleClass().add("metric-value");
        number.setId(id);
        Label caption = new Label(title);
        caption.getStyleClass().add("muted");
        VBox tile = new VBox(4, number, caption);
        tile.getStyleClass().addAll("card", "metric");
        tile.setMinWidth(150);
        return tile;
    }

    private void buildTable() {
        table.setId("dashboard-laeufe");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setFixedCellSize(30);
        table.setPrefHeight(30 * 11 + 4);
        table.setMinHeight(Region.USE_PREF_SIZE);
        table.getColumns().add(column("Nr.", r -> String.valueOf(r.id()), 50));
        table.getColumns().add(column("Start", r -> Formats.dateTime(r.startedAt()), 130));
        table.getColumns().add(column("Inhalt", DashboardPage::content, 280));
        table.getColumns().add(column("Status", r -> r.status() == RunStatus.RUNNING ? "läuft (oder unterbrochen)"
                : r.status().label(), 200));
        table.getColumns().add(column("Dauer", r -> Formats.duration(r.durationMs()), 90));
        table.getColumns().add(column("Fehler", r -> r.error() == null ? "" : r.error(), 200));
    }

    private static String content(RunRepository.RunRecord run) {
        if (run.topic() != null) {
            return "Thema: " + run.topic();
        }
        if (run.inputFile() != null) {
            return "Datei: " + run.inputFile().getFileName();
        }
        return "Beispielgeschichte";
    }

    private static TableColumn<RunRepository.RunRecord, String> column(
            String title, Function<RunRepository.RunRecord, String> value, double width) {
        TableColumn<RunRepository.RunRecord, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        column.setSortable(false);
        return column;
    }
}
