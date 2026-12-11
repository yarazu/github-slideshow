package de.acf.ai.story;

import de.acf.ai.anthropic.AnthropicSettings;
import de.acf.ai.anthropic.AnthropicTextProvider;
import de.acf.ai.cost.CostLedger;
import de.acf.ai.cost.PriceTable;
import de.acf.ai.testing.MockAnthropicServer;
import de.acf.ai.testing.TestStories;
import de.acf.core.character.AgeGroup;
import de.acf.core.character.BodyType;
import de.acf.core.character.CharacterLibrary;
import de.acf.core.character.CharacterPreset;
import de.acf.core.character.CharacterPresets;
import de.acf.core.character.HairStyle;
import de.acf.core.character.TopStyle;
import de.acf.core.story.CastMember;
import de.acf.core.task.CancellationToken;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CharacterDirectorTest {

    private static final StoryCatalog BASE = new StoryCatalog("de", List.of(),
            List.of(new StoryCatalog.Option("wohnzimmer", "Wohnzimmer"),
                    new StoryCatalog.Option("zukunftsstadt", "Stadt")),
            List.of(new StoryCatalog.Option("portal", "Portal")));

    /** Story, in der NOVA durch eine neue Figur „Oma Hilde“ ersetzt ist. */
    static String storyWithNewFigure(boolean withDescription) {
        String story = TestStories.valid("Omas Roboter", 2)
                .replace("{\"id\":\"nova\",\"name\":\"NOVA\",\"preset\":\"nova\"}",
                        "{\"id\":\"nova\",\"name\":\"Oma Hilde\",\"preset\":\"neu\"}");
        if (!withDescription) {
            return story;
        }
        String trimmed = story.strip();
        return trimmed.substring(0, trimmed.length() - 1) + ",\"newCharacters\":[{\"castId\":\"nova\","
                + "\"description\":\"ältere Dame mit grauem Dutt und Strickjacke, streng aber herzlich\"}]}";
    }

    static final String DESIGN = """
            {"figures":[{"castId":"nova","name":"Oma Hilde","description":"Ältere Dame mit grauem Dutt",
              "personality":"streng, herzlich","body":"sturdy","age":"senior","hairStyle":"bun","top":"sweater",
              "bottom":"skirt","voice":"kerstin",
              "colors":{"skin":"#F1C7A8","hair":"#C9C9C9","top":"#8E44AD","bottom":"#34495E","shoes":"#5D4037",
                        "eyes":"#3B6EA5"}}]}
            """;

    private MockAnthropicServer server;
    private AnthropicTextProvider provider;
    private CostLedger ledger;
    private final List<CharacterPreset> stored = new ArrayList<>();
    private final List<String> infos = new ArrayList<>();
    private final StoryGenerator.Listener listener = new StoryGenerator.Listener() {
        @Override
        public void step(String label) {
            infos.add("SCHRITT " + label);
        }

        @Override
        public void info(String message) {
            infos.add(message);
        }
    };

    @BeforeEach
    void start() throws Exception {
        server = new MockAnthropicServer();
        provider = new AnthropicTextProvider(new AnthropicSettings("sk-ant-test-1234567890abcdef", server.baseUrl(),
                "claude-opus-5-5", Duration.ofSeconds(10), 0, "medium"));
        ledger = new CostLedger(new PriceTable("USD", "test", "2026-12-11", null,
                Map.of("anthropic", Map.of("claude-opus-5-5", new PriceTable.ModelPrice(4.0, 20.0, 5.0, 0.2, null)))));
    }

    @AfterEach
    void stop() {
        provider.close();
        server.close();
    }

    private CharacterDirector director(CharacterLibrary library) {
        return new CharacterDirector(provider, ledger, library, List.of("thorsten", "kerstin"),
                preset -> {
                    CharacterPreset saved = preset.withVersion(1);
                    stored.add(saved);
                    return saved;
                });
    }

    private StoryGenerator generator(CharacterDirector director, List<de.acf.core.story.Story> checked) {
        return new StoryGenerator(provider, ledger, BASE.withCharacters(director.options()), story -> {
            checked.add(story);
            return story.characters().stream().filter(c -> director.library().find(c.preset()).isEmpty())
                    .map(c -> "unbekannte Figur " + c.preset()).toList();
        }, director);
    }

    private static StoryGenerator.Request request() {
        return new StoryGenerator.Request("Oma bekommt einen Roboter", "comedy", LengthTarget.of(90));
    }

    @Test
    void missingFigureIsDesignedInOneExtraCallAndSaved() throws Exception {
        server.replyMessage(storyWithNewFigure(true), "end_turn", 3000, 2000);
        server.replyMessage(DESIGN, "end_turn", 800, 400);
        CharacterDirector director = director(CharacterLibrary.builtIns());
        List<de.acf.core.story.Story> checked = new ArrayList<>();

        StoryGenerator.Result result = generator(director, checked).generate(request(), (s, t) -> 90.0, listener,
                CancellationToken.none());

        assertThat(server.requests()).hasSize(2);
        assertThat(server.requests().get(0).body()).contains("\"neu\"", "newCharacters");
        assertThat(server.requests().get(1).body()).contains("Du gestaltest Figuren", "Oma Hilde", "ältere Dame",
                "\"kerstin\"");
        assertThat(stored).singleElement().satisfies(p -> {
            assertThat(p.id()).isEqualTo("oma-hilde");
            assertThat(p.age()).isEqualTo(AgeGroup.SENIOR);
            assertThat(p.body()).isEqualTo(BodyType.STURDY);
            assertThat(p.hairStyle()).isEqualTo(HairStyle.BUN);
            assertThat(p.top()).isEqualTo(TopStyle.SWEATER);
            assertThat(p.voice()).isEqualTo("kerstin");
            assertThat(p.color("hair")).isEqualTo("#C9C9C9");
        });
        assertThat(result.story().characters()).extracting(CastMember::preset).containsExactly("max", "oma-hilde");
        assertThat(checked).allSatisfy(s -> assertThat(s.characters()).extracting(CastMember::preset)
                .doesNotContain(CharacterDirector.NEW));
        assertThat(director.library().get("oma-hilde").name()).isEqualTo("Oma Hilde");
        assertThat(ledger.entries()).extracting(CostLedger.Entry::purpose)
                .containsExactly("Story-Entwurf", "Neue Figuren gestalten");
        assertThat(infos).anySatisfy(i -> assertThat(i).startsWith("Neue Figur angelegt: Oma Hilde"));
    }

    @Test
    void existingFigureWithTheSameNameIsReusedWithoutDesignCall() throws Exception {
        CharacterPreset hilde = CharacterPresets.builtIn("max").copyAs("hilde", "Oma Hilde");
        server.replyMessage(storyWithNewFigure(true), "end_turn", 3000, 2000);
        CharacterDirector director = director(CharacterLibrary.of(List.of(hilde)));

        StoryGenerator.Result result = generator(director, new ArrayList<>()).generate(request(), (s, t) -> 90.0,
                listener, CancellationToken.none());

        assertThat(server.requests()).hasSize(1);
        assertThat(stored).isEmpty();
        assertThat(result.story().characters()).extracting(CastMember::preset).containsExactly("max", "hilde");
        assertThat(infos).anySatisfy(i -> assertThat(i).contains("Vorhandene Figur passt"));
    }

    @Test
    void newFigureWithoutDescriptionIsSentBackForCorrection() throws Exception {
        server.replyMessage(storyWithNewFigure(false), "end_turn", 3000, 2000);
        server.replyMessage(storyWithNewFigure(true), "end_turn", 3500, 2000);
        server.replyMessage(DESIGN, "end_turn", 800, 400);
        CharacterDirector director = director(CharacterLibrary.builtIns());

        StoryGenerator.Result result = generator(director, new ArrayList<>()).generate(request(), (s, t) -> 90.0,
                listener, CancellationToken.none());

        assertThat(server.requests()).hasSize(3);
        assertThat(server.requests().get(1).body()).contains("fehlt eine Beschreibung");
        assertThat(result.story().characters()).extracting(CastMember::preset).contains("oma-hilde");
    }

    @Test
    void correctionRoundsKnowTheNewlyCreatedFigure() throws Exception {
        server.replyMessage(storyWithNewFigure(true), "end_turn", 3000, 2000);
        server.replyMessage(DESIGN, "end_turn", 800, 400);
        server.replyMessage(TestStories.valid("Omas Roboter", 3).replace(
                "{\"id\":\"nova\",\"name\":\"NOVA\",\"preset\":\"nova\"}",
                "{\"id\":\"nova\",\"name\":\"Oma Hilde\",\"preset\":\"oma-hilde\"}"), "end_turn", 4000, 2500);
        CharacterDirector director = director(CharacterLibrary.builtIns());
        java.util.Deque<Double> lengths = new java.util.ArrayDeque<>(List.of(50.0, 90.0));

        StoryGenerator.Result result = generator(director, new ArrayList<>()).generate(request(),
                (s, t) -> lengths.removeFirst(), listener, CancellationToken.none());

        assertThat(server.requests()).hasSize(3);
        assertThat(server.requests().get(2).body()).contains("\"oma-hilde\"");
        assertThat(result.story().characters()).extracting(CastMember::preset).containsExactly("max", "oma-hilde");
        assertThat(stored).hasSize(1);
    }

    @Test
    void invalidValuesFromTheModelFallBackToSafeDefaults() {
        CharacterDirector director = director(CharacterLibrary.builtIns());
        List<CharacterPreset> presets = director.parse("""
                {"figures":[{"castId":"kid","name":"Lotta","body":"riesig","age":"child","hairStyle":"irokese",
                  "top":"hoodie","bottom":"jeans","voice":"darth","colors":{"skin":"rosa","hair":"#ff0000"}}]}
                """, List.of(new CastMember("kid", "Lotta", CharacterDirector.NEW)), Set.of("max"));
        assertThat(presets).singleElement().satisfies(p -> {
            assertThat(p.id()).isEqualTo("lotta");
            assertThat(p.body()).isEqualTo(BodyType.AVERAGE);
            assertThat(p.age()).isEqualTo(AgeGroup.CHILD);
            assertThat(p.hairStyle()).isEqualTo(HairStyle.SHORT);
            assertThat(p.voice()).isEqualTo("thorsten");
            assertThat(p.color("hair")).isEqualTo("#FF0000");
            assertThat(p.colors()).containsKeys(CharacterPreset.HUMAN_COLORS.toArray(String[]::new));
            assertThat(p.subtitleColor()).isNotEqualTo(CharacterPresets.builtIn("max").subtitleColor());
        });
    }

    @Test
    void moreThanTwoNewFiguresAreRejected() {
        CharacterDirector director = director(CharacterLibrary.builtIns());
        de.acf.core.story.Story story = de.acf.core.json.StoryJson.parse(TestStories.valid("X", 1));
        List<CastMember> cast = List.of(new CastMember("a", "A", "neu"), new CastMember("b", "B", "neu"),
                new CastMember("c", "C", "neu"));
        de.acf.core.story.Story many = new de.acf.core.story.Story(1, "x", "X", "de", "comedy", "", cast,
                story.scenes());
        CharacterDirector.Casting casting = director.cast(many, List.of(new CharacterDirector.Wish("a", null, "x"),
                new CharacterDirector.Wish("b", null, "y"), new CharacterDirector.Wish("c", null, "z")), listener,
                CancellationToken.none());
        assertThat(casting.errors()).anySatisfy(e -> assertThat(e).contains("Höchstens 2 neue Figuren"));
        assertThat(server.requests()).isEmpty();
    }
}
