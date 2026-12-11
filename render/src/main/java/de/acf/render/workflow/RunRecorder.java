package de.acf.render.workflow;

import de.acf.ai.cost.CostLedger;
import de.acf.core.character.CharacterLibrary;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;

/**
 * Schreibt einen Lauf in die Datenbank: jeden Schritt mit Status und Dauer, die Story,
 * die KI-Aufrufe, das Video und das Ergebnis.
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
    static RunRecorder start(Database db, Clock clock, String project, RunKind kind, String topic, String genre,
                             Integer targetSeconds, Path inputFile, Path outputDir) {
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

    /** Speichert die Story samt der Version jeder verwendeten Figur. */
    long saveStory(StorySource source, String topic, Story story, Double measuredSeconds, CharacterLibrary library) {
        return new StoryRepository(db).save(projectId, journal.runId(), source, topic, story,
                StoryJson.toJson(story), measuredSeconds, clock.instant(),
                preset -> library.find(preset).map(p -> p.presetVersion()).orElse(null));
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
     * Speichert das Video (falls entstanden) und beendet den Lauf.
     *
     * @return Warnung, falls nicht alles gespeichert werden konnte, sonst {@code null}
     */
    String finish(VideoWorkflow.Outcome outcome, String error, VideoPipeline.Result video, Long storyId,
                  String label) {
        try {
            if (video != null && storyId != null) {
                new VideoRepository(db).save(new VideoRepository.NewVideo(journal.runId(), storyId, video.video(),
                        video.subtitles(), video.plannedDuration(), VideoPipeline.WIDTH, VideoPipeline.HEIGHT,
                        VideoPipeline.FPS, size(video.video()), video.qa().passed(), label), clock.instant());
            }
            journal.finish(status(outcome), error);
            return null;
        } catch (PersistenceException e) {
            LOG.error("Lauf {} nicht vollständig gespeichert", journal.runId(), e);
            return "Lauf " + journal.runId() + " konnte nicht vollständig gespeichert werden: " + e.getMessage();
        }
    }

    static RunStatus status(VideoWorkflow.Outcome outcome) {
        return switch (outcome) {
            case SUCCEEDED -> RunStatus.SUCCEEDED;
            case QA_FAILED -> RunStatus.QA_FAILED;
            case CANCELLED -> RunStatus.CANCELLED;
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
