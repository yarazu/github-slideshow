package de.acf.desktop;

import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;

import java.util.List;

/**
 * Eintrag einer Auswahlliste. Nicht verfügbare Einträge sind sichtbar, aber deaktiviert und
 * als „noch nicht implementiert“ beschriftet.
 */
record Choice<T>(String label, T value, boolean available) {

    static <T> Choice<T> of(String label, T value) {
        return new Choice<>(label, value, true);
    }

    static <T> Choice<T> later(String label) {
        return new Choice<>(label + " – noch nicht implementiert", null, false);
    }

    @Override
    public String toString() {
        return label;
    }

    /** Auswahlliste, in der nicht verfügbare Einträge nicht gewählt werden können. */
    static <T> ComboBox<Choice<T>> combo(String id, List<Choice<T>> choices) {
        ComboBox<Choice<T>> combo = new ComboBox<>();
        combo.setId(id);
        combo.getItems().setAll(choices);
        combo.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Choice<T> item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.label());
                setDisable(!empty && item != null && !item.available());
                getStyleClass().remove("unavailable");
                if (!empty && item != null && !item.available()) {
                    getStyleClass().add("unavailable");
                }
            }
        });
        combo.getSelectionModel().select(0);
        combo.valueProperty().addListener((obs, old, now) -> {
            if (now != null && !now.available()) {
                combo.setValue(old != null && old.available() ? old : choices.get(0));
            }
        });
        combo.setMaxWidth(Double.MAX_VALUE);
        return combo;
    }
}
