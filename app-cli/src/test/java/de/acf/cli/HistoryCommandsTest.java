package de.acf.cli;

import de.acf.ai.key.ApiKeys;
import de.acf.ai.testing.MockAnthropicServer;
import de.acf.core.json.StoryJson;
import de.acf.core.story.Story;
import de.acf.persistence.ApiCallRepository;
import de.acf.persistence.Database;
import de.acf.persistence.ProjectRepository;
import de.acf.persistence.RunJournal;
import de.acf.persistence.RunKind;
import de.acf.persistence.RunRepository;
import de.acf.persistence.RunStatus;
import de.acf.persistence.StoryRepository;
import de.acf.persistence.StorySource;
import de.acf.persistence.VideoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** {@code acf videos …}, {@code acf laeufe …} und die Dublettenprüfung von {@code acf generieren}. */
class HistoryCommandsTest {

    private final TestConsole console = new TestConsole();

    @TempDir
    Path dir;

    /** Ein gespeicherter Lauf mit Story, zwei KI-Aufrufen und Video (Dateien liegen unter {@code dir/out}). */
    private record Seeded(long runId, long storyId, long videoId, Path video, Path subtitles) {
    }

    private Seeded seed(String topic) throws Exception {
        Path out = dir.resolve("out");
        Files.createDirectories(out);
        Path video = out.resolve("video.mp4");
        Path subtitles = out.resolve("video.srt");
        Files.writeString(video, "kein echtes Video, nur Testdatei");
        Files.writeString(subtitles, "1\n00:00:00,000 --> 00:00:01,000\nHallo\n");
        Story story = StoryJson.read(TestConsole.repoRoot().resolve("samples/story-zukunft.json"));
        try (Database db = Database.open(console.database)) {
            Instant now = Instant.now();
            long project = new ProjectRepository(db).idFor(ProjectRepository.DEFAULT, now);
            RunJournal journal = RunJournal.start(new RunRepository(db), new RunRepository.NewRun(project,
                    RunKind.TOPIC, topic, "comedy", 90, null, out), Clock.systemUTC());
            journal.step("Story-Entwurf mit Claude");
            new ApiCallRepository(db).save(new ApiCallRepository.ApiCall(journal.runId(), "anthropic",
                    "claude-opus-5-5", "Story-Entwurf", 2000, 1500, 0, 0, null, 12.5, 0.0475, "USD"), now);
            new ApiCallRepository(db).save(new ApiCallRepository.ApiCall(journal.runId(), "anthropic",
                    "claude-opus-5-5", "Längenkorrektur 1", 1000, 500, 0, 0, null, 4.0, 0.0175, "USD"), now);
            journal.step("Bilder rendern und kodieren");
            long storyId = new StoryRepository(db).save(project, journal.runId(), StorySource.AI, topic, story,
                    StoryJson.toJson(story), 91.2, now);
            long videoId = new VideoRepository(db).save(new VideoRepository.NewVideo(journal.runId(), storyId, video,
                    subtitles, 91.4, 1080, 1920, 30, 12_300_000, true, de.acf.render.workflow.VideoWorkflow.AI_LABEL), now);
            journal.finish(RunStatus.SUCCEEDED, null);
            return new Seeded(journal.runId(), storyId, videoId, video, subtitles);
        }
    }

    @Test
    void emptyHistoryIsReportedPlainly() {
        assertThat(console.run("videos", "liste")).isZero();
        assertThat(console.run("laeufe", "liste")).isZero();
        assertThat(console.output()).contains("Noch keine Videos gespeichert", "Noch keine Läufe gespeichert");
        assertThat(console.database).exists();
    }

    @Test
    void videosAreListedWithFileState() throws Exception {
        Seeded seeded = seed("Ein Roboter lernt Kochen");
        assertThat(console.run("videos", "liste")).isZero();
        assertThat(console.output()).contains("Max und die Zukunft", "91,4 s", "ok", seeded.video().toString(),
                "vorhanden", "1 Video(s)");

        Files.delete(seeded.video());
        assertThat(console.run("videos", "liste", "--projekt", "Anderes")).isZero();
        assertThat(console.run("videos", "liste", "--projekt", "Standard")).isZero();
        assertThat(console.output()).contains("Keine Videos im Projekt \"Anderes\"", "Datei fehlt");
    }

