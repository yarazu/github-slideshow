package de.acf.persistence;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class StatsRepositoryTest {

    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    /** Donnerstag, 03.12.2026, 11:00 Uhr in Berlin. */
    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");

    @TempDir
    Path dir;
    private Database db;
    private long project;

    @BeforeEach
    void open() {
        db = Database.open(dir.resolve("acf.db"));
        project = new ProjectRepository(db).idFor(ProjectRepository.DEFAULT, NOW);
    }

    @AfterEach
    void close() {
        db.close();
    }

    private void run(RunStatus status, Instant videoAt) {
        RunJournal journal = RunJournal.start(new RunRepository(db), new RunRepository.NewRun(project, RunKind.FILE,
                null, null, null, null, dir), new TestData.TickingClock(NOW));
        if (videoAt != null) {
            long story = new StoryRepository(db).save(project, journal.runId(), StorySource.FILE, null,
                    TestData.sampleStory(), "{}", null, videoAt);
            new VideoRepository(db).save(new VideoRepository.NewVideo(journal.runId(), story,
                    dir.resolve("v" + journal.runId() + ".mp4"), null, 90, 1080, 1920, 30, 1, true, "x"), videoAt);
        }
        if (status != RunStatus.RUNNING) {
            journal.finish(status, status == RunStatus.SUCCEEDED ? null : "Fehler");
        }
    }

    @Test
    void emptyDatabaseGivesZeros() {
        StatsRepository.Stats stats = new StatsRepository(db).stats(NOW, BERLIN);
        assertThat(stats.videosTotal()).isZero();
        assertThat(stats.runsTotal()).isZero();
        assertThat(stats.costs()).isEmpty();
        assertThat(stats.apiCalls()).isZero();
    }

    @Test
    void videosAreCountedPerDayAndWeekInLocalTime() {
        run(RunStatus.SUCCEEDED, Instant.parse("2026-12-03T00:30:00Z"));      // heute 01:30 Berlin
        run(RunStatus.SUCCEEDED, Instant.parse("2026-12-02T22:30:00Z"));      // 02.12. 23:30 Berlin: diese Woche, nicht heute
        run(RunStatus.QA_FAILED, Instant.parse("2026-11-30T08:00:00.123Z"));  // Montag dieser Woche
        run(RunStatus.SUCCEEDED, Instant.parse("2026-11-29T22:59:59Z"));      // Sonntag 23:59:59 Berlin = Vorwoche
        run(RunStatus.FAILED, null);
        run(RunStatus.CANCELLED, null);
        run(RunStatus.RUNNING, null);

        StatsRepository.Stats stats = new StatsRepository(db).stats(NOW, BERLIN);
        assertThat(stats.videosTotal()).isEqualTo(4);
        assertThat(stats.videosToday()).isEqualTo(1);
        assertThat(stats.videosThisWeek()).isEqualTo(3);
        assertThat(stats.runsSucceeded()).isEqualTo(3);
        assertThat(stats.runsQaFailed()).isEqualTo(1);
        assertThat(stats.runsFailed()).isEqualTo(1);
        assertThat(stats.runsCancelled()).isEqualTo(1);
        assertThat(stats.runsOpen()).isEqualTo(1);
        assertThat(stats.runsTotal()).isEqualTo(7);
    }

    @Test
    void tokensAndCostsAreSummedPerCurrencyAndUnknownPricesCounted() {
        run(RunStatus.SUCCEEDED, null);
        ApiCallRepository calls = new ApiCallRepository(db);
        calls.save(new ApiCallRepository.ApiCall(1L, "anthropic", "claude-opus-5-5", "Entwurf", 1000, 500, 100, 50,
                null, 3, 0.02, "USD"), NOW);
        calls.save(new ApiCallRepository.ApiCall(1L, "anthropic", "claude-opus-5-5", "Korrektur", 2000, 1500, 0, 0,
                null, 3, 0.04, "USD"), NOW);
        calls.save(new ApiCallRepository.ApiCall(1L, "anthropic", "neu", "Entwurf", 10, 10, 0, 0, null, 1, null,
                null), NOW);

        StatsRepository.Stats stats = new StatsRepository(db).stats(NOW, BERLIN);
        assertThat(stats.apiCalls()).isEqualTo(3);
        assertThat(stats.inputTokens()).isEqualTo(1000 + 100 + 50 + 2000 + 10);
        assertThat(stats.outputTokens()).isEqualTo(2010);
        assertThat(stats.costs()).singleElement().satisfies(c -> {
            assertThat(c.currency()).isEqualTo("USD");
            assertThat(c.cost()).isCloseTo(0.06, org.assertj.core.data.Offset.offset(1e-9));
        });
        assertThat(stats.callsWithoutPrice()).isEqualTo(1);
    }
}
