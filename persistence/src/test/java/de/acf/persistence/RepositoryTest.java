package de.acf.persistence;

import de.acf.core.story.Story;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class RepositoryTest {

    @TempDir
    Path dir;

    private Database db;
    private ProjectRepository projects;
    private StoryRepository stories;
    private RunRepository runs;
    private VideoRepository videos;
    private ApiCallRepository calls;

    @BeforeEach
    void open() {
        db = Database.open(dir.resolve("acf.db"));
        projects = new ProjectRepository(db);
        stories = new StoryRepository(db);
        runs = new RunRepository(db);
        videos = new VideoRepository(db);
        calls = new ApiCallRepository(db);
    }

    @AfterEach
    void close() {
        db.close();
    }

    private RunJournal startRun(long project, TestData.TickingClock clock) {
        return RunJournal.start(runs, new RunRepository.NewRun(project, RunKind.TOPIC, "Ein Roboter lernt Kochen",
                "comedy", 90, null, dir.resolve("out")), clock);
    }

    @Test
    void projectsAreCreatedOnceAndNamesAreChecked() {
        long first = projects.idFor("  Kanal A ", TestData.T0);
        assertThat(projects.idFor("Kanal A", TestData.T0)).isEqualTo(first);
        assertThat(projects.idFor("Kanal B", TestData.T0)).isNotEqualTo(first);
        assertThatThrownBy(() -> projects.idFor(" ", TestData.T0)).hasMessageContaining("leer");
        assertThatThrownBy(() -> projects.idFor("x".repeat(101), TestData.T0)).hasMessageContaining("zu lang");
    }

    @Test
    void storyIsSavedWithScenesAndCharacters() {
        long project = projects.idFor(ProjectRepository.DEFAULT, TestData.T0);
        Story story = TestData.sampleStory();
        long id = stories.save(project, null, StorySource.AI, "  Ein Roboter lernt Kochen ", story, "{\"json\":1}",
                91.5, TestData.T0);

        StoryRepository.StoryRecord record = stories.find(id).orElseThrow();
        assertThat(record.title()).isEqualTo(story.title());
        assertThat(record.topic()).isEqualTo("Ein Roboter lernt Kochen");
        assertThat(record.source()).isEqualTo(StorySource.AI);
        assertThat(record.sceneCount()).isEqualTo(story.scenes().size());
        assertThat(record.lineCount()).isEqualTo(story.lineCount());
        assertThat(record.wordCount()).isEqualTo(story.wordCount()).isPositive();
        assertThat(record.measuredSeconds()).isEqualTo(91.5);
        assertThat(record.createdAt()).isEqualTo(TestData.T0);
        assertThat(stories.json(id)).contains("{\"json\":1}");
        assertThat(stories.characters(id)).extracting(StoryRepository.CharacterUse::preset)
                .containsExactlyInAnyOrder("max", "nova");
        assertThat(db.query("SELECT camera FROM scenes WHERE story_id = ? ORDER BY position", rs -> rs.getString(1), id))
                .allMatch(c -> c.matches("[a-z-]+"));

        stories.save(project, null, StorySource.FILE, null, story, "{}", null, TestData.T0);
        assertThat(db.query("SELECT COUNT(*) FROM characters", rs -> rs.getInt(1)))
                .as("Figuren werden wiederverwendet, nicht doppelt angelegt").containsExactly(2);
    }

    @Test
    void journalRecordsEveryStepWithStatusAndDuration() {
        long project = projects.idFor(ProjectRepository.DEFAULT, TestData.T0);
        TestData.TickingClock clock = new TestData.TickingClock(TestData.T0);
        RunJournal journal = startRun(project, clock);
        assertThat(runs.find(journal.runId()).orElseThrow().status()).isEqualTo(RunStatus.RUNNING);

        journal.step("Story-Entwurf");
        journal.step("Sprachausgabe");
        assertThat(runs.steps(journal.runId())).extracting(RunRepository.StepRecord::status)
                .containsExactly(RunStatus.SUCCEEDED, RunStatus.RUNNING);
        journal.step("Bilder rendern");
        journal.finish(RunStatus.FAILED, "FFmpeg ist abgestürzt");
        journal.finish(RunStatus.SUCCEEDED, null);

        RunRepository.RunRecord run = runs.find(journal.runId()).orElseThrow();
        assertThat(run.status()).isEqualTo(RunStatus.FAILED);
        assertThat(run.error()).isEqualTo("FFmpeg ist abgestürzt");
        assertThat(run.project()).isEqualTo(ProjectRepository.DEFAULT);
        assertThat(run.kind()).isEqualTo(RunKind.TOPIC);
        assertThat(run.topic()).isEqualTo("Ein Roboter lernt Kochen");
        assertThat(run.targetSeconds()).isEqualTo(90);
        assertThat(run.outputDir()).isEqualTo(dir.resolve("out").toAbsolutePath());
        assertThat(run.durationMs()).isEqualTo(Duration.ofSeconds(7).toMillis());
        assertThat(runs.steps(journal.runId())).extracting(RunRepository.StepRecord::name,
                RunRepository.StepRecord::status, RunRepository.StepRecord::error).containsExactly(
                tuple("Story-Entwurf", RunStatus.SUCCEEDED, null),
                tuple("Sprachausgabe", RunStatus.SUCCEEDED, null),
                tuple("Bilder rendern", RunStatus.FAILED, "FFmpeg ist abgestürzt"));
        assertThat(runs.steps(journal.runId())).allSatisfy(s -> assertThat(s.durationMs()).isEqualTo(1000));
        assertThatThrownBy(() -> journal.step("zu spät")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cancelledAndQaFailedRunsMarkTheOpenStep() {
        long project = projects.idFor(ProjectRepository.DEFAULT, TestData.T0);
        RunJournal cancelled = startRun(project, new TestData.TickingClock(TestData.T0));
        cancelled.step("Sprachausgabe");
        cancelled.finish(RunStatus.CANCELLED, "Abgebrochen");
        assertThat(runs.steps(cancelled.runId())).singleElement()
                .extracting(RunRepository.StepRecord::status).isEqualTo(RunStatus.CANCELLED);

        RunJournal qa = startRun(project, new TestData.TickingClock(TestData.T0.plusSeconds(60)));
        qa.step("QA-Prüfung");
        qa.finish(RunStatus.QA_FAILED, "QA-Prüfung nicht bestanden");
        assertThat(runs.steps(qa.runId())).singleElement()
                .extracting(RunRepository.StepRecord::status).isEqualTo(RunStatus.FAILED);
        assertThat(runs.list(10)).extracting(RunRepository.RunRecord::id).containsExactly(qa.runId(), cancelled.runId());
        assertThat(runs.list(1)).hasSize(1);
        assertThat(runs.find(9999)).isEmpty();
    }

    @Test
    void videosAreListedFilteredAndDeletedWithoutTouchingStoryOrRun() {
        long standard = projects.idFor(ProjectRepository.DEFAULT, TestData.T0);
        long other = projects.idFor("Kanal B", TestData.T0);
        RunJournal journal = startRun(standard, new TestData.TickingClock(TestData.T0));
        long story = stories.save(standard, journal.runId(), StorySource.AI, "Ein Roboter lernt Kochen",
                TestData.sampleStory(), "{}", 90.0, TestData.T0);
        long otherStory = stories.save(other, null, StorySource.FILE, null, TestData.sampleStory(), "{}", null,
                TestData.T0);
        long first = videos.save(new VideoRepository.NewVideo(journal.runId(), story, dir.resolve("out/video.mp4"),
                dir.resolve("out/video.srt"), 90.2, 1080, 1920, 30, 12_345_678, true, "Skript: KI"), TestData.T0);
        long second = videos.save(new VideoRepository.NewVideo(null, otherStory, Path.of("relativ/video.mp4"), null,
                100.0, 1080, 1920, 30, 1, false, "Lokal"), TestData.T0.plusSeconds(5));

        assertThat(videos.list(null, 10)).extracting(VideoRepository.VideoRecord::id).containsExactly(second, first);
        assertThat(videos.list("Kanal B", 10)).extracting(VideoRepository.VideoRecord::id).containsExactly(second);
        VideoRepository.VideoRecord video = videos.find(first).orElseThrow();
        assertThat(video.title()).isEqualTo(TestData.sampleStory().title());
        assertThat(video.topic()).isEqualTo("Ein Roboter lernt Kochen");
        assertThat(video.project()).isEqualTo(ProjectRepository.DEFAULT);
        assertThat(video.qaPassed()).isTrue();
        assertThat(video.sizeBytes()).isEqualTo(12_345_678);
        assertThat(video.subtitles()).isEqualTo(dir.resolve("out/video.srt").toAbsolutePath());
        assertThat(videos.find(second).orElseThrow().path()).isAbsolute();
        assertThat(videos.forRun(journal.runId())).extracting(VideoRepository.VideoRecord::id).containsExactly(first);

        assertThat(videos.delete(first)).isTrue();
        assertThat(videos.delete(first)).isFalse();
        assertThat(videos.find(first)).isEmpty();
        assertThat(stories.find(story)).isPresent();
        assertThat(runs.find(journal.runId())).isPresent();
        assertThat(stories.forRun(journal.runId())).extracting(StoryRepository.StoryRecord::id).containsExactly(story);
    }

    @Test
    void aNewVideoAtTheSamePathMarksTheOlderOneAsReplaced() {
        long project = projects.idFor(ProjectRepository.DEFAULT, TestData.T0);
        long story = stories.save(project, null, StorySource.FILE, null, TestData.sampleStory(), "{}", null,
                TestData.T0);
        VideoRepository.NewVideo video = new VideoRepository.NewVideo(null, story, dir.resolve("out/video.mp4"),
                null, 90, 1080, 1920, 30, 1, true, "Lokal");
        long older = videos.save(video, TestData.T0);
        long other = videos.save(new VideoRepository.NewVideo(null, story, dir.resolve("anders/video.mp4"), null, 90,
                1080, 1920, 30, 1, true, "Lokal"), TestData.T0.plusSeconds(1));
        long newer = videos.save(video, TestData.T0.plusSeconds(2));

        assertThat(videos.find(older).orElseThrow().replacedAt()).isEqualTo(TestData.T0.plusSeconds(2));
        assertThat(videos.find(other).orElseThrow().replaced()).isFalse();
        assertThat(videos.find(newer).orElseThrow().replaced()).isFalse();
    }

    @Test
    void apiCallsAreStoredPerRunWithoutContent() {
        long project = projects.idFor(ProjectRepository.DEFAULT, TestData.T0);
        RunJournal journal = startRun(project, new TestData.TickingClock(TestData.T0));
        calls.save(new ApiCallRepository.ApiCall(journal.runId(), "anthropic", "claude-opus-5-5", "Story-Entwurf",
                2000, 1500, 0, 0, null, 12.5, 0.038, "USD"), TestData.T0);
        calls.save(new ApiCallRepository.ApiCall(journal.runId(), "anthropic", "unbekannt", "Längenkorrektur 1",
                100, 50, 10, 20, null, 1.5, null, null), TestData.T0.plusSeconds(1));

        assertThat(calls.forRun(journal.runId())).extracting(r -> r.call().purpose())
                .containsExactly("Story-Entwurf", "Längenkorrektur 1");
        ApiCallRepository.ApiCall second = calls.forRun(journal.runId()).get(1).call();
        assertThat(second.cost()).isNull();
        assertThat(second.cacheReadTokens()).isEqualTo(20);
        assertThat(calls.forRun(journal.runId()).get(0).createdAt()).isEqualTo(Instant.parse("2026-12-03T10:00:00Z"));
        assertThat(calls.forRun(12345)).isEmpty();
    }
}