    @Test
    void deletingAsksAndKeepsEverythingWhenNotConfirmed() throws Exception {
        Seeded seeded = seed("Ein Roboter lernt Kochen");
        console.lines.add("n");
        assertThat(console.run("videos", "loeschen", String.valueOf(seeded.videoId()))).isZero();
        assertThat(console.output()).contains("Wirklich löschen? [j/N]", "Nicht gelöscht.");
        assertThat(seeded.video()).exists();
        assertThat(seeded.subtitles()).exists();
        try (Database db = Database.open(console.database)) {
            assertThat(new VideoRepository(db).find(seeded.videoId())).isPresent();
        }
    }

    @Test
    void deletingRemovesFilesAndEntryButKeepsRunAndStory() throws Exception {
        Seeded seeded = seed("Ein Roboter lernt Kochen");
        console.lines.add("j");
        assertThat(console.run("videos", "loeschen", String.valueOf(seeded.videoId()))).isZero();
        assertThat(console.output()).contains("Gelöscht: Video " + seeded.videoId() + " mit 2 Datei(en)");
        assertThat(seeded.video()).doesNotExist();
        assertThat(seeded.subtitles()).doesNotExist();
        try (Database db = Database.open(console.database)) {
            assertThat(new VideoRepository(db).find(seeded.videoId())).isEmpty();
            assertThat(new StoryRepository(db).find(seeded.storyId())).isPresent();
            assertThat(new RunRepository(db).find(seeded.runId())).isPresent();
        }
        assertThat(console.run("videos", "loeschen", String.valueOf(seeded.videoId()), "--ja"))
                .isEqualTo(Main.INPUT_ERROR);
        assertThat(console.output()).contains("gibt es nicht");
    }

    @Test
    void deletingAnOverwrittenVideoKeepsTheNewerFile() throws Exception {
        Seeded older = seed("Ein Roboter lernt Kochen");
        Seeded newer = seed("Die Katze fliegt zum Mond");
        assertThat(console.run("videos", "loeschen", String.valueOf(older.videoId()), "--ja")).isZero();
        assertThat(console.output()).contains("bleibt erhalten", "nur Datenbank-Eintrag")
                .doesNotContain("Wirklich löschen?");
        assertThat(newer.video()).exists();
    }

    @Test
    void runDetailsShowStepsStoryApiCallsAndVideo() throws Exception {
        Seeded seeded = seed("Ein Roboter lernt Kochen");
        assertThat(console.run("laeufe", "liste")).isZero();
        assertThat(console.output()).contains("Video aus Thema", "Ein Roboter lernt Kochen", "erfolgreich");

        assertThat(console.run("laeufe", "zeigen", String.valueOf(seeded.runId()))).isZero();
        assertThat(console.output()).contains("Lauf " + seeded.runId() + " – Video aus Thema", "Projekt:     Standard",
                "Genre:       comedy, Ziellänge 90 s", "Schritte:", "1. Story-Entwurf mit Claude",
                "2. Bilder rendern und kodieren", "Story " + seeded.storyId() + ": \"Max und die Zukunft\" (KI)",
                "gemessen 91,2 s", "Figuren:", "KI-Aufrufe:", "Längenkorrektur 1",
                "Summe: 2 Aufruf(e), 3000 Tokens ein, 2000 Tokens aus, 0.0650 USD", "Video " + seeded.videoId(),
                "1080x1920, 30 fps, 12,3 MB, QA bestanden");

        assertThat(console.run("laeufe", "zeigen", "999")).isEqualTo(Main.INPUT_ERROR);
        assertThat(console.output()).contains("Einen Lauf mit der ID 999 gibt es nicht");
    }

    @Test
    void unreadableDatabaseIsAClearError() throws Exception {
        Files.writeString(console.database, "keine Datenbank ".repeat(100));
        assertThat(console.run("videos", "liste")).isEqualTo(Main.RUNTIME_ERROR);
        assertThat(console.output()).contains("FEHLER in der Verlaufsdatenbank", "konnte nicht eingerichtet werden");
    }

    // ------------------------------------------------------------------ generieren

    private Path piper() {
        Path piper = TestConsole.repoRoot().resolve("tools/piper/piper");
        assumeTrue(Files.isExecutable(piper), "Piper nicht installiert (bash scripts/setup-cloud.sh)");
        return piper;
    }

