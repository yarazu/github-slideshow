package de.acf.persistence;

import de.acf.core.topic.TopicSimilarity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Dublettenprüfung neuer Themen gegen alle bereits mit KI umgesetzten Themen, lokal ohne KI:
 * zuerst normalisierter Textvergleich, dann Trigramm-Ähnlichkeit ({@link TopicSimilarity}).
 */
public final class TopicCheck {

    /**
     * Standard-Schwellwert. Gemessen: Tippfehler und Plural liegen bei 0,83–0,87,
     * „Roboter lernt Backen“ statt „… Kochen“ bei 0,56, „Hund“ statt „Roboter“ bei 0,50.
     */
    public static final double DEFAULT_THRESHOLD = 0.6;

    /**
     * Ein ähnliches früheres Thema.
     *
     * @param exact {@code true}, wenn die normalisierten Texte gleich sind
     */
    public record Match(long storyId, String topic, Instant createdAt, double similarity, boolean exact) {
    }

    private final StoryRepository stories;

    public TopicCheck(StoryRepository stories) {
        this.stories = stories;
    }

    /**
     * Frühere Themen mit einer Ähnlichkeit von mindestens {@code threshold}, die ähnlichsten zuerst.
     *
     * @param threshold Schwellwert zwischen 0 (exklusiv) und 1
     */
    public List<Match> similar(String topic, double threshold) {
        if (!(threshold > 0 && threshold <= 1)) {
            throw new IllegalArgumentException("Der Schwellwert für die Ähnlichkeit muss größer als 0 und höchstens 1 "
                    + "sein (angegeben: " + threshold + ").");
        }
        String normalized = TopicSimilarity.normalize(topic);
        List<Match> matches = new ArrayList<>();
        for (StoryRepository.TopicEntry entry : stories.topics()) {
            boolean exact = !normalized.isEmpty() && normalized.equals(entry.normalized());
            double similarity = exact ? 1 : TopicSimilarity.similarity(topic, entry.topic());
            if (similarity >= threshold) {
                matches.add(new Match(entry.storyId(), entry.topic(), entry.createdAt(), similarity, exact));
            }
        }
        matches.sort(Comparator.comparingDouble(Match::similarity).reversed()
                .thenComparing(Match::createdAt, Comparator.reverseOrder()));
        return matches;
    }

    /** Die letzten {@code limit} verschiedenen Themen (Schreibweise wie eingegeben), die neuesten zuerst. */
    public List<String> recentTopics(int limit) {
        List<String> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (StoryRepository.TopicEntry entry : stories.topics()) {
            if (result.size() >= limit) {
                break;
            }
            if (seen.add(entry.normalized())) {
                result.add(entry.topic());
            }
        }
        return result;
    }
}
