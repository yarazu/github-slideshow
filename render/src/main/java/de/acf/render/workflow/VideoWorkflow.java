package de.acf.render.workflow;

import de.acf.ai.AiException;
import de.acf.ai.anthropic.AnthropicSettings;
import de.acf.ai.anthropic.AnthropicTextProvider;
import de.acf.ai.cost.CostLedger;
import de.acf.ai.cost.PriceTable;
import de.acf.ai.story.CharacterDirector;
import de.acf.ai.story.LengthTarget;
import de.acf.ai.story.StoryGenerator;
import de.acf.audio.ToolPaths;
import de.acf.audio.piper.PiperVoiceCatalog;
import de.acf.core.AcfException;
import de.acf.core.character.CharacterLibrary;
import de.acf.core.json.JsonFormatException;
import de.acf.core.json.StoryJson;
import de.acf.core.story.StoryValidationException;
import de.acf.core.task.CancellationToken;
import de.acf.core.task.CancelledException;
import de.acf.persistence.CharacterPresetRepository;
import de.acf.persistence.Database;
import de.acf.persistence.PersistenceException;
import de.acf.persistence.RunKind;
import de.acf.persistence.StoryRepository;
import de.acf.persistence.StorySource;
import de.acf.persistence.TopicCheck;
import de.acf.render.VideoPipeline;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

/**
 * Der komplette Ablauf eines Videos, gemeinsam für Kommandozeile und Desktop-App:
 * <ol>
 *   <li>Story beschaffen: mit Claude aus einem Thema ({@link Source#AI}, vorher Dublettenprüfung
 *       und frühere Themen als „nicht wiederholen“), aus einer Story-Datei ({@link Source#FILE})
 *       oder die Beispielgeschichte ({@link Source#SAMPLE}, lokaler Test ohne KI-Anbieter)</li>
 *   <li>Video rendern mit {@link VideoPipeline} (Sprachausgabe, Bilder, Kodierung, QA)</li>
 *   <li>jeden Schritt, die Story, jeden KI-Aufruf und das Video in der Datenbank protokollieren</li>
 * </ol>
 * Fehler werden nicht geworfen, sondern als {@link Result} mit verständlicher Meldung
 * zurückgegeben. Abbruch über das {@link CancellationToken} (beendet auch FFmpeg und eine
 * laufende Anfrage an Claude).
 */
public final class VideoWorkflow {

    /** Woher die Story kommt. */
    public enum Source {
        AI, FILE, SAMPLE
    }

    /** Ergebnis eines Laufs. */
    public enum Outcome {
        /** Video erzeugt, QA bestanden. */
        SUCCEEDED,
        /** Video erzeugt, QA fehlgeschlagen. */
        QA_FAILED,
        /** Thema schon (fast) gleich umgesetzt; nichts erzeugt, nichts an Claude gesendet. */
        DUPLICATE,
        /** Ungültige Eingabe (Story-Datei, Projektname, Ausgabeordner …). */
        INPUT_ERROR,
        /** Fehler beim KI-Anbieter (Schlüssel, Verbindung, ungültige Antwort). */
        AI_ERROR,
        /** Fehler während der Erzeugung. */
        FAILED,
        CANCELLED
    }

    public static final Path SAMPLE_STORY = Path.of("samples", "story-zukunft.json");
    public static final String AI_LABEL = "Skript: KI (Claude) – Stimme: Piper offline";

