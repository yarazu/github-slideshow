package de.acf.cli;

import de.acf.audio.ToolPaths;
import de.acf.core.AcfException;
import de.acf.core.json.JsonFormatException;
import de.acf.core.story.StoryValidationException;
import de.acf.core.task.CancellationToken;
import de.acf.core.task.CancelledException;
import de.acf.render.VideoPipeline;
import de.acf.render.encode.EncoderSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Kommandozeile: erzeugt aus einer Story-Datei ein Video (lokaler Test ohne KI-Anbieter). */
@Command(name = "acf", mixinStandardHelpOptions = true, sortOptions = false,
        version = "AI Content Factory Pro 0.1.0 (Meilenstein 1)",
        description = {"Erzeugt aus einer Story-Datei (JSON) ein animiertes Cartoon-Video "
                + "(MP4, 1080x1920, 30 fps, H.264 + AAC) mit Untertiteln.",
                "Komplett offline: Sprachausgabe mit Piper, kein KI-Anbieter, kein API-Schlüssel."},
        exitCodeListHeading = "%nRückgabewerte:%n",
        exitCodeList = {"0:Video erzeugt, QA-Prüfung bestanden",
                "1:Video erzeugt, QA-Prüfung fehlgeschlagen (siehe qa-report.txt)",
                "2:Eingabe- oder Einrichtungsfehler (Story ungültig, Programme fehlen)",
                "3:Fehler während der Erzeugung",
                "130:abgebrochen"})
public final class Main implements Callable<Integer> {

    static final int OK = 0;
    static final int QA_FAILED = 1;
    static final int INPUT_ERROR = 2;
    static final int RUNTIME_ERROR = 3;
    static final int CANCELLED = 130;

    private static final Logger LOG = LoggerFactory.getLogger(Main.class);

    @Parameters(index = "0", paramLabel = "STORY", description = "Story-Datei (JSON), z. B. samples/story-zukunft.json")
    Path story;

    @Parameters(index = "1", paramLabel = "AUSGABE", defaultValue = "out", arity = "0..1",
            description = "Ausgabeordner (Standard: ${DEFAULT-VALUE})")
    Path output;

    @Option(names = "--ffmpeg", paramLabel = "DATEI", description = "Pfad zu FFmpeg (sonst ACF_FFMPEG, tools/ oder PATH)")
    Path ffmpeg;

    @Option(names = "--ffprobe", paramLabel = "DATEI", description = "Pfad zu FFprobe (sonst ACF_FFPROBE, neben FFmpeg oder PATH)")
    Path ffprobe;

    @Option(names = "--piper", paramLabel = "DATEI", description = "Pfad zu Piper (sonst ACF_PIPER, tools/piper/ oder PATH)")
    Path piper;

    @Option(names = "--voices", paramLabel = "ORDNER", description = "Ordner mit Piper-Stimmen (sonst ACF_VOICES oder tools/voices/)")
    Path voices;

    @Option(names = "--threads", paramLabel = "ANZAHL", description = "Parallele Zeichen-Threads (Standard: Prozessorkerne - 1)")
    Integer threads;

    @Option(names = "--crf", paramLabel = "ZAHL", defaultValue = "" + EncoderSettings.DEFAULT_CRF,
            description = "Videoqualität für x264, kleiner = besser (Standard: ${DEFAULT-VALUE})")
    int crf;

    @Option(names = "--preset", paramLabel = "NAME", defaultValue = EncoderSettings.DEFAULT_PRESET,
            description = "x264-Voreinstellung, z. B. fast oder medium (Standard: ${DEFAULT-VALUE})")
    String preset;

    private final PrintStream console;

    Main(PrintStream console) {
        this.console = console;
    }

    public static void main(String[] args) {
        PrintStream console = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        CommandLine commandLine = new CommandLine(new Main(console));
        commandLine.setOut(new java.io.PrintWriter(console, true));
        System.exit(commandLine.execute(args));
    }

