package de.acf.cli;

import de.acf.ai.anthropic.AnthropicSettings;
import de.acf.ai.anthropic.AnthropicTextProvider;
import de.acf.ai.cost.PriceTable;
import de.acf.ai.key.ApiKeys;
import de.acf.ai.story.LengthTarget;
import de.acf.audio.ToolPaths;
import de.acf.core.AcfException;
import de.acf.core.task.CancellationToken;
import de.acf.persistence.Database;
import de.acf.persistence.PersistenceException;
import de.acf.persistence.ProjectRepository;
import de.acf.persistence.TopicCheck;
import de.acf.render.VideoPipeline;
import de.acf.render.workflow.VideoWorkflow;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;

/**
 * {@code acf generieren}: Claude schreibt aus Thema, Genre und Ziellänge eine Story im
 * JSON-Format; die Länge wird nach der Sprachausgabe gemessen und bei Bedarf korrigiert;
 * danach rendert die Pipeline aus Meilenstein 1 das Video. Ohne Schlüssel wird die lokale
 * Beispielgeschichte verwendet (klar gekennzeichnet).
 * <p>
 * Vor dem ersten Aufruf an Claude wird das Thema mit dem Verlauf verglichen (lokal, ohne KI);
 * die letzten Themen gehen als „nicht wiederholen“ in den Prompt. Jeder Schritt, jeder
 * KI-Aufruf, die Story und das Video werden in der Verlaufsdatenbank gespeichert.
 */
@Command(name = "generieren", mixinStandardHelpOptions = true, sortOptions = false,
        description = {"Erzeugt mit Claude (Anthropic) aus einem Thema eine Story und rendert daraus ein Video.",
                "Ohne API-Schlüssel: Fallback auf die lokale Beispielgeschichte (lokaler Test ohne KI-Anbieter)."})
final class GenerateCommand implements Callable<Integer> {

    @Option(names = {"-t", "--thema"}, required = true, paramLabel = "TEXT",
            description = "Freies Thema, z. B. \"Ein Roboter lernt Kochen\"")
    String topic;

    @Option(names = {"-g", "--genre"}, paramLabel = "NAME", defaultValue = "comedy",
            description = "Genre, z. B. comedy, abenteuer, mystery, science-fiction (Standard: ${DEFAULT-VALUE})")
    String genre;

    @Option(names = {"-l", "--laenge"}, paramLabel = "SEKUNDEN", defaultValue = "90",
            description = "Ziellänge in Sekunden, " + LengthTarget.MIN_SECONDS + "–" + LengthTarget.MAX_SECONDS
                    + ", Toleranz ±15 % (Standard: ${DEFAULT-VALUE})")
    int seconds;

    @Parameters(index = "0", paramLabel = "AUSGABE", defaultValue = "out", arity = "0..1",
            description = "Ausgabeordner (Standard: ${DEFAULT-VALUE})")
    Path output;

    @Option(names = "--preise", paramLabel = "DATEI", defaultValue = "config/preise.json",
            description = "Preistabelle für die Kostenberechnung (Standard: ${DEFAULT-VALUE})")
    Path prices;

    @Option(names = "--aufwand", paramLabel = "STUFE", defaultValue = AnthropicSettings.DEFAULT_EFFORT,
            description = "Aufwand des Modells: low, medium, high, xhigh, max (Standard: ${DEFAULT-VALUE})")
    String effort;

    @Option(names = "--projekt", paramLabel = "NAME", defaultValue = ProjectRepository.DEFAULT,
            description = "Projekt, unter dem der Lauf gespeichert wird (Standard: ${DEFAULT-VALUE})")
    String project;

    @Option(names = "--aehnlichkeit", paramLabel = "WERT", defaultValue = "" + TopicCheck.DEFAULT_THRESHOLD,
            description = "Ab dieser Ähnlichkeit (0–1, Trigramme) gilt ein Thema als schon umgesetzt "
                    + "(Standard: ${DEFAULT-VALUE})")
    double threshold;

    @Option(names = "--trotzdem", description = "Auch bei schon umgesetztem oder sehr ähnlichem Thema erzeugen")
    boolean force;

    @Option(names = "--verlauf", paramLabel = "ANZAHL", defaultValue = "20",
            description = "So viele frühere Themen bekommt Claude als „nicht wiederholen“ mit, 0 = keine "
                    + "(Standard: ${DEFAULT-VALUE})")
    int history;

    @Mixin
    AnthropicOptions anthropic;