    /**
     * Auftrag.
     *
     * @param source              Herkunft der Story
     * @param project             Projektname für den Verlauf
     * @param topic               Thema (Pflicht bei {@link Source#AI}; bei {@link Source#SAMPLE} nur protokolliert)
     * @param genre               Genre bzw. Videotyp für den Prompt
     * @param targetSeconds       Ziellänge (nur KI)
     * @param storyFile           Story-Datei (nur {@link Source#FILE})
     * @param outputDir           Ausgabeordner
     * @param settings            Render-Einstellungen
     * @param similarityThreshold Schwellwert der Dublettenprüfung (0 &lt; x ≤ 1)
     * @param allowDuplicate      trotz Dublette erzeugen
     * @param historyTopics       so viele frühere Themen als „nicht wiederholen“ in den Prompt (0 = keine)
     */
    public record Request(Source source, String project, String topic, String genre, Integer targetSeconds,
                          Path storyFile, Path outputDir, VideoPipeline.Settings settings, double similarityThreshold,
                          boolean allowDuplicate, int historyTopics) {

        public Request {
            Objects.requireNonNull(source, "source");
            Objects.requireNonNull(outputDir, "outputDir");
            Objects.requireNonNull(settings, "settings");
        }

        /**
         * Prüft den Auftrag ohne Datenbank und Netz; wirft {@link IllegalArgumentException} mit
         * verständlicher Meldung.
         */
        public void validate() {
            if (source == Source.AI) {
                new StoryGenerator.Request(topic, genre, LengthTarget.of(targetSeconds == null ? 0 : targetSeconds));
            }
            if (source == Source.FILE && storyFile == null) {
                throw new IllegalArgumentException("Bitte eine Story-Datei auswählen.");
            }
            if (!(similarityThreshold > 0 && similarityThreshold <= 1)) {
                throw new IllegalArgumentException("Der Schwellwert für die Ähnlichkeit muss größer als 0 und "
                        + "höchstens 1 sein.");
            }
            if (historyTopics < 0) {
                throw new IllegalArgumentException("Die Anzahl früherer Themen darf nicht negativ sein.");
            }
            if (project == null || project.isBlank()) {
                throw new IllegalArgumentException("Der Projektname darf nicht leer sein.");
            }
        }
    }

    /** Zugang zu Claude für {@link Source#AI}. */
    public record AiConfig(AnthropicSettings settings, PriceTable prices) {
    }

    /**
     * Ergebnis.
     *
     * @param error      verständliche Fehlermeldung ({@code null} bei Erfolg)
     * @param runId      ID des gespeicherten Laufs ({@code null}, wenn keiner angelegt wurde, z. B. bei Dublette)
     * @param video      das Video, falls entstanden
     * @param duplicates Treffer der Dublettenprüfung
     * @param ledger     KI-Aufrufe und Kosten ({@code null} ohne KI)
     * @param story      Ergebnis der Story-Erzeugung ({@code null} ohne KI oder bei Fehler)
     * @param storyFile  die verwendete Story-Datei
     * @param warning    Hinweis, falls der Lauf nicht vollständig gespeichert werden konnte
     */
    public record Result(Outcome outcome, String error, Long runId, VideoPipeline.Result video,
                         List<TopicCheck.Match> duplicates, CostLedger ledger, StoryGenerator.Result story,
                         Path storyFile, String warning) {

        public Result {
            duplicates = duplicates == null ? List.of() : List.copyOf(duplicates);
        }
    }

    /** Ereignisse eines Laufs. Aufrufe kommen aus dem Arbeits-Thread. */
    public interface Listener extends VideoPipeline.Listener {

        /** Der Lauf ist in der Datenbank angelegt. */
        default void runStarted(long runId) {
        }

        /** Treffer der Dublettenprüfung; {@code proceeding} = trotzdem weiter. */
        default void duplicates(List<TopicCheck.Match> matches, boolean proceeding) {
        }

        /** Frühere Themen, die als „nicht wiederholen“ in den Prompt gehen. */
        default void history(List<String> avoidTopics) {
        }

        /** Ein Schritt der Story-Erzeugung beginnt (Entwurf, Länge messen, Korrektur). */
        default void aiStep(String label) {
        }

        /** Fortschritt der Sprachausgabe beim Messen der Länge. */
        default void speechProgress(int done, int total) {
        }

        /** Die Story steht fest und ist gespeichert. */
        default void storyReady(StoryGenerator.Result result, Path storyFile) {
        }

        /** KI-Aufrufe und Kosten nach der Story-Erzeugung (auch bei Fehler oder Abbruch). */
        default void costs(CostLedger ledger) {
        }

        /** Das Rendern des Videos beginnt. */
        default void renderStarting(Path storyFile) {
        }
    }

    private static final Logger LOG = LoggerFactory.getLogger(VideoWorkflow.class);

    private final Database db;
    private final ToolPaths tools;
    private final Clock clock;

