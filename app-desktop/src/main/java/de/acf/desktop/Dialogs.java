package de.acf.desktop;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.stage.Window;

import java.util.Optional;

/**
 * Meldungsfenster. Fehler werden immer als verständlicher Text gezeigt, nie als Stacktrace;
 * Details stehen in {@code logs/acf.log}.
 */
final class Dialogs {

    /** Für Tests: Dialoge nicht anzeigen, sondern Antworten vorgeben. */
    interface Responder {
        boolean confirm(String title, String text);

        void show(Alert.AlertType type, String title, String text);
    }

    private static volatile Responder responder;

    private Dialogs() {
    }

    static void setResponder(Responder testResponder) {
        responder = testResponder;
    }

    /** Fragt nach; {@code true} nur bei „Ja“. */
    static boolean confirm(Window owner, String title, String text, String yesLabel) {
        Responder test = responder;
        if (test != null) {
            return test.confirm(title, text);
        }
        ButtonType yes = new ButtonType(yesLabel, ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("Abbrechen", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = alert(Alert.AlertType.CONFIRMATION, owner, title, text);
        alert.getButtonTypes().setAll(yes, no);
        Optional<ButtonType> answer = alert.showAndWait();
        return answer.isPresent() && answer.get() == yes;
    }

    static void info(Window owner, String title, String text) {
        show(Alert.AlertType.INFORMATION, owner, title, text);
    }

    static void error(Window owner, String title, String text) {
        show(Alert.AlertType.ERROR, owner, title, text);
    }

    /** Unerwarteter Fehler (Programmfehler): kurze Meldung statt Stacktrace. */
    static void unexpected(Throwable error) {
        String message = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
        show(Alert.AlertType.ERROR, null, "Unerwarteter Fehler",
                "Es ist ein unerwarteter Fehler aufgetreten:\n" + message
                        + "\n\nDetails stehen in logs/acf.log. Bitte melden, falls er erneut auftritt.");
    }

    private static void show(Alert.AlertType type, Window owner, String title, String text) {
        Responder test = responder;
        if (test != null) {
            test.show(type, title, text);
            return;
        }
        alert(type, owner, title, text).showAndWait();
    }

    private static Alert alert(Alert.AlertType type, Window owner, String title, String text) {
        Alert alert = new Alert(type);
        if (owner != null) {
            alert.initOwner(owner);
        }
        alert.setTitle(title);
        alert.setHeaderText(title);
        Label content = new Label(text);
        content.setWrapText(true);
        content.setMaxWidth(520);
        alert.getDialogPane().setContent(content);
        alert.getDialogPane().getStylesheets().add(Theme.stylesheet());
        return alert;
    }
}
