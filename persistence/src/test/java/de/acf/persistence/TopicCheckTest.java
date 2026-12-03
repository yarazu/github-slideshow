package de.acf.persistence;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TopicCheckTest {

    private Database db;
    private StoryRepository stories;
    private TopicCheck check;
    private long project;
    private int seconds;

    @BeforeEach
    void open(@TempDir Path dir) {
        db = Database.open(dir.resolve("acf.db"));
        stories = new StoryRepository(db);
        check = new TopicCheck(stories);
        project = new ProjectRepository(db).idFor(ProjectRepository.DEFAULT, TestData.T0);
    }

    @AfterEach
    void close() {
        db.close();
    }

    private long save(StorySource source, String topic) {
        return stories.save(project, null, source, topic, TestData.sampleStory(), "{}", null,
                TestData.T0.plusSeconds(seconds++));
    }

    @Test
    void emptyHistoryHasNoMatches() {
        assertThat(check.similar("Ein Roboter lernt Kochen", TopicCheck.DEFAULT_THRESHOLD)).isEmpty();
        assertThat(check.recentTopics(20)).isEmpty();
    }

    @Test
    void normalizedEqualTopicIsAnExactMatch() {
        long id = save(StorySource.AI, "Ein Roboter lernt Kochen");
        assertThat(check.similar("der ROBOTER lernt kochen!", TopicCheck.DEFAULT_THRESHOLD)).singleElement()
                .satisfies(m -> {
                    assertThat(m.exact()).isTrue();
                    assertThat(m.similarity()).isEqualTo(1.0);
                    assertThat(m.storyId()).isEqualTo(id);
                    assertThat(m.topic()).isEqualTo("Ein Roboter lernt Kochen");
                });
    }

    @Test
    void similarTopicsAreFoundAndSortedByThresholdOnlyAboveIt() {
        save(StorySource.AI, "Ein Roboter lernt Kochen");
        save(StorySource.AI, "Ein Roboter lernt Backen");
        save(StorySource.AI, "Die Katze fliegt zum Mond");

        assertThat(check.similar("Ein Robotter lernt kochen", TopicCheck.DEFAULT_THRESHOLD))
                .extracting(TopicCheck.Match::topic).containsExactly("Ein Roboter lernt Kochen");
        assertThat(check.similar("Ein Robotter lernt kochen", 0.3)).extracting(TopicCheck.Match::topic)
                .containsExactly("Ein Roboter lernt Kochen", "Ein Roboter lernt Backen");
        assertThat(check.similar("Ein Robotter lernt kochen", 0.3)).first()
                .satisfies(m -> assertThat(m.exact()).isFalse());
        assertThat(check.similar("Ein Unterwasser-Abenteuer", TopicCheck.DEFAULT_THRESHOLD)).isEmpty();
    }

    @Test
    void onlyTopicsThatReallyBecameAiStoriesCount() {
        save(StorySource.FILE, null);
        save(StorySource.SAMPLE, null);
        assertThat(check.similar("Zeitreise", 0.01)).isEmpty();
        assertThat(check.recentTopics(5)).isEmpty();
    }

    @Test
    void thresholdMustBeBetweenZeroAndOne() {
        assertThatThrownBy(() -> check.similar("x", 0)).hasMessageContaining("Schwellwert");
        assertThatThrownBy(() -> check.similar("x", 1.5)).hasMessageContaining("Schwellwert");
    }

    @Test
    void recentTopicsAreDistinctNewestFirstAndLimited() {
        save(StorySource.AI, "Ein Roboter lernt Kochen");
        save(StorySource.AI, "Die Katze fliegt zum Mond");
        save(StorySource.AI, "ein roboter lernt kochen");
        save(StorySource.AI, "Ein Pirat sucht WLAN");

        assertThat(check.recentTopics(10))
                .containsExactly("Ein Pirat sucht WLAN", "ein roboter lernt kochen", "Die Katze fliegt zum Mond");
        assertThat(check.recentTopics(2)).containsExactly("Ein Pirat sucht WLAN", "ein roboter lernt kochen");
        assertThat(check.recentTopics(0)).isEmpty();
    }
}
