package de.acf.cli;

import de.acf.ai.AiException;
import de.acf.ai.anthropic.AnthropicSettings;
import de.acf.ai.anthropic.AnthropicTextProvider;
import de.acf.ai.key.ApiKeyStore;
import de.acf.ai.key.ApiKeys;
import de.acf.core.AcfException;
import de.acf.core.task.CancellationToken;
import de.acf.core.task.CancelledException;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;

import java.io.PrintStream;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Callable;

/** {@code acf schluessel setzen|pruefen|loeschen}: Anthropic-API-Schlüssel verwalten. */
@Command(name = "schluessel", mixinStandardHelpOptions = true, sortOptions = false,
        description = {"Verwaltet den Anthropic-API-Schlüssel in der Windows-Anmeldeinformationsverwaltung.",
                "Schlüssel erstellen: " + ApiKeys.ANTHROPIC_KEY_PAGE,
                "Ohne Windows (z. B. Linux/CI) wird die Umgebungsvariable " + ApiKeys.ANTHROPIC_ENV
                        + " gelesen; gespeichert wird dort nichts."},
        commandListHeading = "%nBefehle:%n")
final class KeyCommand implements Callable<Integer> {

    private final CliContext context;

    @CommandLine.Spec
    CommandLine.Model.CommandSpec spec;

    private KeyCommand(CliContext context) {
        this.context = context;
    }

    static CommandLine commandLine(CliContext context) {
        CommandLine commandLine = new CommandLine(new KeyCommand(context));
        commandLine.addSubcommand("setzen", new Set(context));
        commandLine.addSubcommand("pruefen", new Check(context));
        commandLine.addSubcommand("loeschen", new Delete(context));
        return commandLine;
    }

    @Override
    public Integer call() {
        spec.commandLine().usage(context.console());
        return Main.INPUT_ERROR;
    }

    // ------------------------------------------------------------------ setzen

    @Command(name = "setzen", mixinStandardHelpOptions = true, sortOptions = false,
            description = {"Speichert den Anthropic-Schlüssel sicher (verdeckte Eingabe) und testet die Verbindung.",
                    "Den Schlüssel nie als Programmargument übergeben – er landet sonst im Befehlsverlauf."})
    static final class Set implements Callable<Integer> {

        private final CliContext context;

        @Option(names = "--stdin", description = "Schlüssel aus der Standardeingabe lesen (für Skripte, z. B. per Pipe)")
        boolean stdin;

        @Option(names = "--ohne-test", description = "Nach dem Speichern keinen Verbindungstest ausführen")
        boolean skipTest;

        @Mixin
        AnthropicOptions anthropic;

        Set(CliContext context) {
            this.context = context;
        }

        @Override
        public Integer call() {
            PrintStream console = context.console();
            ApiKeyStore store = context.keyStore();
            if (!store.isAvailable()) {
                console.println("FEHLER: " + store.unavailableReason());
                console.println("Alternative ohne sichere Ablage: Umgebungsvariable " + ApiKeys.ANTHROPIC_ENV
                        + " setzen (wird von 'acf generieren' gelesen).");
                return Main.INPUT_ERROR;
            }
            String key = readKey(console);
            if (key == null) {
                return Main.INPUT_ERROR;
            }
            String warning = ApiKeys.formatWarning(key);
            if (warning != null) {
                console.println("Hinweis: " + warning);
            }
            try {
                store.save(ApiKeys.ANTHROPIC, key);
            } catch (AcfException e) {
                console.println("FEHLER: " + e.getMessage());
                return Main.RUNTIME_ERROR;
            }
            console.println("Gespeichert in: " + store.description());
            console.println("Schlüssel: " + ApiKeys.mask(key));
            if (skipTest) {
                return Main.OK;
            }
            return Cancellation.run(token -> ConnectionTest.run(console, anthropic.settings(key, null), token));
        }

        private String readKey(PrintStream console) {
            String key;
            if (stdin) {
                key = context.input().readLine();
            } else if (context.input().interactive()) {
                char[] chars = context.input().readHidden("Anthropic-API-Schlüssel (Eingabe bleibt unsichtbar): ");
                key = chars == null ? null : new String(chars);
                if (chars != null) {
                    Arrays.fill(chars, '\0');
                }
            } else {
                console.println("FEHLER: Keine interaktive Konsole – verdeckte Eingabe ist nicht möglich.");
                console.println("Bitte 'acf schluessel setzen' direkt im Terminal starten (nicht über Gradle), z. B.");
                console.println("  app-cli\\build\\install\\acf\\bin\\acf.bat schluessel setzen   (Windows)");
                console.println("oder den Schlüssel per Pipe übergeben: ... | acf schluessel setzen --stdin");
                return null;
            }
            if (key == null || key.isBlank()) {
                console.println("FEHLER: Es wurde kein Schlüssel eingegeben.");
                return null;
            }
            return key.strip();
        }
    }

    // ------------------------------------------------------------------ pruefen

    @Command(name = "pruefen", mixinStandardHelpOptions = true, sortOptions = false,
            description = "Zeigt, ob und wo ein Schlüssel hinterlegt ist (maskiert), und testet die Verbindung zur API.")
    static final class Check implements Callable<Integer> {

        private final CliContext context;

