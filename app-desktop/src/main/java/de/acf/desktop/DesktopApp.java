package de.acf.desktop;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;

/** Die Desktop-App (JavaFX, Dark Mode). */
public final class DesktopApp extends Application {

    private static final Logger LOG = LoggerFactory.getLogger(DesktopApp.class);

    private AppServices services;
    private MainWindow window;

    @Override
    public void start(Stage stage) {
        installErrorHandler();
        services = new AppServices(AppServices.Config.standard(), uri -> getHostServices().showDocument(uri),
                Clock.systemDefaultZone());
        window = new MainWindow(services);
        Scene scene = createScene(window);
        stage.setTitle("AI Content Factory Pro");
        stage.setScene(scene);
        stage.setMinWidth(1000);
        stage.setMinHeight(700);
        stage.setOnCloseRequest(event -> {
            if (window.generator().isRunning()) {
                boolean stop = Dialogs.confirm(stage, "Generierung läuft",
                        "Gerade wird ein Video erzeugt. Abbrechen und die App beenden?", "Abbrechen und beenden");
                if (!stop) {
                    event.consume();
                    return;
                }
                window.generator().cancelAndWait(15_000);
            }
        });
        stage.show();
        LOG.info("Desktop-App gestartet");
    }

    static Scene createScene(MainWindow window) {
        Scene scene = new Scene(window.root(), 1280, 860);
        scene.getStylesheets().add(Theme.stylesheet());
        return scene;
    }

    @Override
    public void stop() {
        if (window != null && window.generator().isRunning()) {
            window.generator().cancelAndWait(15_000);
        }
        if (services != null) {
            services.close();
        }
        LOG.info("Desktop-App beendet");
    }

    /** Unerwartete Fehler als verständliche Meldung statt Stacktrace; Details ins Protokoll. */
    static void installErrorHandler() {
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            LOG.error("Unerwarteter Fehler in Thread {}", thread.getName(), error);
            // Immer nachgelagert: showAndWait ist während Layout/Animation nicht erlaubt.
            Platform.runLater(() -> Dialogs.unexpected(error));
        });
    }
}
