package de.acf.render.workflow;

import de.acf.ai.anthropic.AnthropicSettings;
import de.acf.ai.cost.PriceTable;
import de.acf.ai.testing.MockAnthropicServer;
import de.acf.audio.ToolPaths;
import de.acf.core.json.StoryJson;
import de.acf.core.task.CancellationToken;
import de.acf.persistence.Database;
import de.acf.persistence.ProjectRepository;
import de.acf.persistence.RunRepository;
import de.acf.persistence.RunStatus;
import de.acf.persistence.StoryRepository;
import de.acf.persistence.StorySource;
import de.acf.persistence.TopicCheck;
import de.acf.persistence.VideoRepository;
import de.acf.render.VideoPipeline;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class VideoWorkflowTest {

    /** Kurze Geschichte (eine Szene, zwei Zeilen), damit der echte Lauf nur Sekunden dauert. */
    static final String SHORT_STORY = """
            {
              "schemaVersion": 1, "title": "Kurztest", "language": "de",
              "characters": [ {"id": "max", "name": "Max", "preset": "max"} ],
              "scenes": [ { "number": 1, "background": "wohnzimmer", "camera": "static",
                "characters": [ {"id": "max", "position": 0.5} ],
                "lines": [ {"speaker": "max", "text": "Hallo, das ist ein kurzer Test.", "action": "gesture"},
                           {"speaker": "max", "text": "Und schon vorbei.", "emotion": "happy"} ] } ]
            }
            """;

    @TempDir
    Path dir;
    private Database db;

    @BeforeEach
    void open() {
        db = Database.open(dir.resolve("acf.db"));
    }

    @AfterEach
    void close() {
        db.close();
    }

    private static Path root() {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("samples/story-zukunft.json"))) {
            root = root.getParent();
        }
        return root;
    }

    private static ToolPaths tools() {
        Path root = root();
        try {
            return ToolPaths.resolve(new ToolPaths.Overrides(null, null, root.resolve("tools/piper/piper"),
                    root.resolve("tools/voices")), root.resolve("tools"), System.getenv());
        } catch (RuntimeException e) {
            assumeTrue(false, "FFmpeg/Piper nicht installiert (bash scripts/setup-cloud.sh): " + e.getMessage());
            return null;
        }
    }

    private VideoWorkflow.Request request(VideoWorkflow.Source source, String topic, Path storyFile) {
        return new VideoWorkflow.Request(source, ProjectRepository.DEFAULT, topic, "comedy", 90, storyFile,
                dir.resolve("out"), VideoPipeline.Settings.defaults(), TopicCheck.DEFAULT_THRESHOLD, false, 20);
    }

    /** Merkt sich alle Ereignisse in Reihenfolge. */
    static class Recording implements VideoWorkflow.Listener {
        final List<String> events = new ArrayList<>();

        @Override
        public synchronized void progress(VideoPipeline.Step step, int done, int total) {
            String event = "schritt:" + step;
            if (events.isEmpty() || !events.get(events.size() - 1).equals(event)) {
                events.add(event);
            }
        }

        @Override
        public synchronized void info(String message) {
        }

        @Override
        public synchronized void runStarted(long runId) {
            events.add("lauf:" + runId);
        }

        @Override
        public synchronized void duplicates(List<TopicCheck.Match> matches, boolean proceeding) {
            events.add("dublette:" + matches.size() + ":" + proceeding);
        }

        @Override
        public synchronized void renderStarting(Path storyFile) {
            events.add("rendern");
        }
    }

    @Test
    void storyFileBecomesAVideoAndEveryStepIsRecorded() throws Exception {
        ToolPaths tools = tools();
        Path story = Files.writeString(dir.resolve("kurz.json"), SHORT_STORY);
        Recording listener = new Recording();

        VideoWorkflow.Result result = new VideoWorkflow(db, tools, Clock.systemUTC())
                .run(request(VideoWorkflow.Source.FILE, null, story), null, listener, new CancellationToken());

        // Kurze Story: Video entsteht, die Mindestlänge (60 s) der QA wird bewusst nicht erreicht.
        assertThat(result.outcome()).as(result.error()).isEqualTo(VideoWorkflow.Outcome.QA_FAILED);
        assertThat(result.video().video()).exists();
        assertThat(result.error()).contains("QA-Prüfung nicht bestanden");
        assertThat(listener.events).containsExactly("lauf:1", "rendern", "schritt:CHECK", "schritt:SPEECH",
                "schritt:FRAMES", "schritt:QA");
        assertThat(new RunRepository(db).find(1).orElseThrow().status()).isEqualTo(RunStatus.QA_FAILED);
        assertThat(new RunRepository(db).steps(1)).hasSize(4);
        assertThat(new VideoRepository(db).forRun(1)).singleElement()
                .satisfies(v -> assertThat(v.label()).isEqualTo(VideoPipeline.OFFLINE_NOTE));
    }

    @Test
    void cancellingStopsTheRunAndRecordsIt() throws Exception {
        ToolPaths tools = tools();
        CancellationToken token = new CancellationToken();
        VideoWorkflow.Listener cancelOnFrames = new Recording() {
            @Override
            public synchronized void progress(VideoPipeline.Step step, int done, int total) {
                if (step == VideoPipeline.Step.FRAMES && done > 0) {
                    token.cancel();
                }
            }
        };
        Instant started = Instant.now();
        VideoWorkflow.Result result = new VideoWorkflow(db, tools, Clock.systemUTC())
                .run(request(VideoWorkflow.Source.SAMPLE, "Ein Test", null), null, cancelOnFrames, token);

        assertThat(result.outcome()).as(result.error()).isEqualTo(VideoWorkflow.Outcome.CANCELLED);
        assertThat(Duration.between(started, Instant.now())).isLessThan(Duration.ofSeconds(90));
        assertThat(dir.resolve("out/video.mp4")).doesNotExist();
        assertThat(ProcessHandle.current().descendants().filter(p -> p.info().command().orElse("").contains("ffmpeg"))
                .filter(ProcessHandle::isAlive).count()).as("kein FFmpeg-Prozess mehr").isZero();
        assertThat(new RunRepository(db).find(result.runId()).orElseThrow().status()).isEqualTo(RunStatus.CANCELLED);
        assertThat(new StoryRepository(db).forRun(result.runId())).singleElement()
                .satisfies(s -> assertThat(s.source()).isEqualTo(StorySource.SAMPLE));
    }

    @Test
    void duplicateTopicStopsBeforeAnyRunOrRequest() throws Exception {
        long project = new ProjectRepository(db).idFor(ProjectRepository.DEFAULT, Instant.now());
        new StoryRepository(db).save(project, null, StorySource.AI, "Ein Roboter lernt Kochen",
                StoryJson.read(root().resolve("samples/story-zukunft.json")), "{}", 90.0, Instant.now());
        Recording listener = new Recording();
        try (MockAnthropicServer server = new MockAnthropicServer()) {
            VideoWorkflow.AiConfig ai = new VideoWorkflow.AiConfig(
                    new AnthropicSettings("sk-ant-test-abcdefghijklmnop", server.baseUrl(), "claude-opus-5-5",
                            Duration.ofSeconds(5), 0, "medium"),
                    new PriceTable("USD", "test", "2026-12-03", null, Map.of()));
            VideoWorkflow.Result result = new VideoWorkflow(db, null, Clock.systemUTC())
                    .run(request(VideoWorkflow.Source.AI, "ein roboter lernt kochen!", null), ai, listener,
                            new CancellationToken());
            assertThat(result.outcome()).isEqualTo(VideoWorkflow.Outcome.DUPLICATE);
            assertThat(result.duplicates()).singleElement().satisfies(m -> assertThat(m.exact()).isTrue());
            assertThat(result.runId()).isNull();
            assertThat(server.requests()).isEmpty();
        }
        assertThat(listener.events).containsExactly("dublette:1:false");
        assertThat(new RunRepository(db).list(10)).isEmpty();
    }

    @Test
    void invalidRequestsAreRejectedWithClearMessages() {
        VideoWorkflow workflow = new VideoWorkflow(db, null, Clock.systemUTC());
        Recording listener = new Recording();
        assertThat(workflow.run(request(VideoWorkflow.Source.AI, " ", null), null, listener, new CancellationToken()))
                .satisfies(r -> {
                    assertThat(r.outcome()).isEqualTo(VideoWorkflow.Outcome.INPUT_ERROR);
                    assertThat(r.error()).containsIgnoringCase("thema");
                });
        assertThat(workflow.run(request(VideoWorkflow.Source.FILE, null, null), null, listener,
                new CancellationToken()).error()).isEqualTo("Bitte eine Story-Datei auswählen.");
        assertThat(workflow.run(request(VideoWorkflow.Source.AI, "Ein neues Thema", null), null, listener,
                new CancellationToken())).satisfies(r -> {
                    assertThat(r.outcome()).isEqualTo(VideoWorkflow.Outcome.AI_ERROR);
                    assertThat(r.error()).contains("Kein Anthropic-API-Schlüssel");
                });
        assertThat(listener.events).isEmpty();
    }

    @Test
    void customFigureFromTheDatabaseIsRenderedAndItsVersionRecorded() throws Exception {
        ToolPaths tools = tools();
        de.acf.core.character.CharacterPreset lena = de.acf.core.character.CharacterPresets.builtIn("max")
                .copyAs("lena", "Lena");
        new de.acf.persistence.CharacterPresetRepository(db).save(lena,
                de.acf.persistence.CharacterPresetRepository.Origin.STUDIO, Instant.now());
        Path story = Files.writeString(dir.resolve("lena.json"), SHORT_STORY.replace("\"preset\": \"max\"",
                "\"preset\": \"lena\""));

        VideoWorkflow.Result result = new VideoWorkflow(db, tools, Clock.systemUTC())
                .run(request(VideoWorkflow.Source.FILE, null, story), null, new Recording(), new CancellationToken());

        assertThat(result.outcome()).as(result.error()).isEqualTo(VideoWorkflow.Outcome.QA_FAILED);
        assertThat(Files.readString(result.video().report())).contains("Figuren:    Lena (lena, Version 1)");
        long storyId = new StoryRepository(db).forRun(result.runId()).get(0).id();
        assertThat(new StoryRepository(db).characters(storyId)).singleElement().satisfies(c -> {
            assertThat(c.preset()).isEqualTo("lena");
            assertThat(c.presetVersion()).isEqualTo(1);
        });
    }

    @Test
    void storyFileWithAnUnknownFigureIsRejectedClearly() throws Exception {
        Path story = Files.writeString(dir.resolve("otto.json"), SHORT_STORY.replace("\"preset\": \"max\"",
                "\"preset\": \"otto\""));
        VideoWorkflow.Result result = new VideoWorkflow(db, null, Clock.systemUTC())
                .run(request(VideoWorkflow.Source.FILE, null, story), null, new Recording(), new CancellationToken());
        assertThat(result.outcome()).isEqualTo(VideoWorkflow.Outcome.INPUT_ERROR);
        assertThat(result.error()).contains("Die Figur 'otto' gibt es nicht");
    }

    @Test
    void aiStoryCanOrderANewFigureWhichIsSavedForLaterVideos() throws Exception {
        ToolPaths tools = tools();
        String story = de.acf.ai.testing.TestStories.valid("Omas Roboter", 1)
                .replace("{\"id\":\"nova\",\"name\":\"NOVA\",\"preset\":\"nova\"}",
                        "{\"id\":\"nova\",\"name\":\"Oma Hilde\",\"preset\":\"neu\"}").strip();
        String draft = story.substring(0, story.length() - 1) + ",\"newCharacters\":[{\"castId\":\"nova\","
                + "\"description\":\"ältere Dame mit Dutt\"}]}";
        String design = """
                {"figures":[{"castId":"nova","name":"Oma Hilde","description":"Ältere Dame","personality":"streng",
                  "body":"sturdy","age":"senior","hairStyle":"bun","top":"sweater","bottom":"skirt","voice":"kerstin",
                  "colors":{"skin":"#F1C7A8","hair":"#C9C9C9","top":"#8E44AD","bottom":"#34495E","shoes":"#5D4037",
                            "eyes":"#3B6EA5"}}]}
                """;
        String revised = de.acf.ai.testing.TestStories.valid("Omas Roboter", 1)
                .replace("{\"id\":\"nova\",\"name\":\"NOVA\",\"preset\":\"nova\"}",
                        "{\"id\":\"nova\",\"name\":\"Oma Hilde\",\"preset\":\"oma-hilde\"}");
        CancellationToken token = new CancellationToken();
        Recording listener = new Recording() {
            @Override
            public synchronized void renderStarting(Path storyFile) {
                token.cancel();
            }
        };
        try (MockAnthropicServer server = new MockAnthropicServer()) {
            server.replyMessage(draft, "end_turn", 3000, 2000);
            server.replyMessage(design, "end_turn", 800, 300);
            server.replyMessage(revised, "end_turn", 3000, 2000);
            server.replyMessage(revised, "end_turn", 3000, 2000);
            VideoWorkflow.AiConfig ai = new VideoWorkflow.AiConfig(
                    new AnthropicSettings("sk-ant-test-abcdefghijklmnop", server.baseUrl(), "claude-opus-5-5",
                            Duration.ofSeconds(5), 0, "medium"),
                    new PriceTable("USD", "test", "2026-12-11", null, Map.of()));
            VideoWorkflow.Result result = new VideoWorkflow(db, tools, Clock.systemUTC())
                    .run(new VideoWorkflow.Request(VideoWorkflow.Source.AI, ProjectRepository.DEFAULT,
                            "Oma bekommt einen Roboter", "comedy", 60, null, dir.resolve("ki"),
                            VideoPipeline.Settings.defaults(), TopicCheck.DEFAULT_THRESHOLD, false, 0), ai, listener,
                            token);

            assertThat(result.outcome()).as(result.error()).isEqualTo(VideoWorkflow.Outcome.CANCELLED);
            assertThat(server.requests()).hasSize(4);
        }
        var stored = new de.acf.persistence.CharacterPresetRepository(db).find("oma-hilde").orElseThrow();
        assertThat(stored.origin()).isEqualTo(de.acf.persistence.CharacterPresetRepository.Origin.AI);
        assertThat(stored.preset().voice()).isEqualTo("kerstin");
        assertThat(Files.readString(dir.resolve("ki/story.json"))).contains("\"preset\" : \"oma-hilde\"");
    }
}