        @Option(names = "--ohne-verbindung", description = "Nur die Ablage prüfen, keinen Verbindungstest")
        boolean offline;

        @Mixin
        AnthropicOptions anthropic;

        Check(CliContext context) {
            this.context = context;
        }

        @Override
        public Integer call() {
            PrintStream console = context.console();
            ApiKeyStore store = context.keyStore();
            console.println("Sichere Ablage: " + (store.isAvailable() ? store.description()
                    : "nicht verfügbar – " + store.unavailableReason()));
            Optional<ApiKeys.Found> found;
            try {
                found = context.apiKeys().anthropic();
            } catch (AcfException e) {
                console.println("FEHLER: " + e.getMessage());
                return Main.RUNTIME_ERROR;
            }
            if (found.isEmpty()) {
                console.println("Kein Anthropic-Schlüssel hinterlegt.");
                printHowToGetKey(console);
                return Main.INPUT_ERROR;
            }
            console.println("Schlüssel: " + ApiKeys.mask(found.get().key()) + " (aus " + found.get().location() + ")");
            if (offline) {
                return Main.OK;
            }
            try {
                return Cancellation.run(token -> ConnectionTest.run(console,
                        anthropic.settings(found.get().key(), null), token));
            } catch (IllegalArgumentException e) {
                console.println("FEHLER: " + e.getMessage());
                return Main.INPUT_ERROR;
            }
        }
    }

    // ------------------------------------------------------------------ loeschen

    @Command(name = "loeschen", mixinStandardHelpOptions = true, sortOptions = false,
            description = "Entfernt den Anthropic-Schlüssel aus der sicheren Ablage (mit Rückfrage).")
    static final class Delete implements Callable<Integer> {

        private final CliContext context;

        @Option(names = {"-j", "--ja"}, description = "Ohne Rückfrage löschen")
        boolean yes;

        Delete(CliContext context) {
            this.context = context;
        }

        @Override
        public Integer call() {
            PrintStream console = context.console();
            ApiKeyStore store = context.keyStore();
            if (!store.isAvailable()) {
                console.println("FEHLER: " + store.unavailableReason());
                if (context.environment().containsKey(ApiKeys.ANTHROPIC_ENV)) {
                    console.println("Der Schlüssel kommt aus der Umgebungsvariable " + ApiKeys.ANTHROPIC_ENV
                            + "; diese bitte selbst entfernen.");
                }
                return Main.INPUT_ERROR;
            }
            try {
                Optional<String> stored = store.read(ApiKeys.ANTHROPIC);
                if (stored.isEmpty()) {
                    console.println("In " + store.description() + " ist kein Anthropic-Schlüssel gespeichert.");
                    return Main.OK;
                }
                if (!yes) {
                    console.print("Schlüssel " + ApiKeys.mask(stored.get()) + " wirklich löschen? (j/n): ");
                    console.flush();
                    String answer = context.input().readLine();
                    if (answer == null || !answer.strip().toLowerCase(Locale.ROOT).startsWith("j")) {
                        console.println("Nicht gelöscht.");
                        return Main.OK;
                    }
                }
                store.delete(ApiKeys.ANTHROPIC);
                console.println("Anthropic-Schlüssel gelöscht.");
                return Main.OK;
            } catch (AcfException e) {
                console.println("FEHLER: " + e.getMessage());
                return Main.RUNTIME_ERROR;
            }
        }
    }

    static void printHowToGetKey(PrintStream console) {
        console.println("So bekommen Sie einen Schlüssel:");
        console.println("  1. In der Claude Console anmelden bzw. registrieren: https://platform.claude.com/");
        console.println("  2. Guthaben aufladen (die API hat keine Gratisstufe): https://platform.claude.com/settings/billing");
        console.println("  3. Schlüssel erstellen: " + ApiKeys.ANTHROPIC_KEY_PAGE
                + " (am besten auf einen Arbeitsbereich beschränkt)");
        console.println("  4. Speichern: acf schluessel setzen   (verdeckte Eingabe, Windows-Anmeldeinformationsverwaltung)");
        console.println("     ohne Windows: Umgebungsvariable " + ApiKeys.ANTHROPIC_ENV + " setzen");
        console.println("Der Schlüssel schaltet die Skripterzeugung mit Claude frei (kostenpflichtig je Token).");
    }

    /** Verbindungstest und verständliche Ausgabe. */
    static final class ConnectionTest {

        private ConnectionTest() {
        }

        static int run(PrintStream console, AnthropicSettings settings, CancellationToken token) {
            console.println("Verbindungstest (GET /v1/models/" + settings.model() + ", kostenlos) …");
            try (AnthropicTextProvider provider = new AnthropicTextProvider(settings)) {
                AnthropicTextProvider.ConnectionCheck check = provider.testConnection(token);
                console.println(String.format(Locale.ROOT, "Verbindung OK: Modell %s (%s) erreichbar, %.1f s.",
                        check.modelId(), check.displayName(), check.seconds()));
                return Main.OK;
            } catch (CancelledException e) {
                console.println("Abgebrochen.");
                return Main.CANCELLED;
            } catch (AiException e) {
                console.println("Verbindungstest fehlgeschlagen: " + e.getMessage());
                return Main.AI_ERROR;
            }
        }
    }
}
