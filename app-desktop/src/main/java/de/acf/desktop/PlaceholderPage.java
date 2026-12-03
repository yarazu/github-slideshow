package de.acf.desktop;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Seite für einen Bereich, der noch nicht gebaut ist: sagt klar, wann er kommt – keine Attrappe. */
final class PlaceholderPage implements Page {

    private final Node view;

    PlaceholderPage(Area area) {
        String when = area.milestone.isEmpty() ? "Noch keinem Meilenstein zugeordnet"
                : "Kommt in " + area.milestone;
        Label badge = new Label(when);
        badge.getStyleClass().add("badge");
        VBox body = Ui.card("Geplant", Ui.text(area.plan),
                Ui.muted("Dieser Bereich hat noch keine Funktionen. Es werden keine Beispiel- oder Platzhalterdaten "
                        + "angezeigt."));
        view = Ui.page(area.title, null, badge, body);
        view.setId("seite-" + area.name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    public Node view() {
        return view;
    }
}
