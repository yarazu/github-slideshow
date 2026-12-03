package de.acf.cli;

import de.acf.ai.AiException;
import de.acf.ai.anthropic.AnthropicSettings;
import de.acf.ai.anthropic.AnthropicTextProvider;
import de.acf.ai.cost.CostLedger;
import de.acf.ai.cost.PriceTable;
import de.acf.ai.key.ApiKeys;
import de.acf.ai.story.LengthTarget;
import de.acf.ai.story.StoryGenerator;
import de.acf.audio.ToolPaths;
import de.acf.core.AcfException;
import de.acf.core.json.StoryJson;
import de.acf.core.task.CancellationToken;
import de.acf.core.task.CancelledException;
import de.acf.render.VideoPipeline;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Callable;

/**
 * {@code acf generieren}: Claude schreibt aus Thema, Genre und Ziellänge eine Story im
 * JSON-Format; die Länge wird nach der Sprachausgabe gemessen und bei Bedarf korrigiert;
 * danach rendert die Pipeline aus Meilenstein 1 das Video. Ohne Schlüssel wird die lokale
 * Beispielgeschichte verwendet (klar gekennzeichnet).
 */
@Command(name = "generieren", mixinStandardHelpOptions = true, sortOptions = false,
        description = {"Erzeugt mit Claude (Anthropic) aus einem Thema eine Story und rendert daraus ein Video.",
                "Ohne API-Schlüssel: Fallback auf die lokale Beispielgeschichte (lokaler Test ohne KI-Anbieter)."})
final class GenerateCommand implements Callable<Integer> {

    static final Path SAMPLE_STORY = Path.of("samples", "story-zukunft.json");
    static final String AI_LABEL = "Skript: KI (Claude) – Stimme: Piper offline";

    private static final Logger LOG = LoggerFactory.getLogger(GenerateCommand.class);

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

    @Mixin
    AnthropicOptions anthropic;

    @Mixin
    ToolOptions toolOptions;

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

        StoryGenerator.Request request;
        VideoPipeline.Settings settings;
        try {
            request = new StoryGenerator.Request(topic, genre, LengthTarget.of(seconds));
            if (!java.util.List.of("low", "medium", "high", "xhigh", "max").contains(effort)) {
                throw new IllegalArgumentException("--aufwand muss low, medium, high, xhigh oder max sein.");
            }
            settings = toolOptions.settings();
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
        if (key.isEmpty()) {
            Renderer.printTools(console, tools);
            return Renderer.render(console, tools, SAMPLE_STORY, output, settings, token);
        }

        PriceTable priceTable;
        try {
            priceTable = PriceTable.read(prices);
        } catch (AcfException e) {
            console.println("FEHLER: " + e.getMessage());
            return Main.INPUT_ERROR;
        }
        AnthropicSettings anthropicSettings;
        try {
            anthropicSettings = anthropic.settings(key.get().key(), effort);
        } catch (IllegalArgumentException e) {
            console.println("FEHLER: " + e.getMessage());
            return Main.INPUT_ERROR;
        }
        console.println("KI-Anbieter: Anthropic Claude, Modell " + anthropicSettings.model() + ", Aufwand " + effort);
        console.println("Schlüssel:   " + ApiKeys.mask(key.get().key()) + " (aus " + key.get().location() + ")");
        console.println("Thema:       " + topic.strip());
        console.println("Genre:       " + genre + ", Ziellänge " + request.target().describe());
        if (priceTable.price(AnthropicTextProvider.PROVIDER, anthropicSettings.model()).isEmpty()) {
            console.println("Hinweis: Für dieses Modell steht kein Preis in " + prices + " – Kosten werden als "
                    + "unbekannt ausgewiesen.");
        }
        Renderer.printTools(console, tools);

        CostLedger ledger = new CostLedger(priceTable);
        createDirectories(output);
        Path storyFile = output.resolve("story.json");
        try (AnthropicTextProvider provider = new AnthropicTextProvider(anthropicSettings)) {
            VideoPipeline pipeline = new VideoPipeline(tools);
            StoryGenerator generator = new StoryGenerator(provider, ledger, StoryCatalogs.available(),
                    VideoPipeline::renderErrors);
            StoryGenerator.Result result = generator.generate(request,
                    (story, t) -> pipeline.measureSpeech(story, output, new SpeechProgress(console), t),
                    new StepPrinter(console), token);
            Files.writeString(storyFile, StoryJson.toJson(result.story()) + "\n", StandardCharsets.UTF_8);
            console.println();
            console.println("Story gespeichert: " + storyFile);
            console.println(String.format(Locale.ROOT, "Gemessene Länge: %.1f s (%s, %d Korrekturrunde(n))",
                    result.measuredSeconds(), result.withinTolerance() ? "in der Toleranz" : "außerhalb der Toleranz",
                    result.versions().size() - 1));
        } catch (CancelledException e) {
            console.println();
            console.println("Abgebrochen.");
            writeCosts(console, ledger);
            return Main.CANCELLED;
        } catch (AiException e) {
            console.println();
            console.println("FEHLER bei der Story-Erzeugung: " + e.getMessage());
            LOG.warn("Story-Erzeugung fehlgeschlagen: {}", e.kind());
            writeCosts(console, ledger);
            return Main.AI_ERROR;
        } catch (AcfException e) {
            console.println();
            console.println("FEHLER: " + e.getMessage());
            LOG.error("Story-Erzeugung fehlgeschlagen", e);
            writeCosts(console, ledger);
            return Main.RUNTIME_ERROR;
        } catch (IOException e) {
            console.println("FEHLER: Story konnte nicht gespeichert werden: " + e.getMessage());
            writeCosts(console, ledger);
            return Main.RUNTIME_ERROR;
        }
        writeCosts(console, ledger);
        console.println();
        console.println("Rendere das Video …");
        String detail = "Skript erzeugt mit Anthropic Claude (" + anthropicSettings.model() + ") aus dem Thema \""
                + shorten(topic.strip()) + "\"; Sprachausgabe offline mit Piper.";
        return Renderer.render(console, tools, storyFile, output, settings.withLabel(AI_LABEL, detail), token);
    }

