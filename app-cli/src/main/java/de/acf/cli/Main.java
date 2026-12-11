package de.acf.cli;

import de.acf.ai.key.WindowsCredentialStore;
import de.acf.audio.ToolPaths;
import de.acf.core.AcfException;
import de.acf.core.json.JsonFormatException;
import de.acf.core.story.StoryValidationException;
import de.acf.core.task.CancellationToken;
import de.acf.persistence.CharacterPresetRepository;
import de.acf.persistence.Database;
import de.acf.persistence.PersistenceException;
import de.acf.persistence.ProjectRepository;
import de.acf.persistence.TopicCheck;
import de.acf.render.VideoPipeline;
import de.acf.render.workflow.VideoWorkflow;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Parameters;

import java.io.PrintStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.util.concurrent.Callable;

/**
 * Kommandozeile {@code acf}:
 * <ul>
 *   <li>{@code acf STORY [AUSGABE]} – Video aus einer Story-Datei (lokaler Test ohne KI-Anbieter)</li>
 *   <li>{@code acf generieren --thema …} – Story mit Claude erzeugen und Video rendern</li>
 *   <li>{@code acf schluessel setzen|pruefen|loeschen} – Anthropic-Schlüssel verwalten</li>
 *   <li>{@code acf videos liste|loeschen}, {@code acf laeufe liste|zeigen} – gespeicherter Verlauf</li>
 * </ul>
 */
@Command(name = "acf", mixinStandardHelpOptions = true, sortOptions = false,
        version = "AI Content Factory Pro 0.3.0 (Meilenstein 3)",
        description = {"Erzeugt aus einer Story-Datei (JSON) ein animiertes Cartoon-Video "
                + "(MP4, 1080x1920, 30 fps, H.264 + AAC) mit Untertiteln.",
                "Ohne Befehl: komplett offline, Sprachausgabe mit Piper, kein KI-Anbieter, kein API-Schlüssel.",
                "Mit 'generieren' schreibt Claude die Story aus einem Thema (API-Schlüssel nötig).",
                "Jeder Lauf wird mit allen Schritten in der Verlaufsdatenbank gespeichert (siehe 'laeufe', 'videos')."},
        commandListHeading = "%nBefehle:%n",
        exitCodeListHeading = "%nRückgabewerte:%n",
        exitCodeList = {"0:Video erzeugt, QA-Prüfung bestanden",
                "1:Video erzeugt, QA-Prüfung fehlgeschlagen (siehe qa-report.txt)",
                "2:Eingabe- oder Einrichtungsfehler (Story ungültig, Programme fehlen)",
                "3:Fehler während der Erzeugung",
                "4:Fehler beim KI-Anbieter (Schlüssel, Verbindung, ungültige Antwort)",
                "130:abgebrochen"})
public final class Main implements Callable<Integer> {

    static final int OK = 0;
    static final int QA_FAILED = 1;
    static final int INPUT_ERROR = 2;
    static final int RUNTIME_ERROR = 3;
    static final int AI_ERROR = 4;
    static final int CANCELLED = 130;

    @Parameters(index = "0", paramLabel = "STORY", arity = "0..1",
            description = "Story-Datei (JSON), z. B. samples/story-zukunft.json")
    Path story;

    @Parameters(index = "1", paramLabel = "AUSGABE", defaultValue = "out", arity = "0..1",
            description = "Ausgabeordner (Standard: ${DEFAULT-VALUE})")
    Path output;

    @CommandLine.Option(names = "--projekt", paramLabel = "NAME", defaultValue = ProjectRepository.DEFAULT,
            description = "Projekt, unter dem der Lauf gespeichert wird (Standard: ${DEFAULT-VALUE})")
    String project;

    @Mixin
    ToolOptions toolOptions;

    @Mixin
    DatabaseOptions databaseOptions;

    @CommandLine.Spec
    CommandLine.Model.CommandSpec spec;

    private final CliContext context;

    Main(CliContext context) {
        this.context = context;
    }

    /** Baut die Kommandozeile mit allen Befehlen. */
    static CommandLine commandLine(CliContext context) {
        CommandLine commandLine = new CommandLine(new Main(context));
        commandLine.addSubcommand("generieren", new GenerateCommand(context));
        commandLine.addSubcommand("schluessel", KeyCommand.commandLine(context));
        commandLine.addSubcommand("videos", VideosCommand.commandLine(context));
        commandLine.addSubcommand("laeufe", RunsCommand.commandLine(context));
        commandLine.addSubcommand("figuren", FiguresCommand.commandLine(context));
        commandLine.setOut(new PrintWriter(context.console(), true));
        commandLine.setErr(new PrintWriter(context.console(), true));
        return commandLine;
    }

    public static void main(String[] args) {
        PrintStream console = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        CliContext context = new CliContext(console, new WindowsCredentialStore(), System.getenv(),
                CliContext.systemInput());
        System.exit(commandLine(context).execute(args));
    }

    @Override
    public Integer call() {
        if (story == null) {
            spec.commandLine().usage(context.console());
            return INPUT_ERROR;
        }
        return Cancellation.run(this::execute);
    }

    private int execute(CancellationToken token) {
        PrintStream console = context.console();
        console.println("AI Content Factory Pro – Video aus Story-Datei");
        console.println(VideoPipeline.OFFLINE_NOTE + " (Sprachausgabe offline mit Piper)");
        console.println();
        try (Database db = databaseOptions.open(context)) {
            try {
                VideoPipeline.checkStory(story, new CharacterPresetRepository(db).library());
            } catch (StoryValidationException | JsonFormatException e) {
                console.println("FEHLER in der Story-Datei: " + e.getMessage());
                return INPUT_ERROR;
            }
            ToolPaths tools;
            VideoPipeline.Settings settings;
            try {
                settings = toolOptions.settings();
                tools = toolOptions.tools();
            } catch (AcfException | IllegalArgumentException e) {
                console.println("FEHLER: " + e.getMessage());
                return INPUT_ERROR;
            }
            Renderer.printTools(console, tools);
            VideoWorkflow.Request request = new VideoWorkflow.Request(VideoWorkflow.Source.FILE, project, null, null,
                    null, story, output, settings, TopicCheck.DEFAULT_THRESHOLD, false, 0);
            VideoWorkflow.Result result = new VideoWorkflow(db, tools, Clock.systemUTC()).run(request, null,
                    new ConsoleWorkflowListener(console), token);
            return Renderer.report(console, result, db);
        } catch (PersistenceException e) {
            console.println("FEHLER in der Verlaufsdatenbank: " + e.getMessage());
            return RUNTIME_ERROR;
        }
    }
}
