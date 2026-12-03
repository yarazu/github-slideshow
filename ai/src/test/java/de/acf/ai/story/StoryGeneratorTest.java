package de.acf.ai.story;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.acf.ai.AiException;
import de.acf.ai.anthropic.AnthropicSettings;
import de.acf.ai.anthropic.AnthropicTextProvider;
import de.acf.ai.cost.CostLedger;
import de.acf.ai.cost.PriceTable;
import de.acf.ai.testing.MockAnthropicServer;
import de.acf.ai.testing.TestStories;
import de.acf.core.json.StoryJson;
import de.acf.core.story.Story;
import de.acf.core.task.CancellationToken;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Story-Erzeugung gegen einen Mock-Server (ungetestet gegen die echte API). */
class StoryGeneratorTest {

    private static final StoryCatalog CATALOG = new StoryCatalog("de",
            List.of(new StoryCatalog.Option("max", "Mensch"), new StoryCatalog.Option("nova", "Drohne")),
            List.of(new StoryCatalog.Option("wohnzimmer", "Wohnzimmer"),
                    new StoryCatalog.Option("zukunftsstadt", "Stadt"), new StoryCatalog.Option("zeitamt", "Amt")),
            List.of(new StoryCatalog.Option("portal", "Portal")));

    private MockAnthropicServer server;
    private AnthropicTextProvider provider;
    private CostLedger ledger;
    private final List<String> infos = new ArrayList<>();
    private final List<String> steps = new ArrayList<>();

    @BeforeEach
    void start() throws Exception {
        server = new MockAnthropicServer();
        provider = new AnthropicTextProvider(new AnthropicSettings("sk-ant-test-1234567890abcdef", server.baseUrl(),
                "claude-opus-5-5", Duration.ofSeconds(10), 0, "medium"));
        PriceTable prices = new PriceTable("USD", "test", "2026-12-03", null,
                Map.of("anthropic", Map.of("claude-opus-5-5", new PriceTable.ModelPrice(4.0, 20.0, 5.0, 0.2, null))));
        ledger = new CostLedger(prices);
    }

    @AfterEach
    void stop() {
        provider.close();
        server.close();
    }

    private StoryGenerator generator() {
        return new StoryGenerator(provider, ledger, CATALOG, story -> List.of());
    }

    private final StoryGenerator.Listener listener = new StoryGenerator.Listener() {
        @Override
        public void step(String label) {
            steps.add(label);
        }

        @Override
        public void info(String message) {
            infos.add(message);
        }
    };

    private static DurationMeter meter(double... seconds) {
        Deque<Double> values = new ArrayDeque<>();
        for (double s : seconds) {
            values.add(s);
        }
        return (story, token) -> values.removeFirst();
    }

    private static StoryGenerator.Request request(int seconds) {
        return new StoryGenerator.Request("Ein Roboter lernt Kochen", "comedy", LengthTarget.of(seconds));
    }

    @Test
    void validStoryWithinToleranceNeedsOneCall() throws Exception {
        server.replyMessage(TestStories.valid("Roboterküche", 2), "end_turn", 2000, 1500);
        StoryGenerator.Result result = generator().generate(request(90), meter(88.0), listener,
                CancellationToken.none());

        assertThat(result.story().title()).isEqualTo("Roboterküche");
        assertThat(result.withinTolerance()).isTrue();
        assertThat(result.versions()).hasSize(1);
        assertThat(server.requests()).hasSize(1);
        assertThat(ledger.entries()).hasSize(1);
        assertThat(ledger.totalCost()).isEqualTo((2000 * 4.0 + 1500 * 20.0) / 1e6);

        JsonNode body = new ObjectMapper().readTree(server.requests().get(0).body());
        assertThat(body.get("system").asText()).contains("hook", "einfuehrung", "aufloesung", "abschluss",
                "wohnzimmer", "portal");
        assertThat(body.at("/messages/0/content").toString()).contains("Ein Roboter lernt Kochen", "90 Sekunden");
        assertThat(body.at("/output_config/format/schema/properties/scenes/items/properties/background/enum")
                .toString()).contains("wohnzimmer", "zukunftsstadt", "zeitamt");
    }

    @Test
    void invalidJsonIsRetriedOnceWithErrorHint() throws Exception {
        server.replyMessage("Hier ist deine Geschichte: {kaputt", "end_turn", 100, 50);
        server.replyMessage(TestStories.valid("Zweiter Versuch", 2), "end_turn", 300, 1500);
        StoryGenerator.Result result = generator().generate(request(90), meter(90.0), listener,
                CancellationToken.none());

        assertThat(result.story().title()).isEqualTo("Zweiter Versuch");
        assertThat(server.requests()).hasSize(2);
        JsonNode retry = new ObjectMapper().readTree(server.requests().get(1).body());
        assertThat(retry.get("messages")).hasSize(3);
        assertThat(retry.at("/messages/1/role").asText()).isEqualTo("assistant");
        assertThat(retry.at("/messages/2/content").toString()).contains("Fehler", "JSON");
        assertThat(ledger.entries()).extracting(CostLedger.Entry::purpose)
                .containsExactly("Story-Entwurf", "Story-Entwurf (Korrektur)");
        assertThat(infos).anyMatch(i -> i.contains("frage einmal mit Fehlerhinweis neu an"));
    }

