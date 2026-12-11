package de.acf.ai.story;

import de.acf.ai.cost.PriceTable;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CostEstimateTest {

    private static final StoryCatalog CATALOG = new StoryCatalog("de",
            List.of(new StoryCatalog.Option("max", "Mensch"), new StoryCatalog.Option("nova", "Drohne")),
            List.of(new StoryCatalog.Option("wohnzimmer", "Wohnzimmer")),
            List.of(new StoryCatalog.Option("portal", "Portal")));
    private static final PriceTable PRICES = new PriceTable("USD", "test", "2026-12-03", null,
            Map.of("anthropic", Map.of("claude-opus-5-5", new PriceTable.ModelPrice(4.0, 20.0, 5.0, 0.2, null))));

    private static CostEstimate.Estimate estimate(int seconds, List<String> avoid) {
        return CostEstimate.estimate(PRICES, "anthropic", "claude-opus-5-5", CATALOG,
                new StoryGenerator.Request("Ein Roboter lernt Kochen", "comedy", LengthTarget.of(seconds), avoid));
    }

    @Test
    void typicalCostFollowsTokensAndPrices() {
        CostEstimate.Estimate e = estimate(90, List.of());
        long storyTokens = CostEstimate.tokens((long) Math.ceil(LengthTarget.of(90).initialWords()
                * CostEstimate.JSON_CHARS_PER_WORD));
        assertThat(e.typicalOutputTokens()).isEqualTo(2 * storyTokens);
        assertThat(e.typicalInputTokens()).isGreaterThan(500);
        assertThat(e.typicalCost()).hasValueSatisfying(cost -> assertThat(cost).isCloseTo(
                (e.typicalInputTokens() * 4.0 + e.typicalOutputTokens() * 20.0) / 1e6, within(1e-9)));
        assertThat(e.currency()).isEqualTo("USD");
    }

    @Test
    void maximumIsAHardCeilingOfAllPossibleCalls() {
        CostEstimate.Estimate e = estimate(90, List.of());
        assertThat(e.maxCalls()).isEqualTo(7);
        assertThat(e.maxOutputTokens()).isEqualTo(6L * StoryGenerator.MAX_TOKENS + CharacterDirector.MAX_TOKENS);
        assertThat(e.maxInputTokens()).isGreaterThan(6 * e.typicalInputTokens());
        assertThat(e.maxCost().orElseThrow()).isGreaterThan(e.typicalCost().orElseThrow() * 10);
    }

    @Test
    void longerVideosAndMoreHistoryCostMore() {
        CostEstimate.Estimate shortVideo = estimate(60, List.of());
        CostEstimate.Estimate longVideo = estimate(180, List.of());
        assertThat(longVideo.typicalOutputTokens()).isGreaterThan(shortVideo.typicalOutputTokens() * 2);
        CostEstimate.Estimate withHistory = estimate(60, List.of("Thema eins", "Thema zwei", "Thema drei"));
        assertThat(withHistory.typicalInputTokens()).isGreaterThan(shortVideo.typicalInputTokens());
    }

    @Test
    void unknownModelHasNoPriceButStillTokens() {
        CostEstimate.Estimate e = CostEstimate.estimate(PRICES, "anthropic", "unbekannt", CATALOG,
                CostEstimate.placeholderRequest("comedy", LengthTarget.of(90), List.of()));
        assertThat(e.typicalCost()).isEmpty();
        assertThat(e.maxCost()).isEmpty();
        assertThat(e.typicalInputTokens()).isPositive();
    }
}
