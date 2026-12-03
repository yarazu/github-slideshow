package de.acf.cli;

import de.acf.ai.cost.CostLedger;
import de.acf.core.json.StoryJson;
import de.acf.core.story.Story;
import de.acf.persistence.ApiCallRepository;
import de.acf.persistence.Database;
import de.acf.persistence.PersistenceException;
import de.acf.persistence.ProjectRepository;
import de.acf.persistence.RunJournal;
import de.acf.persistence.RunKind;
import de.acf.persistence.RunRepository;
import de.acf.persistence.RunStatus;
import de.acf.persistence.StoryRepository;
import de.acf.persistence.StorySource;
import de.acf.persistence.VideoRepository;
import de.acf.render.VideoPipeline;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;

/**
 * Schreibt einen Lauf in die Datenbank: jeden Schritt mit Status und Dauer, die Story,
 * die KI-Aufrufe, das Video und das Ergebnis. Nach einem Neustart lässt sich der Lauf mit
 * {@code acf laeufe zeigen} vollständig nachvollziehen.
 */
final class RunRecorder {

    private static final Logger LOG = LoggerFactory.getLogger(RunRecorder.class);

    private final Database db;
    private final Clock clock;
    private final long projectId;
    private final RunJournal journal;

    private RunRecorder(Database db, Clock clock, long projectId, RunJournal journal) {
        this.db = db;
        this.clock = clock;
        this.projectId = projectId;
        this.journal = journal;
    }

    /** Legt den Lauf mit Status „läuft“ an. */
    static RunRecorder start(Database db, String project, RunKind kind, String topic, String genre,
                             Integer targetSeconds, Path inputFile, Path outputDir) {
        Clock clock = Clock.systemUTC();
        long projectId = new ProjectRepository(db).idFor(project, clock.instant());
        RunJournal journal = RunJournal.start(new RunRepository(db),
                new RunRepository.NewRun(projectId, kind, topic, genre, targetSeconds, inputFile, outputDir), clock);
        return new RunRecorder(db, clock, projectId, journal);
    }

    long runId() {
        return journal.runId();
    }

    /** Beendet den laufenden Schritt als erfolgreich und beginnt den nächsten. */
    void step(String name) {
        journal.step(name);
    }

    long saveStory(StorySource source, String topic, Story story, Double measuredSeconds) {
        return new StoryRepository(db).save(projectId, journal.runId(), source, topic, story,
                StoryJson.toJson(story), measuredSeconds, clock.instant());
    }

    /** Speichert einen KI-Aufruf (nur Verbrauch und Kosten, keine Inhalte). */
    void saveApiCall(CostLedger.Entry entry, String currency) {
        var usage = entry.usage();
        new ApiCallRepository(db).save(new ApiCallRepository.ApiCall(journal.runId(), usage.provider(),
                usage.model(), entry.purpose(), usage.inputTokens(), usage.outputTokens(), usage.cacheWriteTokens(),
                usage.cacheReadTokens(), null, entry.seconds(), entry.cost(),
                entry.cost() == null ? null : currency), clock.instant());
    }

    /** Leitet den Fortschritt weiter und trägt jeden neuen Pipeline-Schritt ins Protokoll ein. */
    VideoPipeline.Listener track(VideoPipeline.Listener inner) {
        return new VideoPipeline.Listener() {
            private VideoPipeline.Step current;

            @Override
            public void progress(VideoPipeline.Step step, int done, int total) {
                if (step != current) {
                    current = step;
                    journal.step(step.label());
                }
                inner.progress(step, done, total);
            }

            @Override
            public void info(String message) {
                inner.info(message);
            }
        };
    }

    /**
     * Speichert das Video (falls entstanden) und beendet den Lauf passend zum Ergebnis.
     *
     * @return {@code true}, wenn alles gespeichert wurde
     */
    boolean finish(Renderer.Outcome outcome, long storyId, String label, PrintStream console) {
        try {
            VideoPipeline.Result result = outcome.result();
            if (result != null) {
                new VideoRepository(db).save(new VideoRepository.NewVideo(journal.runId(), storyId, result.video(),
                        result.subtitles(), result.plannedDuration(), VideoPipeline.WIDTH, VideoPipeline.HEIGHT,
                        VideoPipeline.FPS, size(result.video()), result.qa().passed(), label), clock.instant());
            }
            journal.finish(status(outcome.code()), outcome.error());
            console.println("Verlauf: gespeichert als Lauf " + journal.runId() + " in " + db.file()
                    + " (Details: acf laeufe zeigen " + journal.runId() + ")");
            return true;
        } catch (PersistenceException e) {
            console.println("WARNUNG: Lauf konnte nicht vollständig gespeichert werden: " + e.getMessage());
            LOG.error("Lauf {} nicht vollständig gespeichert", journal.runId(), e);
            return false;
        }
    }

    /** Beendet den Lauf ohne Video (Fehler oder Abbruch vor dem Rendern). */
    void fail(int code, String error, PrintStream console) {
        finish(new Renderer.Outcome(code, null, error), 0, null, console);
    }

    static RunStatus status(int code) {
        return switch (code) {
            case Main.OK -> RunStatus.SUCCEEDED;
            case Main.QA_FAILED -> RunStatus.QA_FAILED;
            case Main.CANCELLED -> RunStatus.CANCELLED;
            default -> RunStatus.FAILED;
        };
    }

    private static long size(Path file) {
        try {
            return Files.size(file);
        } catch (IOException e) {
            return 0;
        }
    }
}
