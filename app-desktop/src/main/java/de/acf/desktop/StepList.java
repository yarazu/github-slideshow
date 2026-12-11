package de.acf.desktop;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.ColumnConstraints;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Fortschritt je Pipeline-Schritt: Status, Name, Balken und Detail. Nur im UI-Thread verwenden. */
final class StepList extends GridPane {

    enum State {
        WAITING("○", "step-waiting"), RUNNING("▶", "step-running"), DONE("✓", "step-done"),
        FAILED("✕", "step-failed"), CANCELLED("■", "step-cancelled");

        final String icon;
        final String styleClass;

        State(String icon, String styleClass) {
            this.icon = icon;
            this.styleClass = styleClass;
        }
    }

    /** Eine Zeile. */
    static final class Row {
        final String id;
        final Label icon = new Label();
        final Label name;
        final ProgressBar bar = new ProgressBar(0);
        final Label detail = new Label();
        State state = State.WAITING;

        Row(String id, String title) {
            this.id = id;
            this.name = new Label(title);
            bar.setMaxWidth(Double.MAX_VALUE);
            detail.getStyleClass().add("muted");
            detail.setMinWidth(160);
        }
    }

    private final Map<String, Row> rows = new LinkedHashMap<>();

    StepList() {
        setHgap(12);
        setVgap(8);
        setId("schritte");
        getStyleClass().add("steps");
        ColumnConstraints icon = new ColumnConstraints(22);
        ColumnConstraints name = new ColumnConstraints(230);
        ColumnConstraints bar = new ColumnConstraints(120, 260, Double.MAX_VALUE);
        bar.setHgrow(Priority.ALWAYS);
        ColumnConstraints detail = new ColumnConstraints(160, 220, Double.MAX_VALUE);
        getColumnConstraints().setAll(icon, name, bar, detail);
    }

    /** Legt die Schritte neu an (alle wartend). */
    void reset(List<String[]> idAndTitle) {
        getChildren().clear();
        rows.clear();
        int line = 0;
        for (String[] entry : idAndTitle) {
            Row row = new Row(entry[0], entry[1]);
            rows.put(row.id, row);
            addRow(line++, row.icon, row.name, row.bar, row.detail);
            GridPane.setFillWidth(row.bar, true);
            row.icon.setAlignment(Pos.CENTER);
            apply(row, State.WAITING);
        }
    }

    /** Startet bzw. aktualisiert einen Schritt; alle vorherigen gelten als erledigt. */
    void running(String id, double progress, String detail) {
        Row row = rows.get(id);
        if (row == null) {
            return;
        }
        for (Row before : rows.values()) {
            if (before == row) {
                break;
            }
            if (before.state == State.WAITING || before.state == State.RUNNING) {
                done(before.id, null);
            }
        }
        apply(row, State.RUNNING);
        row.bar.setProgress(progress);
        if (detail != null) {
            row.detail.setText(detail);
        }
    }

    void done(String id, String detail) {
        Row row = rows.get(id);
        if (row == null) {
            return;
        }
        apply(row, State.DONE);
        row.bar.setProgress(1);
        if (detail != null) {
            row.detail.setText(detail);
        }
    }

    /** Beendet den laufenden Schritt mit {@code state} (Fehler oder Abbruch). */
    void stopRunning(State state, String detail) {
        for (Row row : rows.values()) {
            if (row.state == State.RUNNING) {
                apply(row, state);
                if (row.bar.getProgress() < 0) {
                    row.bar.setProgress(0);
                }
                if (detail != null) {
                    row.detail.setText(detail);
                }
            }
        }
    }

    /** Für Tests und Anzeigen: Zustand aller Schritte in Reihenfolge. */
    List<String> states() {
        List<String> result = new ArrayList<>();
        rows.values().forEach(r -> result.add(r.id + ":" + r.state));
        return result;
    }

    private static void apply(Row row, State state) {
        row.state = state;
        row.icon.setText(state.icon);
        for (State s : State.values()) {
            row.icon.getStyleClass().remove(s.styleClass);
            row.name.getStyleClass().remove(s.styleClass);
        }
        row.icon.getStyleClass().add(state.styleClass);
        row.name.getStyleClass().add(state.styleClass);
    }
}