    @Mixin
    ToolOptions toolOptions;

    @Mixin
    DatabaseOptions databaseOptions;

    private final CliContext context;

    GenerateCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        return Cancellation.run(this::execute);
    }

    private int execute(CancellationToken token) {
        PrintStream console = context.console();
        console.println("AI Content Factory Pro – Video aus Thema");
        console.println();

        VideoPipeline.Settings settings;
        try {
            if (!List.of("low", "medium", "high", "xhigh", "max").contains(effort)) {
                throw new IllegalArgumentException("--aufwand muss low, medium, high, xhigh oder max sein.");
            }
            if (!(threshold > 0 && threshold <= 1)) {
                throw new IllegalArgumentException("--aehnlichkeit muss größer als 0 und höchstens 1 sein.");
            }
            if (history < 0) {
                throw new IllegalArgumentException("--verlauf darf nicht negativ sein.");
            }
            settings = toolOptions.settings();
            request(VideoWorkflow.Source.AI, settings).validate();
        } catch (IllegalArgumentException e) {
            console.println("FEHLER: " + e.getMessage());
            return Main.INPUT_ERROR;
        }

        Optional<ApiKeys.Found> key;
        try {
            key = context.apiKeys().anthropic();
        } catch (AcfException e) {
            console.println("FEHLER beim Lesen der Schlüsselablage: " + e.getMessage());
            return Main.RUNTIME_ERROR;
        }
        if (key.isEmpty()) {
            printFallbackNotice(console);
        }
        ToolPaths tools;
        try {
            tools = toolOptions.tools();
        } catch (AcfException e) {
            console.println("FEHLER: " + e.getMessage());
            return Main.INPUT_ERROR;
        }

        VideoWorkflow.AiConfig ai = null;
        if (key.isPresent()) {
            try {
                ai = new VideoWorkflow.AiConfig(anthropic.settings(key.get().key(), effort), PriceTable.read(prices));
            } catch (AcfException | IllegalArgumentException e) {
                console.println("FEHLER: " + e.getMessage());
                return Main.INPUT_ERROR;
            }
            console.println("KI-Anbieter: Anthropic Claude, Modell " + ai.settings().model() + ", Aufwand " + effort);
            console.println("Schlüssel:   " + ApiKeys.mask(key.get().key()) + " (aus " + key.get().location() + ")");
            console.println("Thema:       " + topic.strip());
            console.println("Genre:       " + genre + ", Ziellänge " + LengthTarget.of(seconds).describe());
            if (ai.prices().price(AnthropicTextProvider.PROVIDER, ai.settings().model()).isEmpty()) {
                console.println("Hinweis: Für dieses Modell steht kein Preis in " + prices + " – Kosten werden als "
                        + "unbekannt ausgewiesen.");
            }
        }
        Renderer.printTools(console, tools);

        VideoWorkflow.Source source = key.isPresent() ? VideoWorkflow.Source.AI : VideoWorkflow.Source.SAMPLE;
        try (Database db = databaseOptions.open(context)) {
            VideoWorkflow.Result result = new VideoWorkflow(db, tools, Clock.systemUTC())
                    .run(request(source, settings), ai, new ConsoleWorkflowListener(console), token);
            return Renderer.report(console, result, db);
        } catch (PersistenceException e) {
            console.println("FEHLER in der Verlaufsdatenbank: " + e.getMessage());
            return Main.RUNTIME_ERROR;
        }
    }

    private VideoWorkflow.Request request(VideoWorkflow.Source source, VideoPipeline.Settings settings) {
        return new VideoWorkflow.Request(source, project, topic, genre, seconds, null, output, settings, threshold,
                force, history);
    }

    private void printFallbackNotice(PrintStream console) {
        console.println("HINWEIS: Kein Anthropic-API-Schlüssel gefunden (weder in "
                + context.keyStore().description() + " noch in " + ApiKeys.ANTHROPIC_ENV + ").");
        console.println("Fallback: Es wird die lokale Beispielgeschichte " + VideoWorkflow.SAMPLE_STORY + " verwendet – das Thema \""
                + shorten(topic.strip()) + "\" wird NICHT umgesetzt.");
        console.println("Ergebnis: " + VideoPipeline.OFFLINE_NOTE + ".");
        console.println();
        KeyCommand.printHowToGetKey(console);
        console.println();
    }

    private static String shorten(String text) {
        return text.length() > 80 ? text.substring(0, 80) + "…" : text;
    }
}
