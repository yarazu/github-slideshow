package de.acf.desktop;

import de.acf.ai.key.ApiKeyStore;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import javafx.scene.control.TextInputControl;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** Startet JavaFX headless (Monocle) und hilft beim Bedienen und Warten. */
final class FxTestSupport {

    private static boolean started;

    private FxTestSupport() {
    }

    static synchronized void startFx() {
        if (!started) {
            Platform.startup(() -> {
            });
            Platform.setImplicitExit(false);
            started = true;
        }
    }

    /** Führt {@code action} im UI-Thread aus und liefert das Ergebnis. */
    static <T> T onFx(Callable<T> action) {
        CompletableFuture<T> future = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                future.complete(action.call());
            } catch (Throwable e) {
                future.completeExceptionally(e);
            }
        });
        try {
            return future.get(30, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new AssertionError("Aktion im UI-Thread fehlgeschlagen: " + e, e);
        }
    }

    static void run(Runnable action) {
        onFx(() -> {
            action.run();
            return null;
        });
    }

    /** Wartet, bis die Bedingung (im UI-Thread geprüft) erfüllt ist. */
    static void waitUntil(String what, Duration timeout, BooleanSupplier condition) {
        Instant end = Instant.now().plus(timeout);
        while (Instant.now().isBefore(end)) {
            if (onFx(condition::getAsBoolean)) {
                return;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
        throw new AssertionError("Zeitüberschreitung beim Warten auf: " + what);
    }

    /** Projektwurzel (Arbeitsordner der Tests ist die Wurzel; zur Sicherheit suchen). */
    static Path root() {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("samples/story-zukunft.json"))) {
            root = root.getParent();
        }
        return root;
    }

    /** Alle sichtbaren Texte (Beschriftungen und Eingabefelder) unterhalb von {@code node}. */
    static List<String> texts(Node node) {
        List<String> result = new ArrayList<>();
        collect(node, result);
        return result;
    }

    private static void collect(Node node, List<String> out) {
        if (node instanceof Labeled labeled && labeled.getText() != null) {
            out.add(labeled.getText());
        }
        if (node instanceof TextInputControl input && input.getText() != null) {
            out.add(input.getText());
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collect(child, out);
            }
        }
    }

    /** Ein Fenster mit dem Hauptfenster der App. */
    record App(Stage stage, Scene scene, MainWindow window, AppServices services, List<String> opened) {

        <T extends Node> T find(String id) {
            @SuppressWarnings("unchecked")
            T node = (T) scene.lookup("#" + id);
            if (node == null) {
                throw new AssertionError("Element #" + id + " nicht gefunden");
            }
            return node;
        }

        void close() {
            run(stage::close);
            window.generator().cancelAndWait(20_000);
            services.close();
        }
    }

    static App open(AppServices.Config config) {
        startFx();
        List<String> opened = new ArrayList<>();
        AppServices services = new AppServices(config, opened::add, Clock.systemDefaultZone());
        return onFx(() -> {
            MainWindow window = new MainWindow(services);
            Scene scene = DesktopApp.createScene(window);
            Stage stage = new Stage();
            stage.setScene(scene);
            stage.show();
            return new App(stage, scene, window, services, opened);
        });
    }

    /** Einstellungen für Tests: temporäre Datenbank und Ausgabe, echte Programme, Testablage. */
    static AppServices.Config config(Path dir, ApiKeyStore store, String baseUrl) {
        Path root = root();
        Map<String, String> env = new HashMap<>(System.getenv());
        env.remove("ANTHROPIC_API_KEY");
        return new AppServices.Config(dir.resolve("acf.db"), root.resolve("tools"), env, store,
                baseUrl == null ? "http://127.0.0.1:9" : baseUrl, 0, root.resolve("config/preise.json"),
                dir.resolve("ausgabe"));
    }

    /** Überspringt den Test, wenn FFmpeg/Piper fehlen (bash scripts/setup-cloud.sh). */
    static void assumeTools(AppServices.Config config) {
        try {
            de.acf.audio.ToolPaths.resolve(de.acf.audio.ToolPaths.Overrides.none(), config.toolsDir(),
                    config.environment());
        } catch (RuntimeException e) {
            org.junit.jupiter.api.Assumptions.assumeTrue(false, "Programme fehlen: " + e.getMessage());
        }
    }

    /** Schlüsselablage im Speicher (nur Tests). */
    static final class MemoryKeyStore implements ApiKeyStore {
        private final Map<String, String> keys = new HashMap<>();
        private final boolean available;

        MemoryKeyStore(boolean available) {
            this.available = available;
        }

        @Override
        public String description() {
            return "Testablage im Speicher";
        }

        @Override
        public boolean isAvailable() {
            return available;
        }

        @Override
        public String unavailableReason() {
            return "Die Windows-Anmeldeinformationsverwaltung gibt es nur unter Windows.";
        }

        @Override
        public synchronized Optional<String> read(String provider) {
            return Optional.ofNullable(keys.get(provider));
        }

        @Override
        public synchronized void save(String provider, String key) {
            keys.put(provider, key);
        }

        @Override
        public synchronized boolean delete(String provider) {
            return keys.remove(provider) != null;
        }
    }
}
