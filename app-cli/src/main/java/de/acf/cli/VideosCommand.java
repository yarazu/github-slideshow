package de.acf.cli;

import de.acf.persistence.Database;
import de.acf.persistence.PersistenceException;
import de.acf.persistence.VideoRepository;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Callable;

/** {@code acf videos liste|loeschen}: gespeicherte Videos anzeigen und löschen. */
@Command(name = "videos", mixinStandardHelpOptions = true, sortOptions = false,
        description = "Zeigt und löscht die in der Verlaufsdatenbank gespeicherten Videos.",
        commandListHeading = "%nBefehle:%n")
final class VideosCommand implements Callable<Integer> {

    private final CliContext context;

    @CommandLine.Spec
    CommandLine.Model.CommandSpec spec;

    private VideosCommand(CliContext context) {
        this.context = context;
    }

    static CommandLine commandLine(CliContext context) {
        CommandLine commandLine = new CommandLine(new VideosCommand(context));
        commandLine.addSubcommand("liste", new ListVideos(context));
        commandLine.addSubcommand("loeschen", new DeleteVideo(context));
        return commandLine;
    }

    @Override
    public Integer call() {
        spec.commandLine().usage(context.console());
        return Main.INPUT_ERROR;
    }

    /** Datei-Zustand für die Anzeige. */
    static String fileState(VideoRepository.VideoRecord video) {
        if (video.replaced()) {
            return "überschrieben von einem späteren Video";
        }
        return Files.isRegularFile(video.path()) ? "vorhanden" : "Datei fehlt";
    }

    // ------------------------------------------------------------------ liste

    @Command(name = "liste", mixinStandardHelpOptions = true, sortOptions = false,
            description = "Listet die gespeicherten Videos, die neuesten zuerst.")
    static final class ListVideos implements Callable<Integer> {

        private final CliContext context;

        @Option(names = "--projekt", paramLabel = "NAME", description = "Nur Videos dieses Projekts")
        String project;

        @Option(names = "--anzahl", paramLabel = "ANZAHL", defaultValue = "50",
                description = "Höchstens so viele Videos (Standard: ${DEFAULT-VALUE})")
        int limit;

        @Mixin
        DatabaseOptions databaseOptions;

        ListVideos(CliContext context) {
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
                List<VideoRepository.VideoRecord> videos = new VideoRepository(db).list(project, limit);
                if (videos.isEmpty()) {
                    console.println(project == null ? "Noch keine Videos gespeichert (" + db.file() + ")."
                            : "Keine Videos im Projekt \"" + project.strip() + "\".");
                    return Main.OK;
                }
                console.println(String.format(Locale.ROOT, "%5s  %-19s  %-12s  %-34s  %8s  %-6s  %s", "ID", "Erzeugt",
                        "Projekt", "Titel", "Länge", "QA", "Datei"));
                for (VideoRepository.VideoRecord video : videos) {
                    console.println(String.format(Locale.ROOT, "%5d  %-19s  %-12s  %-34s  %8s  %-6s  %s (%s)",
                            video.id(), Formats.dateTime(video.createdAt()), Formats.shorten(video.project(), 12),
                            Formats.shorten(video.title(), 34), Formats.seconds(video.durationSeconds()),
                            video.qaPassed() ? "ok" : "FEHLER", video.path(), fileState(video)));
                }
                console.println();
                console.println(videos.size() + " Video(s) aus " + db.file()
                        + ". Details zum Lauf: acf laeufe zeigen LAUF-ID");
                return Main.OK;
            } catch (PersistenceException e) {
                console.println("FEHLER in der Verlaufsdatenbank: " + e.getMessage());
                return Main.RUNTIME_ERROR;
            }
        }
    }

    // ------------------------------------------------------------------ loeschen

    @Command(name = "loeschen", mixinStandardHelpOptions = true, sortOptions = false,
            description = {"Löscht ein Video: die MP4-Datei, die Untertitel und den Eintrag in der Datenbank.",
                    "Lauf und Story bleiben im Verlauf (das Thema zählt weiter für die Dublettenprüfung)."})
    static final class DeleteVideo implements Callable<Integer> {

        private final CliContext context;

        @Parameters(index = "0", paramLabel = "ID", description = "ID des Videos (siehe 'acf videos liste')")
        long id;

        @Option(names = "--ja", description = "Ohne Rückfrage löschen")
        boolean yes;

        @Mixin
        DatabaseOptions databaseOptions;

        DeleteVideo(CliContext context) {
            this.context = context;
        }

        @Override
        public Integer call() {
            PrintStream console = context.console();
            try (Database db = databaseOptions.open(context)) {
                VideoRepository videos = new VideoRepository(db);
                Optional<VideoRepository.VideoRecord> found = videos.find(id);
                if (found.isEmpty()) {
                    console.println("FEHLER: Ein Video mit der ID " + id + " gibt es nicht (siehe 'acf videos liste').");
                    return Main.INPUT_ERROR;
                }
                VideoRepository.VideoRecord video = found.get();
                List<Path> files = new ArrayList<>();
                if (!video.replaced()) {
                    files.add(video.path());
                    if (video.subtitles() != null) {
                        files.add(video.subtitles());
                    }
                }
                console.println("Video " + video.id() + ": \"" + video.title() + "\" vom "
                        + Formats.dateTime(video.createdAt()) + " (Projekt " + video.project() + ")");
                if (video.replaced()) {
                    console.println("  Die Datei " + video.path() + " gehört inzwischen zu einem späteren Video und "
                            + "bleibt erhalten. Gelöscht wird nur der Datenbank-Eintrag.");
                }
                for (Path file : files) {
                    console.println("  " + file + (Files.exists(file) ? "" : " (schon nicht mehr vorhanden)"));
                }
                if (!yes && !confirm(console)) {
                    console.println("Nicht gelöscht.");
                    return Main.OK;
                }
                for (Path file : files) {
                    try {
                        Files.deleteIfExists(file);
                    } catch (IOException e) {
                        console.println("FEHLER: " + file + " kann nicht gelöscht werden (" + e.getMessage()
                                + "). Der Datenbank-Eintrag bleibt erhalten.");
                        return Main.RUNTIME_ERROR;
                    }
                }
                videos.delete(video.id());
                console.println("Gelöscht: Video " + video.id() + (files.isEmpty() ? " (nur Datenbank-Eintrag)"
                        : " mit " + files.size() + " Datei(en)") + ".");
                console.println("Lauf und Story bleiben im Verlauf; QA-Bericht, Standbilder und story.json im "
                        + "Ausgabeordner werden nicht angefasst.");
                return Main.OK;
            } catch (PersistenceException e) {
                console.println("FEHLER in der Verlaufsdatenbank: " + e.getMessage());
                return Main.RUNTIME_ERROR;
            }
        }

        private boolean confirm(PrintStream console) {
            console.print("Wirklich löschen? [j/N] ");
            console.flush();
            String answer = context.input().readLine();
            console.println();
            return answer != null && List.of("j", "ja", "y", "yes").contains(answer.strip().toLowerCase(Locale.ROOT));
        }
    }
}