    public VideoWorkflow(Database db, ToolPaths tools, Clock clock) {
        this.db = db;
        this.tools = tools;
        this.clock = clock;
    }

    /**
     * Führt den Auftrag aus.
     *
     * @param ai Zugang zu Claude, nur für {@link Source#AI} nötig
     */
    public Result run(Request request, AiConfig ai, Listener listener, CancellationToken token) {
        try {
            request.validate();
        } catch (IllegalArgumentException e) {
            return new Result(Outcome.INPUT_ERROR, e.getMessage(), null, null, null, null, null, null, null);
        }
        if (request.source() == Source.AI && ai == null) {
            return new Result(Outcome.AI_ERROR, "Kein Anthropic-API-Schlüssel hinterlegt.", null, null, null,
                    null, null, null, null);
        }
        CharacterLibrary library;
        try {
            library = new CharacterPresetRepository(db).library();
        } catch (AcfException e) {
            return new Result(Outcome.FAILED, "Figuren konnten nicht geladen werden: " + e.getMessage(), null, null,
                    null, null, null, null, null);
        }
        return switch (request.source()) {
            case AI -> generate(request, ai, library, listener, token);
            case FILE -> renderFile(request, request.storyFile(), StorySource.FILE, RunKind.FILE, library, listener,
                    token);
            case SAMPLE -> renderFile(request, SAMPLE_STORY, StorySource.SAMPLE, RunKind.TOPIC, library, listener,
                    token);
        };
    }

    /** Story-Datei bzw. Beispielgeschichte rendern. */
    private Result renderFile(Request request, Path storyFile, StorySource source, RunKind kind,
                              CharacterLibrary library, Listener listener, CancellationToken token) {
        RunRecorder recorder;
        try {
            recorder = source == StorySource.SAMPLE
                    ? RunRecorder.start(db, clock, request.project(), kind, blankToNull(request.topic()),
                    request.genre(), request.targetSeconds(), null, request.outputDir())
                    : RunRecorder.start(db, clock, request.project(), kind, null, null, null, storyFile,
                    request.outputDir());
        } catch (IllegalArgumentException e) {
            return new Result(Outcome.INPUT_ERROR, e.getMessage(), null, null, null, null, null, storyFile, null);
        } catch (PersistenceException e) {
            return new Result(Outcome.FAILED, "Verlaufsdatenbank: " + e.getMessage(), null, null, null, null, null,
                    storyFile, null);
        }
        listener.runStarted(recorder.runId());
        long storyId;
        try {
            if (source == StorySource.SAMPLE) {
                recorder.step("Beispielgeschichte laden (lokaler Test ohne KI-Anbieter)");
            }
            storyId = recorder.saveStory(source, null, VideoPipeline.checkStory(storyFile, library), null, library);
        } catch (StoryValidationException | JsonFormatException e) {
            return finish(recorder, Outcome.INPUT_ERROR, "Story-Datei: " + e.getMessage(), null, null, null, null,
                    storyFile, null);
        } catch (AcfException e) {
            return finish(recorder, Outcome.FAILED, e.getMessage(), null, null, null, null, storyFile, null);
        }
        return render(recorder, request, storyFile, storyId, request.settings(), null, null, library, listener,
                token);
    }

