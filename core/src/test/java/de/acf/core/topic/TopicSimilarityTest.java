package de.acf.core.topic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TopicSimilarityTest {

    @Test
    void normalizationIgnoresCaseUmlautsPunctuationAndFillerWords() {
        assertThat(TopicSimilarity.normalize("Ein Roboter lernt Kochen!")).isEqualTo("roboter lernt kochen");
        assertThat(TopicSimilarity.normalize("  Der ROBOTER   lernt kochen ")).isEqualTo("roboter lernt kochen");
        assertThat(TopicSimilarity.normalize("Größte Brücke für Füchse")).isEqualTo("groesste bruecke fuechse");
        assertThat(TopicSimilarity.normalize("Café crème")).isEqualTo("cafe creme");
        assertThat(TopicSimilarity.normalize("Die und das")).isEqualTo("die und das");
        assertThat(TopicSimilarity.normalize("?!")).isEmpty();
    }

    @Test
    void normalizedEqualTopicsAreIdentical() {
        assertThat(TopicSimilarity.similarity("Ein Roboter lernt Kochen", "der roboter lernt kochen."))
                .isEqualTo(1.0);
    }

    @Test
    void trigramsArePaddedPerWord() {
        assertThat(TopicSimilarity.trigrams("ab")).containsExactlyInAnyOrder("  a", " ab", "ab ");
    }

    @Test
    void similarTopicsScoreHighAndDifferentTopicsLow() {
        double typo = TopicSimilarity.similarity("Ein Roboter lernt Kochen", "Ein Robotter lernt kochen");
        double plural = TopicSimilarity.similarity("Ein Roboter lernt Kochen", "Roboter lernen kochen");
        double otherVerb = TopicSimilarity.similarity("Ein Roboter lernt Kochen", "Ein Roboter lernt Backen");
        double unrelated = TopicSimilarity.similarity("Ein Roboter lernt Kochen", "Die Katze fliegt zum Mond");
        assertThat(typo).isGreaterThan(0.6);
        assertThat(plural).isGreaterThan(0.6);
        assertThat(otherVerb).isBetween(0.3, 0.7);
        assertThat(unrelated).isLessThan(0.15);
        assertThat(TopicSimilarity.similarity("", "x")).isZero();
    }

    @Test
    void similarityIsSymmetric() {
        assertThat(TopicSimilarity.similarity("Zeitreise ins Jahr 2526", "Eine Zeitreise in das Jahr 2526"))
                .isCloseTo(TopicSimilarity.similarity("Eine Zeitreise in das Jahr 2526", "Zeitreise ins Jahr 2526"),
                        within(1e-12));
    }
}
