package de.acf.desktop;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Bausteine für ein einheitliches Aussehen der Seiten. */
final class Ui {

    /** Art einer Meldung (bestimmt die Farbe). */
    enum Tone {
        INFO("note-info"), SUCCESS("note-success"), WARNING("note-warning"), ERROR("note-error");

        final String styleClass;

        Tone(String styleClass) {
            this.styleClass = styleClass;
        }
    }

    private Ui() {
    }

    /** Seitenrahmen mit Titel, Untertitel und scrollbarem Inhalt. */
    static ScrollPane page(String title, String subtitle, Node... content) {
        VBox box = new VBox(16);
        box.getStyleClass().add("page");
        box.setPadding(new Insets(28, 32, 32, 32));
        Label heading = new Label(title);
        heading.getStyleClass().add("page-title");
        box.getChildren().add(heading);
        if (subtitle != null) {
            box.getChildren().add(muted(subtitle));
        }
        box.getChildren().addAll(content);
        ScrollPane scroll = new ScrollPane(box);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("page-scroll");
        return scroll;
    }

    /** Karte mit Überschrift. */
    static VBox card(String title, Node... content) {
        VBox card = new VBox(10);
        card.getStyleClass().add("card");
        if (title != null) {
            Label heading = new Label(title);
            heading.getStyleClass().add("card-title");
            card.getChildren().add(heading);
        }
        card.getChildren().addAll(content);
        return card;
    }

    static Label muted(String text) {
        Label label = text(text);
        label.getStyleClass().add("muted");
        return label;
    }

    static Label text(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMinHeight(Label.USE_PREF_SIZE);
        return label;
    }

    /** Farbige Meldung (Erfolg, Hinweis, Fehler). */
    static Label note(Tone tone, String text) {
        Label label = text(text);
        label.getStyleClass().addAll("note", tone.styleClass);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }

    /** Setzt Text und Farbe einer vorhandenen Meldung. */
    static void setNote(Label label, Tone tone, String text) {
        for (Tone t : Tone.values()) {
            label.getStyleClass().remove(t.styleClass);
        }
        if (!label.getStyleClass().contains("note")) {
            label.getStyleClass().add("note");
        }
        label.getStyleClass().add(tone.styleClass);
        label.setText(text);
        show(label, text != null && !text.isEmpty());
    }

    /** Ein- oder ausblenden, ohne Platz zu belegen. */
    static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    static void grow(Node node) {
        VBox.setVgrow(node, Priority.ALWAYS);
    }
}