    /** Story mit Claude erzeugen, dann rendern. */
    private Result generate(Request request, AiConfig ai, CharacterLibrary library, Listener listener,
                            CancellationToken token) {
        TopicCheck topics = new TopicCheck(new StoryRepository(db));
        List<TopicCheck.Match> matches;
        List<String> avoid;
        try {
            matches = topics.similar(request.topic(), request.similarityThreshold());
            avoid = request.historyTopics() == 0 ? List.of() : topics.recentTopics(request.historyTopics());
        } catch (PersistenceException e) {
            return new Result(Outcome.FAILED, "Verlaufsdatenbank: " + e.getMessage(), null, null, null, null, null,
                    null, null);
        }
        if (!matches.isEmpty()) {
            listener.duplicates(matches, request.allowDuplicate());
            if (!request.allowDuplicate()) {
                return new Result(Outcome.DUPLICATE, "Zu diesem Thema gibt es schon " + matches.size()
                        + " Story/Storys. Es wurde nichts erzeugt und nichts an Claude gesendet.", null, null,
                        matches, null, null, null, null);
            }
        }
        listener.history(avoid);
        StoryGenerator.Request storyRequest = new StoryGenerator.Request(request.topic(), request.genre(),
                LengthTarget.of(request.targetSeconds()), avoid);

        RunRecorder recorder;
        try {
            recorder = RunRecorder.start(db, clock, request.project(), RunKind.TOPIC, request.topic().strip(),
                    request.genre(), request.targetSeconds(), null, request.outputDir());
        } catch (IllegalArgumentException e) {
            return new Result(Outcome.INPUT_ERROR, e.getMessage(), null, null, matches, null, null, null, null);
        } catch (PersistenceException e) {
            return new Result(Outcome.FAILED, "Verlaufsdatenbank: " + e.getMessage(), null, null, matches, null,
                    null, null, null);
        }
        listener.runStarted(recorder.runId());

        CostLedger ledger = new CostLedger(ai.prices(), entry -> recorder.saveApiCall(entry, ai.prices().currency()));
        Path storyFile = request.outputDir().resolve("story.json");
        StoryGenerator.Result generated;
        long storyId;
        CharacterDirector director;
        try (AnthropicTextProvider provider = new AnthropicTextProvider(ai.settings())) {
            Files.createDirectories(request.outputDir());
            CharacterPresetRepository presets = new CharacterPresetRepository(db);
            director = new CharacterDirector(provider, ledger, library,
                    new PiperVoiceCatalog(tools.voices(), request.outputDir()).names("de"),
                    preset -> presets.save(preset, CharacterPresetRepository.Origin.AI, clock.instant()));
            StoryGenerator generator = new StoryGenerator(provider, ledger, StoryCatalogs.available(library),
                    story -> VideoPipeline.renderErrors(story, director.library()), director);
            generated = generator.generate(storyRequest,
                    (story, t) -> new VideoPipeline(tools, director.library()).measureSpeech(story,
                            request.outputDir(), speech(listener), t),
                    new StoryGenerator.Listener() {
                        @Override
                        public void step(String label) {
                            listener.aiStep(label);
                            recorder.step(label);
                        }

                        @Override
                        public void info(String message) {
                            listener.info(message);
                        }
                    }, token);
            Files.writeString(storyFile, StoryJson.toJson(generated.story()) + "\n", StandardCharsets.UTF_8);
            storyId = recorder.saveStory(StorySource.AI, request.topic(), generated.story(),
                    generated.measuredSeconds(), director.library());
        } catch (CancelledException e) {
            return aiStopped(recorder, ledger, request, listener, Outcome.CANCELLED, "Abgebrochen", matches);
        } catch (AiException e) {
            LOG.warn("Story-Erzeugung fehlgeschlagen: {}", e.kind());
            return aiStopped(recorder, ledger, request, listener, Outcome.AI_ERROR,
                    "Story-Erzeugung: " + e.getMessage(), matches);
        } catch (AcfException e) {
            LOG.error("Story-Erzeugung fehlgeschlagen", e);
            return aiStopped(recorder, ledger, request, listener, Outcome.FAILED, e.getMessage(), matches);
        } catch (IOException e) {
            return aiStopped(recorder, ledger, request, listener, Outcome.FAILED,
                    "Story konnte nicht gespeichert werden: " + e.getMessage(), matches);
        } catch (RuntimeException e) {
            LOG.error("Unerwarteter Fehler bei der Story-Erzeugung", e);
            return aiStopped(recorder, ledger, request, listener, Outcome.FAILED,
                    "Unerwarteter Fehler: " + e + " (Details in logs/acf.log)", matches);
        }
        String costWarning = writeCosts(ledger, request.outputDir());
        listener.storyReady(generated, storyFile);
        listener.costs(ledger);
        String detail = "Skript erzeugt mit Anthropic Claude (" + ai.settings().model() + ") aus dem Thema \""
                + shorten(request.topic().strip()) + "\"; Sprachausgabe offline mit Piper.";
        Result result = render(recorder, request, storyFile, storyId, request.settings().withLabel(AI_LABEL, detail),
                ledger, generated, director.library(), listener, token);
        return amend(result, matches, costWarning);
    }

