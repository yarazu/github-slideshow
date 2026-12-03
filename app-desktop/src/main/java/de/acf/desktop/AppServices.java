package de.acf.desktop;

import de.acf.ai.anthropic.AnthropicSettings;
import de.acf.ai.cost.PriceTable;
import de.acf.ai.key.ApiKeyStore;
import de.acf.ai.key.ApiKeys;
import de.acf.ai.key.WindowsCredentialStore;
import de.acf.audio.ToolPaths;
import de.acf.persistence.Database;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Alles, was die Seiten von außen brauchen: Datenbank, Schlüsselablage, Programme,
 * Preistabelle, Hintergrund-Threads und das Öffnen von Dateien/Links. In Tests werden
 * Ablage, Umgebung, Pfade und die API-Adresse ersetzt.
 */
final class AppServices implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(AppServices.class);

    /** Öffnet Dateien, Ordner und Links mit dem Standardprogramm des Systems. */
    interface Opener {
        void open(String uri);
    }

    /**
     * Einstellungen.
     *
     * @param dbFile           Datenbankdatei
     * @param toolsDir         Ordner {@code tools} (FFmpeg, Piper, Stimmen)
     * @param environment      Umgebungsvariablen
     * @param keyStore         sichere Schlüsselablage
     * @param anthropicBaseUrl API-Adresse (nur Tests ändern sie)
     * @param maxRetries       Wiederholungen des SDK
     * @param priceFile        Preistabelle
     * @param outputRoot       Basisordner für Ausgaben; jeder Lauf bekommt einen Unterordner
     */
    record Config(Path dbFile, Path toolsDir, Map<String, String> environment, ApiKeyStore keyStore,
                  String anthropicBaseUrl, int maxRetries, Path priceFile, Path outputRoot) {

        /** Normalbetrieb: Arbeitsverzeichnis, Windows-Anmeldeinformationsverwaltung, offizielle API. */
        static Config standard() {
            Map<String, String> env = System.getenv();
            String db = env.get("ACF_DB");
            return new Config(db != null && !db.isBlank() ? Path.of(db) : Database.DEFAULT_FILE, Path.of("tools"),
                    env, new WindowsCredentialStore(), AnthropicSettings.DEFAULT_BASE_URL,
                    AnthropicSettings.DEFAULT_MAX_RETRIES, PriceTable.DEFAULT_FILE, Path.of("ausgabe"));
        }
    }

    private final Config config;
    private final Opener opener;
    private final Clock clock;
    private final ExecutorService background;
    private Database database;

    AppServices(Config config, Opener opener, Clock clock) {
        this.config = config;
        this.opener = opener;
        this.clock = clock;
        AtomicInteger count = new AtomicInteger();
        this.background = Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "acf-hintergrund-" + count.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    Config config() {
        return config;
    }

    Clock clock() {
        return clock;
    }

    Opener opener() {
        return opener;
    }

    ApiKeys apiKeys() {
        return new ApiKeys(config.keyStore(), config.environment());
    }

    /**
     * Öffnet die Datenbank beim ersten Aufruf (legt sie bei Bedarf an).
     *
     * @throws de.acf.persistence.PersistenceException mit verständlicher Meldung
     */
    synchronized Database database() {
        if (database == null) {
            database = Database.open(config.dbFile());
        }
        return database;
    }

    /**
     * Sucht FFmpeg, FFprobe, Piper und die Stimmen (bei jedem Aufruf neu, damit eine
     * Installation ohne Neustart erkannt wird).
     *
     * @throws de.acf.core.AcfException mit Installationshinweisen
     */
    ToolPaths tools() {
        return ToolPaths.resolve(ToolPaths.Overrides.none(), config.toolsDir(), config.environment());
    }

    /** @throws de.acf.core.AcfException wenn die Preistabelle fehlt oder ungültig ist */
    PriceTable prices() {
        return PriceTable.read(config.priceFile());
    }

    AnthropicSettings anthropic(String key, String effort, Duration timeout) {
        return new AnthropicSettings(key, config.anthropicBaseUrl(), AnthropicSettings.DEFAULT_MODEL, timeout,
                config.maxRetries(), effort);
    }

    /** Führt eine Aufgabe in einem Hintergrund-Thread aus (nie im UI-Thread). */
    void runInBackground(Runnable task) {
        background.execute(() -> {
            try {
                task.run();
            } catch (RuntimeException e) {
                LOG.error("Unerwarteter Fehler im Hintergrund", e);
                javafx.application.Platform.runLater(() -> Dialogs.unexpected(e));
            }
        });
    }

    /**
     * Berechnet etwas im Hintergrund und übergibt das Ergebnis bzw. den Fehler im UI-Thread.
     */
    <T> void load(java.util.function.Supplier<T> work, Consumer<T> onResult, Consumer<RuntimeException> onError) {
        background.execute(() -> {
            try {
                T result = work.get();
                Fx.later(() -> onResult.accept(result));
            } catch (RuntimeException e) {
                LOG.warn("Laden fehlgeschlagen: {}", e.getMessage());
                Fx.later(() -> onError.accept(e));
            }
        });
    }

    @Override
    public synchronized void close() {
        background.shutdownNow();
        try {
            background.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (database != null) {
            database.close();
            database = null;
        }
    }
}
