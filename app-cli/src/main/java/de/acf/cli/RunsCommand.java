package de.acf.cli;

import de.acf.persistence.ApiCallRepository;
import de.acf.persistence.Database;
import de.acf.persistence.PersistenceException;
import de.acf.persistence.RunRepository;
import de.acf.persistence.StoryRepository;
import de.acf.persistence.VideoRepository;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.PrintStream;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

/** {@code acf laeufe liste|zeigen}: gespeicherte Läufe mit allen Schritten anzeigen. */
@Command(name = "laeufe", mixinStandardHelpOptions = true, sortOptions = false,
        description = "Zeigt die gespeicherten Läufe (Workflow-Durchläufe) mit Schritten, Story, KI-Aufrufen und Video.",
        commandListHeading = "%nBefehle:%n")
final class RunsCommand implements Callable<Integer> {

    private final CliContext context;

    @CommandLine.Spec
    CommandLine.Model.CommandSpec spec;

    private RunsCommand(CliContext context) {
        this.context = context;
    }

    static CommandLine commandLine(CliContext context) {
        CommandLine commandLine = new CommandLine(new RunsCommand(context));
        commandLine.addSubcommand("liste", new ListRuns(context));
        commandLine.addSubcommand("zeigen", new ShowRun(context));
        return commandLine;
    }

    @Override
    public Integer call() {
        spec.commandLine().usage(context.console());
        return Main.INPUT_ERROR;
    }

    // ------------------------------------------------------------------ liste

    @Command(name = "liste", mixinStandardHelpOptions = true, sortOptions = false,
            description = "Listet die Läufe, die neuesten zuerst.")
    static final class ListRuns implements Callable<Integer> {

        private final CliContext context;

        @Option(names = "--anzahl", paramLabel = "ANZAHL", defaultValue = "20",
                description = "Höchstens so viele Läufe (Standard: ${DEFAULT-VALUE})")
        int limit;

        @Mixin
        DatabaseOptions databaseOptions;

        ListRuns(CliContext context) {
            this.context = context;
        }

        @Override
        public Integer call() {
            PrintStream console = context.console();
            if (limit < 1) {
                console.println("FEHLER: --anzahl muss mindestens 1 sein.");
                return Main.INPUT_ERROR;
            }
            try (Database db = databaseOptions.open(context)) {
                List<RunRepository.RunRecord> runs = new RunRepository(db).list(limit);
                if (runs.isEmpty()) {
                    console.println("Noch keine Läufe gespeichert (" + db.file() + ").");
                    return Main.OK;
                }
                console.println(String.format(Locale.ROOT, "%5s  %-19s  %-12s  %-22s  %-34s  %10s  %s", "ID",
                        "Gestartet", "Projekt", "Art", "Thema / Story-Datei", "Dauer", "Status"));
                for (RunRepository.RunRecord run : runs) {
                    String what = run.topic() != null ? run.topic()
                            : run.inputFile() != null ? run.inputFile().getFileName().toString() : "";
                    console.println(String.format(Locale.ROOT, "%5d  %-19s  %-12s  %-22s  %-34s  %10s  %s", run.id(),
                            Formats.dateTime(run.startedAt()), Formats.shorten(run.project(), 12), run.kind().label(),
                            Formats.shorten(what, 34), Formats.duration(run.durationMs()),
                            Formats.status(run.status())));
                }
                console.println();
                console.println(runs.size() + " Lauf/Läufe aus " + db.file() + ". Details: acf laeufe zeigen ID");
                return Main.OK;
            } catch (PersistenceException e) {
                console.println("FEHLER in der Verlaufsdatenbank: " + e.getMessage());
                return Main.RUNTIME_ERROR;
            }
        }
    }

    // ------------------------------------------------------------------ zeigen

    @Command(name = "zeigen", mixinStandardHelpOptions = true, sortOptions = false,
            description = "Zeigt einen Lauf mit allen Schritten, der Story, den KI-Aufrufen und dem Video.")
    static final class ShowRun implements Callable<Integer> {

        private final CliContext context;

        @Parameters(index = "0", paramLabel = "ID", description = "ID des Laufs (siehe 'acf laeufe liste')")
        long id;

        @Mixin
        DatabaseOptions databaseOptions;

        ShowRun(CliContext context) {
            this.context = context;
        }

        @Override
        public Integer call() {
            PrintStream console = context.console();
            try (Database db = databaseOptions.open(context)) {
                RunRepository runs = new RunRepository(db);
                Optional<RunRepository.RunRecord> found = runs.find(id);
                if (found.isEmpty()) {
                    console.println("FEHLER: Einen Lauf mit der ID " + id + " gibt es nicht (siehe 'acf laeufe liste').");
                    return Main.INPUT_ERROR;
                }
                RunRepository.RunRecord run = found.get();
                printRun(console, run);
                printSteps(console, runs.steps(id));
                printStories(console, new StoryRepository(db), id);
                printApiCalls(console, new ApiCallRepository(db).forRun(id));
                printVideos(console, new VideoRepository(db).forRun(id));
                return Main.OK;
            } catch (PersistenceException e) {
                console.println("FEHLER in der Verlaufsdatenbank: " + e.getMessage());
                return Main.RUNTIME_ERROR;
            }
        }