    private Result aiStopped(RunRecorder recorder, CostLedger ledger, Request request, Listener listener,
                             Outcome outcome, String error, List<TopicCheck.Match> matches) {
        String costWarning = writeCosts(ledger, request.outputDir());
        if (!ledger.entries().isEmpty()) {
            listener.costs(ledger);
        }
        return amend(finish(recorder, outcome, error, null, null, ledger, null, null, null), matches, costWarning);
    }

    private Result render(RunRecorder recorder, Request request, Path storyFile, long storyId,
                          VideoPipeline.Settings settings, CostLedger ledger, StoryGenerator.Result story,
                          CharacterLibrary library, Listener listener, CancellationToken token) {
        listener.renderStarting(storyFile);
        try {
            VideoPipeline.Result video = new VideoPipeline(tools, library).run(storyFile, request.outputDir(), settings,
                    recorder.track(listener), token);
            return video.qa().passed()
                    ? finish(recorder, Outcome.SUCCEEDED, null, video, storyId, ledger, story, storyFile,
                    settings.label())
                    : finish(recorder, Outcome.QA_FAILED, "QA-Prüfung nicht bestanden (siehe " + video.report() + ")",
                    video, storyId, ledger, story, storyFile, settings.label());
        } catch (CancelledException e) {
            return finish(recorder, Outcome.CANCELLED, "Abgebrochen", null, storyId, ledger, story, storyFile, null);
        } catch (StoryValidationException | JsonFormatException e) {
            return finish(recorder, Outcome.INPUT_ERROR, "Story-Datei: " + e.getMessage(), null, storyId, ledger,
                    story, storyFile, null);
        } catch (AcfException e) {
            LOG.error("Erzeugung fehlgeschlagen", e);
            return finish(recorder, Outcome.FAILED, e.getMessage(), null, storyId, ledger, story, storyFile, null);
        } catch (RuntimeException e) {
            LOG.error("Unerwarteter Fehler", e);
            return finish(recorder, Outcome.FAILED, "Unerwarteter Fehler: " + e + " (Details in logs/acf.log)", null,
                    storyId, ledger, story, storyFile, null);
        }
    }

    private Result finish(RunRecorder recorder, Outcome outcome, String error, VideoPipeline.Result video,
                          Long storyId, CostLedger ledger, StoryGenerator.Result story, Path storyFile,
                          String label) {
        String saveWarning = recorder.finish(outcome, error, video, storyId, label);
        return new Result(outcome, error, recorder.runId(), video, null, ledger, story, storyFile, saveWarning);
    }

    /** Ergänzt Dubletten-Treffer und eine Warnung (die erste Warnung gewinnt). */
    private static Result amend(Result result, List<TopicCheck.Match> matches, String warning) {
        return new Result(result.outcome(), result.error(), result.runId(), result.video(), matches, result.ledger(),
                result.story(), result.storyFile(), result.warning() != null ? result.warning() : warning);
    }

    /** Schreibt ki-kosten.json/.txt; @return Warnung bei Fehler, sonst {@code null} */
    private static String writeCosts(CostLedger ledger, Path dir) {
        if (ledger.entries().isEmpty()) {
            return null;
        }
        try {
            Files.createDirectories(dir);
            ledger.writeJson(dir.resolve("ki-kosten.json"));
            Files.writeString(dir.resolve("ki-kosten.txt"), ledger.toText(), StandardCharsets.UTF_8);
            return null;
        } catch (IOException | RuntimeException e) {
            return "Kostenaufstellung konnte nicht gespeichert werden: " + e.getMessage();
        }
    }

    private static VideoPipeline.Listener speech(Listener listener) {
        return new VideoPipeline.Listener() {
            @Override
            public void progress(VideoPipeline.Step step, int done, int total) {
                listener.speechProgress(done, total);
            }

            @Override
            public void info(String message) {
                listener.info(message);
            }
        };
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    static String shorten(String text) {
        return text.length() > 80 ? text.substring(0, 80) + "…" : text;
    }
}
