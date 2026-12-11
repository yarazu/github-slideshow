package de.acf.desktop;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Hauptfenster: Navigation mit den elf Bereichen links, Inhalt rechts. */
final class MainWindow {

    private final BorderPane root = new BorderPane();
    private final StackPane content = new StackPane();
    private final Map<Area, Page> pages = new EnumMap<>(Area.class);
    private final Map<Area, ToggleButton> buttons = new EnumMap<>(Area.class);
    private final GeneratorPage generator;
    private Area current;

    MainWindow(AppServices services) {
        generator = new GeneratorPage(services, this::show);
        for (Area area : Area.values()) {
            pages.put(area, switch (area) {
                case DASHBOARD -> new DashboardPage(services, generator::activeDescription,
                        () -> show(Area.GENERATOR));
                case GENERATOR -> generator;
                case INTEGRATIONS -> new IntegrationsPage(services);
                case CHARACTER_STUDIO -> new CharacterStudioPage(services);
                case SETTINGS -> new SettingsPage(services);
                default -> new PlaceholderPage(area);
            });
        }

        VBox nav = new VBox(2);
        nav.getStyleClass().add("sidebar");
        nav.setPadding(new Insets(18, 10, 18, 10));
        Label brand = new Label("AI Content\nFactory Pro");
        brand.getStyleClass().add("brand");
        nav.getChildren().add(brand);
        ToggleGroup group = new ToggleGroup();
        for (Area area : Area.values()) {
            ToggleButton button = new ToggleButton(area.title);
            button.setId("nav-" + area.name().toLowerCase(Locale.ROOT));
            button.setToggleGroup(group);
            button.getStyleClass().add("nav-button");
            button.setMaxWidth(Double.MAX_VALUE);
            if (!area.implemented()) {
                button.getStyleClass().add("nav-later");
                button.setText(area.title + (area.milestone.isEmpty() ? "  ·  später"
                        : "  ·  M" + area.milestone.replace("Meilenstein ", "")));
            }
            button.setOnAction(e -> show(area));
            buttons.put(area, button);
            nav.getChildren().add(button);
        }
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Label version = new Label("Meilenstein 5");
        version.getStyleClass().add("muted");
        nav.getChildren().addAll(spacer, version);
        // Ein Klick auf den aktiven Eintrag darf die Auswahl nicht aufheben.
        group.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null && old != null) {
                old.setSelected(true);
            }
        });

        content.getStyleClass().add("content");
        root.setLeft(nav);
        root.setCenter(content);
        root.getStyleClass().add("app-root");
        show(Area.DASHBOARD);
    }

    Parent root() {
        return root;
    }

    void show(Area area) {
        if (current != null && current != area) {
            pages.get(current).hidden();
        }
        current = area;
        Page page = pages.get(area);
        Node node = page.view();
        content.getChildren().setAll(node);
        // Skins sofort anlegen, damit der Seiteninhalt (im ScrollPane) gleich vollständig im Szenegraph ist.
        root.applyCss();
        root.layout();
        buttons.get(area).setSelected(true);
        page.shown();
    }

    Area current() {
        return current;
    }

    @SuppressWarnings("unchecked")
    <T extends Page> T page(Area area) {
        return (T) pages.get(area);
    }

    GeneratorPage generator() {
        return generator;
    }
}