    private void printFallbackNotice(PrintStream console) {
        console.println("HINWEIS: Kein Anthropic-API-Schlüssel gefunden (weder in "
                + context.keyStore().description() + " noch in " + ApiKeys.ANTHROPIC_ENV + ").");
        console.println("Fallback: Es wird die lokale Beispielgeschichte " + SAMPLE_STORY + " verwendet – das Thema \""
                + shorten(topic.strip()) + "\" wird NICHT umgesetzt.");
        console.println("Ergebnis: " + VideoPipeline.OFFLINE_NOTE + ".");
        console.println();
        KeyCommand.printHowToGetKey(console);
        console.println();
    }

    private void writeCosts(PrintStream console, CostLedger ledger) {
        if (ledger.entries().isEmpty()) {
            return;
        }
        console.println();
        console.print(ledger.toText());
        try {
            createDirectories(output);
            ledger.writeJson(output.resolve("ki-kosten.json"));
            Files.writeString(output.resolve("ki-kosten.txt"), ledger.toText(), StandardCharsets.UTF_8);
            console.println("  Aufstellung: " + output.resolve("ki-kosten.json"));
        } catch (IOException | RuntimeException e) {
            console.println("  (Kostenaufstellung konnte nicht gespeichert werden: " + e.getMessage() + ")");
        }
    }

    private static void createDirectories(Path dir) {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new AcfException("Ordner kann nicht angelegt werden: " + dir);
        }
    }

    private static String shorten(String text) {
        return text.length() > 80 ? text.substring(0, 80) + "…" : text;
    }

    /** Zeigt die Schritte der Story-Erzeugung. */
    private static final class StepPrinter implements StoryGenerator.Listener {

        private final PrintStream out;
        private int step;

        StepPrinter(PrintStream out) {
            this.out = out;
        }

        @Override
        public void step(String label) {
            out.println("[KI " + (++step) + "] " + label);
        }

        @Override
        public void info(String message) {
            out.println("      " + message);
        }
    }

    /** Knappe Fortschrittsanzeige der Sprachausgabe beim Messen. */
    private static final class SpeechProgress implements VideoPipeline.Listener {

        private final PrintStream out;
        private int lastQuarter = -1;

        SpeechProgress(PrintStream out) {
            this.out = out;
        }

        @Override
        public void progress(VideoPipeline.Step step, int done, int total) {
            if (total <= 1) {
                return;
            }
            int quarter = done * 4 / total;
            if (quarter != lastQuarter) {
                lastQuarter = quarter;
                out.println(String.format(Locale.ROOT, "      Sprachausgabe %3d %% (%d/%d Zeilen)",
                        done * 100 / total, done, total));
            }
        }

        @Override
        public void info(String message) {
            out.println("      " + message);
        }
    }
}