    @Test
    void ruleViolationsAreSentBackAndSecondFailureStops() {
        String unknownBackground = TestStories.valid("Mond", 1).replace("\"zukunftsstadt\"", "\"mondbasis\"");
        StoryGenerator strict = new StoryGenerator(provider, ledger, CATALOG, story -> story.scenes().stream()
                .filter(s -> !CATALOG.backgroundIds().contains(s.background()))
                .map(s -> "Szene " + s.number() + ": unbekannter Hintergrund '" + s.background() + "'").toList());
        server.replyMessage(unknownBackground, "end_turn", 100, 50);
        server.replyMessage(unknownBackground, "end_turn", 100, 50);

        assertThatThrownBy(() -> strict.generate(request(90), meter(90.0), listener, CancellationToken.none()))
                .isInstanceOfSatisfying(AiException.class, e -> {
                    assertThat(e.kind()).isEqualTo(AiException.Kind.INVALID_OUTPUT);
                    assertThat(e.getMessage()).contains("mondbasis");
                });
        assertThat(server.requests()).hasSize(2);
        assertThat(server.requests().get(1).body()).contains("mondbasis");
        assertThat(ledger.entries()).hasSize(2);
    }

    @Test
    void missingBeatsAreRejected() {
        String noResolution = TestStories.valid("Ohne Auflösung", 1).replace("\"aufloesung\"", "\"hoehepunkt\"");
        server.replyMessage(noResolution, "end_turn", 100, 50);
        server.replyMessage(TestStories.valid("Mit Auflösung", 1), "end_turn", 100, 50);
        StoryGenerator.Result result = generator().generate(request(60), meter(62.0), listener,
                CancellationToken.none());
        assertThat(result.story().title()).isEqualTo("Mit Auflösung");
        assertThat(server.requests().get(1).body()).contains("aufloesung");
    }

    @Test
    void truncatedAnswerCountsCostsAndIsRetried() {
        server.replyMessage("{\"schemaVersion\":1,\"title\":\"abgeschn", "max_tokens", 100, 20000);
        server.replyMessage(TestStories.valid("Kürzer", 1), "end_turn", 100, 900);
        StoryGenerator.Result result = generator().generate(request(60), meter(61.0), listener,
                CancellationToken.none());
        assertThat(result.story().title()).isEqualTo("Kürzer");
        assertThat(ledger.outputTokens()).isEqualTo(20900);
    }

    @Test
    void tooShortStoryIsExtendedAndMeasuredAgain() throws Exception {
        server.replyMessage(TestStories.valid("Kurz", 1), "end_turn", 2000, 1000);
        server.replyMessage(TestStories.valid("Länger", 3), "end_turn", 3000, 2000);
        StoryGenerator.Result result = generator().generate(request(120), meter(60.0, 118.0), listener,
                CancellationToken.none());

        assertThat(result.story().title()).isEqualTo("Länger");
        assertThat(result.withinTolerance()).isTrue();
        assertThat(result.versions()).extracting(StoryGenerator.Version::measuredSeconds).containsExactly(60.0, 118.0);
        assertThat(steps).anyMatch(s -> s.contains("Längenkorrektur 1/2 (erweitern)"));
        String revise = new ObjectMapper().readTree(server.requests().get(1).body()).at("/messages/0/content")
                .toString();
        assertThat(revise).contains("60.0 Sekunden", "Erweitere", "\\\"title\\\" : \\\"Kurz\\\"");
    }

    @Test
    void atMostTwoLengthRoundsThenContinueWithWarning() {
        server.replyMessage(TestStories.valid("Lang", 3), "end_turn", 100, 100);
        server.replyMessage(TestStories.valid("Immer noch lang", 3), "end_turn", 100, 100);
        server.replyMessage(TestStories.valid("Noch immer lang", 3), "end_turn", 100, 100);
        StoryGenerator.Result result = generator().generate(request(60), meter(150.0, 120.0, 100.0), listener,
                CancellationToken.none());

        assertThat(server.requests()).hasSize(3);
        assertThat(result.withinTolerance()).isFalse();
        assertThat(result.versions()).hasSize(3);
        assertThat(steps).anyMatch(s -> s.contains("(kürzen)"));
        assertThat(infos).anyMatch(i -> i.contains("außerhalb"));
    }

    @Test
    void lengthTargetUsesFifteenPercentButNeverBelowSixtySeconds() {
        LengthTarget ninety = LengthTarget.of(90);
        assertThat(ninety.lower()).isEqualTo(76.5);
        assertThat(ninety.upper()).isEqualTo(103.5, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(ninety.accepts(77)).isTrue();
        assertThat(ninety.accepts(104)).isFalse();
        assertThat(LengthTarget.of(60).lower()).isEqualTo(60);
        assertThatThrownBy(() -> LengthTarget.of(30)).hasMessageContaining("zwischen 60 und 180");
        assertThatThrownBy(() -> LengthTarget.of(181)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void codeFenceAroundJsonIsTolerated() {
        String json = TestStories.valid("Fence", 1);
        Story story = StoryJson.parse(StoryGenerator.stripCodeFence("```json\n" + json + "\n```"));
        assertThat(story.title()).isEqualTo("Fence");
    }
}