        private static void printRun(PrintStream console, RunRepository.RunRecord run) {
            console.println("Lauf " + run.id() + " – " + run.kind().label());
            console.println("  Projekt:     " + run.project());
            console.println("  Status:      " + Formats.status(run.status()));
            if (run.error() != null) {
                console.println("  Fehler:      " + run.error());
            }
            console.println("  Gestartet:   " + Formats.dateTime(run.startedAt()));
            console.println("  Beendet:     " + Formats.dateTime(run.finishedAt()));
            console.println("  Dauer:       " + Formats.duration(run.durationMs()));
            if (run.topic() != null) {
                console.println("  Thema:       " + run.topic());
            }
            if (run.genre() != null || run.targetSeconds() != null) {
                console.println("  Genre:       " + (run.genre() != null ? run.genre() : "–")
                        + (run.targetSeconds() != null ? ", Ziellänge " + run.targetSeconds() + " s" : ""));
            }
            if (run.inputFile() != null) {
                console.println("  Story-Datei: " + run.inputFile());
            }
            console.println("  Ausgabe:     " + run.outputDir());
        }

        private static void printSteps(PrintStream console, List<RunRepository.StepRecord> steps) {
            console.println();
            console.println("Schritte:");
            if (steps.isEmpty()) {
                console.println("  (keine)");
            }
            for (RunRepository.StepRecord step : steps) {
                console.println(String.format(Locale.ROOT, "  %2d. %-52s %-26s %10s%s", step.position(),
                        Formats.shorten(step.name(), 52), Formats.status(step.status()),
                        Formats.duration(step.durationMs()), step.error() != null ? "  – " + step.error() : ""));
            }
        }

        private static void printStories(PrintStream console, StoryRepository stories, long runId) {
            for (StoryRepository.StoryRecord story : stories.forRun(runId)) {
                console.println();
                console.println("Story " + story.id() + ": \"" + story.title() + "\" (" + story.source().label() + ")");
                if (story.logline() != null) {
                    console.println("  Logline:     " + story.logline());
                }
                console.println("  Umfang:      " + story.sceneCount() + " Szenen, " + story.lineCount()
                        + " Dialogzeilen, " + story.wordCount() + " Wörter"
                        + (story.measuredSeconds() != null ? ", gemessen " + Formats.seconds(story.measuredSeconds())
                        : ""));
                String cast = stories.characters(story.id()).stream()
                        .map(c -> c.displayName() + " (" + c.preset() + ")").collect(Collectors.joining(", "));
                console.println("  Figuren:     " + cast);
            }
        }

        private static void printApiCalls(PrintStream console, List<ApiCallRepository.ApiCallRecord> calls) {
            if (calls.isEmpty()) {
                return;
            }
            console.println();
            console.println("KI-Aufrufe:");
            long input = 0;
            long output = 0;
            double cost = 0;
            boolean costKnown = true;
            String currency = null;
            for (ApiCallRepository.ApiCallRecord record : calls) {
                ApiCallRepository.ApiCall call = record.call();
                input += call.inputTokens();
                output += call.outputTokens();
                if (call.cost() == null) {
                    costKnown = false;
                } else {
                    cost += call.cost();
                    currency = call.currency();
                }
                console.println(String.format(Locale.ROOT, "  %-28s %-9s %-18s %7d ein / %6d aus  %7s  %s",
                        Formats.shorten(call.purpose(), 28), call.provider(), Formats.shorten(call.model(), 18),
                        call.inputTokens(), call.outputTokens(), Formats.seconds(call.seconds()),
                        call.cost() == null ? "Kosten unbekannt"
                                : String.format(Locale.ROOT, "%.4f %s", call.cost(), call.currency())));
            }
            console.println(String.format(Locale.ROOT, "  Summe: %d Aufruf(e), %d Tokens ein, %d Tokens aus, %s",
                    calls.size(), input, output, costKnown && currency != null
                            ? String.format(Locale.ROOT, "%.4f %s", cost, currency)
                            : "Kosten teilweise unbekannt"));
        }

        private static void printVideos(PrintStream console, List<VideoRepository.VideoRecord> videos) {
            for (VideoRepository.VideoRecord video : videos) {
                console.println();
                console.println("Video " + video.id() + ": " + video.path() + " (" + VideosCommand.fileState(video)
                        + ")");
                console.println("  " + Formats.seconds(video.durationSeconds()) + ", " + video.width() + "x"
                        + video.height() + ", " + video.fps() + " fps, " + Formats.megabytes(video.sizeBytes())
                        + ", QA " + (video.qaPassed() ? "bestanden" : "fehlgeschlagen"));
                if (video.subtitles() != null) {
                    console.println("  Untertitel:  " + video.subtitles());
                }
                console.println("  Herkunft:    " + video.label());
            }
        }
    }
}