    @Override
    public Integer call() {
        CancellationToken token = new CancellationToken();
        CountDownLatch finished = new CountDownLatch(1);
        Thread hook = new Thread(() -> {
            token.cancel();
            try {
                finished.await(15, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "abbruch");
        Runtime.getRuntime().addShutdownHook(hook);
        try {
            return execute(token);
        } finally {
            finished.countDown();
            try {
                Runtime.getRuntime().removeShutdownHook(hook);
            } catch (IllegalStateException e) {
                // JVM wird bereits beendet
            }
        }
    }

    private int execute(CancellationToken token) {
        console.println("AI Content Factory Pro – Meilenstein 1");
        console.println("Lokaler Test ohne KI-Anbieter (Sprachausgabe offline mit Piper)");
        console.println();
        try {
            VideoPipeline.checkStory(story);
        } catch (StoryValidationException | JsonFormatException e) {
            console.println("FEHLER in der Story-Datei: " + e.getMessage());
            return INPUT_ERROR;
        }
        ToolPaths tools;
        VideoPipeline.Settings settings;
        try {
            new EncoderSettings(VideoPipeline.WIDTH, VideoPipeline.HEIGHT, VideoPipeline.FPS, crf, preset, "", "");
            VideoPipeline.Settings defaults = VideoPipeline.Settings.defaults();
            settings = new VideoPipeline.Settings(threads != null ? Math.max(1, threads) : defaults.threads(), crf,
                    preset, defaults.seed());
            tools = ToolPaths.resolve(new ToolPaths.Overrides(ffmpeg, ffprobe, piper, voices), Path.of("tools"),
                    System.getenv());
        } catch (AcfException | IllegalArgumentException e) {
            console.println("FEHLER: " + e.getMessage());
            return INPUT_ERROR;
        }
        console.println("FFmpeg:  " + tools.ffmpeg());
        console.println("FFprobe: " + tools.ffprobe());
        console.println("Piper:   " + tools.piper());
        console.println("Stimmen: " + tools.voices());
        console.println();
        try {
            VideoPipeline.Result result = new VideoPipeline(tools).run(story, output, settings,
                    new ConsoleProgress(console), token);
            console.println();
            console.println(result.qa().toText());
            console.println("Ausgabe (" + VideoPipeline.OFFLINE_NOTE + "):");
            console.println(String.format(Locale.ROOT, "  Video:       %s (%.2f s, %dx%d, %d fps)", result.video(),
                    result.plannedDuration(), VideoPipeline.WIDTH, VideoPipeline.HEIGHT, VideoPipeline.FPS));
            console.println("  Untertitel:  " + result.subtitles());
            console.println("  QA-Bericht:  " + result.report());
            console.println("  Standbilder: " + result.stills().get(0).getParent() + " (" + result.stills().size()
                    + " Bilder + " + result.overview().getFileName() + ")");
            console.println();
            console.println("Hinweis: Technische Prüfungen ersetzen keine Sichtkontrolle – bitte Video ansehen.");
            return result.qa().passed() ? OK : QA_FAILED;
        } catch (CancelledException e) {
            console.println();
            console.println("Abgebrochen.");
            return CANCELLED;
        } catch (StoryValidationException | JsonFormatException e) {
            console.println();
            console.println("FEHLER in der Story-Datei: " + e.getMessage());
            return INPUT_ERROR;
        } catch (AcfException e) {
            console.println();
            console.println("FEHLER: " + e.getMessage());
            LOG.error("Erzeugung fehlgeschlagen", e);
            return RUNTIME_ERROR;
        } catch (RuntimeException e) {
            console.println();
            console.println("Unerwarteter Fehler: " + e + " (Details in logs/acf.log)");
            LOG.error("Unerwarteter Fehler", e);
            return RUNTIME_ERROR;
        }
    }
}