    private int generate(MockAnthropicServer server, String topic, String... extra) {
        Path root = TestConsole.repoRoot();
        console.environment.put(ApiKeys.ANTHROPIC_ENV, "sk-ant-test-abcdefghijklmnop");
        String[] base = {"generieren", "--thema", topic, dir.resolve("neu").toString(),
                "--api-url", server.baseUrl(), "--api-wiederholungen", "0",
                "--preise", root.resolve("config/preise.json").toString(),
                "--piper", piper().toString(), "--voices", root.resolve("tools/voices").toString()};
        String[] args = new String[base.length + extra.length];
        System.arraycopy(base, 0, args, 0, base.length);
        System.arraycopy(extra, 0, args, base.length, extra.length);
        return console.run(args);
    }

    @Test
    void similarTopicIsRejectedBeforeAnyRequestToClaude() throws Exception {
        seed("Ein Roboter lernt Kochen");
        try (MockAnthropicServer server = new MockAnthropicServer()) {
            assertThat(generate(server, "ein Robotter lernt kochen")).isEqualTo(Main.INPUT_ERROR);
            assertThat(server.requests()).isEmpty();
        }
        assertThat(console.output()).contains("ÄHNLICHES THEMA", "\"Ein Roboter lernt Kochen\"", "Ähnlichkeit",
                "nichts an Claude gesendet", "--trotzdem");
        try (Database db = Database.open(console.database)) {
            assertThat(new RunRepository(db).list(10)).as("abgelehnt: kein neuer Lauf").hasSize(1);
        }
    }

    @Test
    void earlierTopicsGoIntoThePromptAndTheFailedRunIsTraceable() throws Exception {
        seed("Ein Roboter lernt Kochen");
        try (MockAnthropicServer server = new MockAnthropicServer()) {
            server.replyMessage("kein json", "end_turn", 1000, 200);
            server.replyMessage("immer noch kein json", "end_turn", 1200, 300);
            assertThat(generate(server, "Ein Roboter lernt Kochen", "--trotzdem", "--projekt", "Kanal B"))
                    .isEqualTo(Main.AI_ERROR);
            assertThat(server.requests()).hasSize(2);
            assertThat(server.requests().get(0).body()).contains("NICHT WIEDERHOLEN", "Ein Roboter lernt Kochen");
        }
        assertThat(console.output()).contains("gleiches Thema", "--trotzdem gesetzt",
                "1 frühere(s) Thema/Themen", "Verlauf: gespeichert als Lauf 2");

        // Neuer Prozess-Zustand: nur aus der Datenbank nachvollziehen
        assertThat(console.run("laeufe", "zeigen", "2")).isEqualTo(Main.OK);
        assertThat(console.output()).contains("Projekt:     Kanal B", "Status:      fehlgeschlagen",
                "Fehler:      Story-Erzeugung:", "Story-Entwurf mit Anthropic Claude (claude-opus-5-5)", "Summe: 2 Aufruf(e), 2200 Tokens ein")
                .doesNotContain("sk-ant-test-abcdefghijklmnop");
        try (Database db = Database.open(console.database)) {
            assertThat(new RunRepository(db).steps(2)).last()
                    .satisfies(step -> assertThat(step.status()).isEqualTo(RunStatus.FAILED));
            assertThat(new StoryRepository(db).forRun(2)).as("keine gültige Story, also keine gespeichert").isEmpty();
        }
    }

    @Test
    void historyCanBeSwitchedOff() throws Exception {
        seed("Die Katze fliegt zum Mond");
        try (MockAnthropicServer server = new MockAnthropicServer()) {
            server.replyMessage("kein json", "end_turn", 10, 10);
            server.replyMessage("kein json", "end_turn", 10, 10);
            assertThat(generate(server, "Ein Pirat sucht WLAN", "--verlauf", "0")).isEqualTo(Main.AI_ERROR);
            assertThat(server.requests().get(0).body()).doesNotContain("NICHT WIEDERHOLEN");
        }
        assertThat(console.output()).contains("keine früheren Themen");
    }

    @Test
    void invalidThresholdIsRejected() {
        assertThat(console.run("generieren", "--thema", "X", "--aehnlichkeit", "1.5", dir.toString()))
                .isEqualTo(Main.INPUT_ERROR);
        assertThat(console.output()).contains("--aehnlichkeit muss größer als 0 und höchstens 1 sein");
    }
}
