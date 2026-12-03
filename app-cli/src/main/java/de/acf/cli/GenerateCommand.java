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
import de.acf.persistence.Database;
import de.acf.persistence.PersistenceException;
import de.acf.persistence.ProjectRepository;
import de.acf.persistence.RunKind;
import de.acf.persistence.StoryRepository;
import de.acf.persistence.StorySource;
import de.acf.persistence.TopicCheck;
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
import java.util.List;
import java.util.Locale;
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

        LengthTarget target;
        VideoPipeline.Settings settings;
        try {
            target = LengthTarget.of(seconds);
            new StoryGenerator.Request(topic, genre, target);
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

        try (Database db = databaseOptions.open(context)) {
            return key.isEmpty() ? renderSample(db, tools, target, settings, token)
                    : generate(db, key.get(), tools, target, settings, token);
        } catch (PersistenceException e) {
            console.println("FEHLER in der Verlaufsdatenbank: " + e.getMessage());
            return Main.RUNTIME_ERROR;
        } catch (IllegalArgumentException e) {
            console.println("FEHLER: " + e.getMessage());
            return Main.INPUT_ERROR;
        }
    }

    /** Ohne Schlüssel: Beispielgeschichte rendern, Lauf als „Video aus Thema“ mit Story-Quelle „Beispiel“. */
    private int renderSample(Database db, ToolPaths tools, LengthTarget target, VideoPipeline.Settings settings,
                             CancellationToken token) {
        PrintStream console = context.console();
        Renderer.printTools(console, tools);
        RunRecorder recorder = RunRecorder.start(db, project, RunKind.TOPIC, topic.strip(), genre,
                target.seconds(), null, output);
        long storyId;
        try {
            recorder.step("Beispielgeschichte laden (kein API-Schlüssel)");
            storyId = recorder.saveStory(StorySource.SAMPLE, null, VideoPipeline.checkStory(SAMPLE_STORY), null);
        } catch (AcfException e) {
            console.println("FEHLER: " + e.getMessage());
            recorder.fail(Main.INPUT_ERROR, e.getMessage(), console);
            return Main.INPUT_ERROR;
        }
        Renderer.Outcome outcome = Renderer.render(console, tools, SAMPLE_STORY, output, settings,
                recorder.track(new ConsoleProgress(console)), token);
        recorder.finish(outcome, storyId, settings.label(), console);
        return outcome.code();
    }

    private int generate(Database db, ApiKeys.Found key, ToolPaths tools, LengthTarget target,
                         VideoPipeline.Settings settings, CancellationToken token) {
        PrintStream console = context.console();
        PriceTable priceTable;
        AnthropicSettings anthropicSettings;
        try {
            priceTable = PriceTable.read(prices);
            anthropicSettings = anthropic.settings(key.key(), effort);
        } catch (AcfException | IllegalArgumentException e) {
            console.println("FEHLER: " + e.getMessage());
            return Main.INPUT_ERROR;
        }

        TopicCheck topics = new TopicCheck(new StoryRepository(db));
        List<TopicCheck.Match> matches = topics.similar(topic, threshold);
        if (!matches.isEmpty()) {
            printDuplicates(console, matches);
            if (!force) {
                console.println("Es wurde nichts erzeugt und nichts an Claude gesendet. Anderes Thema wählen oder "
                        + "mit --trotzdem bewusst erneut erzeugen (Schwellwert ändern: --aehnlichkeit).");
                return Main.INPUT_ERROR;
            }
            console.println("--trotzdem gesetzt: Das Thema wird erneut umgesetzt.");
            console.println();
        }
        List<String> avoid = history == 0 ? List.of() : topics.recentTopics(history);
        StoryGenerator.Request request = new StoryGenerator.Request(topic, genre, target, avoid);

        console.println("KI-Anbieter: Anthropic Claude, Modell " + anthropicSettings.model() + ", Aufwand " + effort);
        console.println("Schlüssel:   " + ApiKeys.mask(key.key()) + " (aus " + key.location() + ")");
        console.println("Thema:       " + topic.strip());
        console.println("Genre:       " + genre + ", Ziellänge " + target.describe());
        console.println("Verlauf:     " + (avoid.isEmpty() ? "keine früheren Themen"
                : avoid.size() + " frühere(s) Thema/Themen als „nicht wiederholen“ im Prompt"));
        if (priceTable.price(AnthropicTextProvider.PROVIDER, anthropicSettings.model()).isEmpty()) {
            console.println("Hinweis: Für dieses Modell steht kein Preis in " + prices + " – Kosten werden als "
                    + "unbekannt ausgewiesen.");
        }
        Renderer.printTools(console, tools);

        RunRecorder recorder = RunRecorder.start(db, project, RunKind.TOPIC, topic.strip(), genre, target.seconds(),
                null, output);
        CostLedger ledger = new CostLedger(priceTable, entry -> recorder.saveApiCall(entry, priceTable.currency()));
        Path storyFile = output.resolve("story.json");
        long storyId;
        try (AnthropicTextProvider provider = new AnthropicTextProvider(anthropicSettings)) {
            createDirectories(output);
            VideoPipeline pipeline = new VideoPipeline(tools);
            StoryGenerator generator = new StoryGenerator(provider, ledger, StoryCatalogs.available(),
                    VideoPipeline::renderErrors);
            StoryGenerator.Result result = generator.generate(request,
                    (story, t) -> pipeline.measureSpeech(story, output, new SpeechProgress(console), t),
                    new StepPrinter(console, recorder), token);
            Files.writeString(storyFile, StoryJson.toJson(result.story()) + "\n", StandardCharsets.UTF_8);
            storyId = recorder.saveStory(StorySource.AI, topic, result.story(), result.measuredSeconds());
            console.println();
            console.println("Story gespeichert: " + storyFile);
            console.println(String.format(Locale.ROOT, "Gemessene Länge: %.1f s (%s, %d Korrekturrunde(n))",
                    result.measuredSeconds(), result.withinTolerance() ? "in der Toleranz" : "außerhalb der Toleranz",
                    result.versions().size() - 1));
        } catch (CancelledException e) {
            console.println();
            console.println("Abgebrochen.");
            return stop(recorder, ledger, Main.CANCELLED, "Abgebrochen");
        } catch (AiException e) {
            console.println();
            console.println("FEHLER bei der Story-Erzeugung: " + e.getMessage());
            LOG.warn("Story-Erzeugung fehlgeschlagen: {}", e.kind());
            return stop(recorder, ledger, Main.AI_ERROR, "Story-Erzeugung: " + e.getMessage());
        } catch (AcfException e) {
            console.println();
            console.println("FEHLER: " + e.getMessage());
            LOG.error("Story-Erzeugung fehlgeschlagen", e);
            return stop(recorder, ledger, Main.RUNTIME_ERROR, e.getMessage());
        } catch (IOException e) {
            console.println("FEHLER: Story konnte nicht gespeichert werden: " + e.getMessage());
            return stop(recorder, ledger, Main.RUNTIME_ERROR, "Story konnte nicht gespeichert werden: "
                    + e.getMessage());
        }
        writeCosts(console, ledger);
        console.println();
        console.println("Rendere das Video …");
        String detail = "Skript erzeugt mit Anthropic Claude (" + anthropicSettings.model() + ") aus dem Thema \""
                + shorten(topic.strip()) + "\"; Sprachausgabe offline mit Piper.";
        Renderer.Outcome outcome = Renderer.render(console, tools, storyFile, output,
                settings.withLabel(AI_LABEL, detail), recorder.track(new ConsoleProgress(console)), token);
        recorder.finish(outcome, storyId, AI_LABEL, console);
        return outcome.code();
    }

    private int stop(RunRecorder recorder, CostLedger ledger, int code, String error) {
        writeCosts(context.console(), ledger);
        recorder.fail(code, error, context.console());
        return code;
    }

    private void printDuplicates(PrintStream console, List<TopicCheck.Match> matches) {
        console.println("ÄHNLICHES THEMA: Zu diesem Thema gibt es schon " + matches.size() + " Story/Storys:");
        for (TopicCheck.Match match : matches.subList(0, Math.min(5, matches.size()))) {
            console.println(String.format(Locale.ROOT, "  - \"%s\" (%s, Story %d vom %s)", match.topic(),
                    match.exact() ? "gleiches Thema" : String.format(Locale.ROOT, "Ähnlichkeit %.0f %%",
                            match.similarity() * 100), match.storyId(), Formats.dateTime(match.createdAt())));
        }
        if (matches.size() > 5) {
            console.println("  … und " + (matches.size() - 5) + " weitere");
        }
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
        private final RunRecorder recorder;
        private int step;

        StepPrinter(PrintStream out, RunRecorder recorder) {
            this.out = out;
            this.recorder = recorder;
        }

        @Override
        public void step(String label) {
            out.println("[KI " + (++step) + "] " + label);
            recorder.step(label);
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
