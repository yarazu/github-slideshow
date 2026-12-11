package de.acf.render;

import de.acf.animation.draw.Draw;
import de.acf.animation.draw.Fonts;
import de.acf.animation.motion.SpeechClip;
import de.acf.animation.rig.CharacterRig;
import de.acf.animation.rig.Rigs;
import de.acf.animation.scene.Stage;
import de.acf.audio.AmplitudeEnvelope;
import de.acf.audio.PcmAudio;
import de.acf.audio.ToolPaths;
import de.acf.audio.VoiceTrack;
import de.acf.audio.WavFile;
import de.acf.audio.ffmpeg.Ffmpeg;
import de.acf.audio.ffmpeg.Ffprobe;
import de.acf.audio.piper.PiperTts;
import de.acf.audio.piper.PiperVoice;
import de.acf.audio.piper.PiperVoiceCatalog;
import de.acf.core.AcfException;
import de.acf.core.character.CharacterLibrary;
import de.acf.animation.style.StyleProfile;
import de.acf.core.direction.SceneDirector;
import de.acf.core.story.AnimationStyle;
import de.acf.core.character.CharacterPreset;
import de.acf.core.json.JsonFormatException;
import de.acf.core.json.StoryJson;
import de.acf.core.story.CastMember;
import de.acf.core.story.DialogLine;
import de.acf.core.story.Scene;
import de.acf.core.story.Story;
import de.acf.core.story.StoryValidationException;
import de.acf.core.task.CancellationToken;
import de.acf.core.timeline.LineTiming;
import de.acf.core.timeline.Staging;
import de.acf.core.timeline.Timeline;
import de.acf.core.timeline.TimelineBuilder;
import de.acf.render.encode.EncoderSettings;
import de.acf.render.encode.FfmpegVideoEncoder;
import de.acf.render.qa.QaCheck;
import de.acf.render.qa.QaReport;
import de.acf.render.subtitle.SrtWriter;
import de.acf.render.subtitle.SubtitleRenderer;
import de.acf.render.subtitle.SubtitleTrack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Erzeugt aus einer Story-Datei ein fertiges Video – komplett offline:
 * Sprachausgabe mit Piper je Dialogzeile, Messung der Längen mit FFprobe, Zeitplan,
 * Lip-Sync aus der Lautstärke, Untertitel (SRT + eingebrannt), Rendern aller Bilder,
 * Kodieren mit FFmpeg und automatische QA-Prüfung mit Standbildern.
 */
public final class VideoPipeline {

    private static final Logger LOG = LoggerFactory.getLogger(VideoPipeline.class);

    /** Hinweis in Metadaten, Bericht und Bild: das Video entstand ohne KI-Anbieter. */
    public static final String OFFLINE_NOTE = OfflineLabel.TEXT;
    public static final int WIDTH = (int) Staging.FRAME_WIDTH;
    public static final int HEIGHT = (int) Staging.FRAME_HEIGHT;
    public static final int FPS = 30;
    public static final double MIN_DURATION = 60;
    static final int AUDIO_RATE = 48_000;
    /** Ziel-Effektivwert der Sprache (ca. -20 dBFS) und maximale Spitze. */
    static final double SPEECH_RMS = 0.1;
    static final double SPEECH_PEAK = 0.89;
    /** Zeitpunkte der Standbilder relativ zur Videolänge. */
    static final double[] STILL_POSITIONS = {0.2, 0.4, 0.6, 0.8};

    /** Arbeitsschritte für die Fortschrittsanzeige. */
    public enum Step {
        CHECK("Story prüfen"),
        SPEECH("Sprachausgabe (Piper)"),
        FRAMES("Bilder rendern und kodieren"),
        QA("QA-Prüfung");

        private final String label;

        Step(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** Empfängt Fortschritt und Hinweise. Aufrufe kommen aus dem Arbeits-Thread. */
    public interface Listener {

        void progress(Step step, int done, int total);

        void info(String message);
    }

    /** Hinweis für Bericht und Metadaten bei Videos ohne KI-Anbieter. */
    public static final String OFFLINE_DETAIL = "Sprachausgabe mit Piper, keine Cloud-Dienste.";

    /**
     * Einstellungen eines Durchlaufs.
     *
     * @param threads Anzahl paralleler Zeichen-Threads
     * @param crf     x264-Qualität
     * @param preset  x264-Voreinstellung
     * @param seed    Startwert für reproduzierbare Details (Blinzeln, Atemphase)
     * @param label   Herkunftshinweis im Bild und in den Metadaten (Standard {@link #OFFLINE_NOTE})
     * @param detail  ausführlicher Herkunftshinweis für den QA-Bericht
     */
    public record Settings(int threads, int crf, String preset, long seed, String label, String detail,
                           AnimationStyle style) {

        /** Ohne Stilvorgabe (es gilt der Stil der Story). */
        public Settings(int threads, int crf, String preset, long seed, String label, String detail) {
            this(threads, crf, preset, seed, label, detail, null);
        }

        public static Settings defaults() {
            return new Settings(Math.max(1, Runtime.getRuntime().availableProcessors() - 1),
                    EncoderSettings.DEFAULT_CRF, EncoderSettings.DEFAULT_PRESET, 1, OFFLINE_NOTE, OFFLINE_DETAIL);
        }

        public Settings withLabel(String newLabel, String newDetail) {
            return new Settings(threads, crf, preset, seed, newLabel, newDetail, style);
        }

        /** Mit Zeichenstil ({@code null} = Stil der Story). */
        public Settings withStyle(AnimationStyle newStyle) {
            return new Settings(threads, crf, preset, seed, label, detail, newStyle);
        }
    }

    /** Ergebnis eines Durchlaufs. */
    public record Result(Path video, Path subtitles, Path report, List<Path> stills, Path overview,
                         double plannedDuration, int frames, QaReport qa) {
    }

    private final ToolPaths tools;
    private final CharacterLibrary library;
    private final Ffmpeg ffmpeg;
    private final Ffprobe ffprobe;
    private final PiperTts piper;

    /**
     * @param tools   FFmpeg, FFprobe, Piper und Stimmen
     * @param library verfügbare Figuren (mitgelieferte und eigene)
     */
    public VideoPipeline(ToolPaths tools, CharacterLibrary library) {
        this.library = library;
        this.tools = tools;
        this.ffmpeg = new Ffmpeg(tools.ffmpeg());
        this.ffprobe = new Ffprobe(tools.ffprobe());
        this.piper = new PiperTts(tools.piper());
    }

    /**
     * Führt alle Schritte aus.
     *
     * @param storyFile Story als JSON
     * @param outDir    Ausgabeordner (video.mp4, video.srt, qa-report.txt, frames/)
     */
    public Result run(Path storyFile, Path outDir, Settings settings, Listener listener, CancellationToken token) {
        long started = System.nanoTime();
        listener.progress(Step.CHECK, 0, 1);
        // Scene Director: offene Regie (Gesten, Kopf, Kamera, Übergänge) per Regelwerk festlegen
        Story story = SceneDirector.direct(checkStory(storyFile, library));
        Path work = outDir.resolve("work");
        createDirectories(outDir, work, work.resolve("tts"), work.resolve("audio"));
        PiperVoiceCatalog catalog = new PiperVoiceCatalog(tools.voices(), work);
        Cast cast = prepareCast(story, catalog);
        listener.info("Story \"" + story.title() + "\": " + story.scenes().size() + " Szenen, "
                + story.lineCount() + " Dialogzeilen.");
        cast.voices.forEach((id, voice) -> listener.info("Stimme für " + cast.presets.get(id).name() + ": "
                + voice.name() + " (" + voice.quality() + ")" + (voice.patched() ? ", ältere Konfiguration korrigiert" : "")));
        listener.progress(Step.CHECK, 1, 1);

        Speech speech = synthesize(story, cast, work, listener, token);
        Timeline timeline = TimelineBuilder.build(story, speech.durations);
        int frames = timeline.frameCount(FPS);
        double videoDuration = frames / (double) FPS;
        listener.info(String.format(Locale.ROOT, "Zeitplan aus gemessenen Audiolängen: %.2f s (%d Bilder).",
                timeline.duration(), frames));
        if (timeline.duration() < MIN_DURATION) {
            listener.info(String.format(Locale.ROOT, "Hinweis: Das Video wird nur %.1f s lang (Mindestlänge %.0f s).",
                    timeline.duration(), MIN_DURATION));
        }

        List<SpeechClip> clips = new ArrayList<>();
        List<VoiceTrack.Part> parts = new ArrayList<>();
        for (LineTiming line : timeline.lines()) {
            PcmAudio audio = speech.audio[line.sceneIndex()][line.lineIndex()];
            clips.add(new SpeechClip(line.sceneIndex(), line.lineIndex(), line.speaker(), line.start(), line.end(),
                    AmplitudeEnvelope.compute(audio), AmplitudeEnvelope.RATE));
            parts.add(new VoiceTrack.Part(audio, line.start()));
        }
        Path voiceTrack = work.resolve("tonspur.wav");
        WavFile.write(voiceTrack, VoiceTrack.mix(AUDIO_RATE, videoDuration, parts));

        Map<String, Color> colors = new HashMap<>();
        cast.presets.forEach((id, preset) -> colors.put(id, Draw.hex(preset.subtitleColor())));
        SubtitleTrack subtitles = SubtitleTrack.build(timeline, colors);
        Path srt = outDir.resolve("video.srt");
        SrtWriter.write(srt, subtitles.cues());

        AnimationStyle style = settings.style() != null ? settings.style() : story.styleOrDefault();
        StyleProfile profile = StyleProfile.of(style);
        listener.info("Zeichenstil: " + style.label() + ".");
        Map<String, CharacterRig> rigs = new HashMap<>();
        cast.presets.forEach((id, preset) -> rigs.put(id, Rigs.create(preset, profile)));
        Stage stage = Stage.build(timeline, rigs, clips, settings.seed(), profile);
        SubtitleRenderer subtitleRenderer = new SubtitleRenderer(subtitles);

        Path video = outDir.resolve("video.mp4");
        EncoderSettings encoderSettings = new EncoderSettings(WIDTH, HEIGHT, FPS, settings.crf(), settings.preset(),
                story.title(), settings.label());
        listener.progress(Step.FRAMES, 0, frames);
        new FfmpegVideoEncoder(tools.ffmpeg()).encode(encoderSettings, voiceTrack, video, frames, (index, g) -> {
            double t = index / (double) FPS;
            stage.render(g, t);
            subtitleRenderer.draw(g, t);
            OfflineLabel.draw(g, settings.label());
        }, settings.threads(), done -> listener.progress(Step.FRAMES, done, frames), token);

        listener.progress(Step.QA, 0, 1);
        QaCheck qa = new QaCheck(ffmpeg, ffprobe);
        Path stillDir = outDir.resolve("frames");
        List<Double> stillTimes = new ArrayList<>();
        List<Path> stills = new ArrayList<>();
        for (int i = 0; i < STILL_POSITIONS.length; i++) {
            double time = Math.round(STILL_POSITIONS[i] * videoDuration * 10) / 10.0;
            Path still = stillDir.resolve("standbild-" + (i + 1) + ".png");
            qa.extractFrame(video, time, still, token);
            stillTimes.add(time);
            stills.add(still);
        }
        Path overview = stillDir.resolve("uebersicht.png");
        writeOverview(stills, stillTimes, overview);
        QaReport report = qa.run(video, srt, new QaCheck.Expectation(WIDTH, HEIGHT, FPS, MIN_DURATION,
                videoDuration, subtitles.cues().size()), stillTimes, stills, work, token);
        Path reportFile = outDir.resolve("qa-report.txt");
        writeReport(reportFile, story, storyFile, video, report, cast, stillTimes, stills,
                (System.nanoTime() - started) / 1e9, settings, token);
        listener.progress(Step.QA, 1, 1);
        LOG.info("Video fertig: {} ({} Bilder, QA {})", video, frames, report.passed() ? "bestanden" : "fehlgeschlagen");
        return new Result(video, srt, reportFile, List.copyOf(stills), overview, videoDuration, frames, report);
    }

    // ------------------------------------------------------------------ Figuren und Stimmen

    private record Cast(Map<String, CharacterPreset> presets, Map<String, PiperVoice> voices) {
    }

    /**
     * Liest und prüft eine Story vollständig, ohne externe Programme zu benötigen:
     * JSON-Format, Inhalt, Hintergründe, Elemente und Character-Presets.
     *
     * @throws JsonFormatException      bei ungültigem JSON oder fehlender Datei
     * @throws StoryValidationException mit allen gefundenen Fehlern
     */
    public static Story checkStory(Path storyFile, CharacterLibrary library) {
        Story story = StoryJson.read(storyFile);
        List<String> errors = renderErrors(story, library);
        if (!errors.isEmpty()) {
            throw new StoryValidationException(errors);
        }
        return story;
    }

    /**
     * Prüft, ob eine (bereits formal gültige) Story darstellbar ist: Hintergründe, Elemente
     * und Character-Presets müssen existieren.
     */
    public static List<String> renderErrors(Story story, CharacterLibrary library) {
        List<String> errors = new ArrayList<>(Stage.check(story));
        for (CastMember member : story.characters()) {
            try {
                Rigs.create(library.get(member.preset()));
            } catch (AcfException e) {
                errors.add("Figur '" + member.id() + "': " + e.getMessage());
            }
        }
        return errors;
    }

    /**
     * Misst die Länge, die das Video einer Story haben wird: Sprachausgabe aller Zeilen
     * (mit Zwischenspeicher in {@code outDir/work/tts}), Messung mit FFprobe, Zeitplan mit Pausen.
     * Ein anschließender {@link #run} im selben Ordner verwendet die Aufnahmen wieder.
     *
     * @return Länge in Sekunden laut Zeitplan
     */
    public double measureSpeech(Story story, Path outDir, Listener listener, CancellationToken token) {
        List<String> errors = renderErrors(story, library);
        if (!errors.isEmpty()) {
            throw new StoryValidationException(errors);
        }
        Path work = outDir.resolve("work");
        createDirectories(outDir, work, work.resolve("tts"), work.resolve("audio"));
        Cast cast = prepareCast(story, new PiperVoiceCatalog(tools.voices(), work));
        Speech speech = synthesize(story, cast, work, listener, token);
        return TimelineBuilder.build(story, speech.durations).duration();
    }

    private Cast prepareCast(Story story, PiperVoiceCatalog catalog) {
        List<String> errors = new ArrayList<>();
        Map<String, CharacterPreset> presets = new LinkedHashMap<>();
        Map<String, PiperVoice> voices = new LinkedHashMap<>();
        for (CastMember member : story.characters()) {
            CharacterPreset preset = library.get(member.preset());
            presets.put(member.id(), preset);
            try {
                voices.put(member.id(), catalog.resolve(preset.voice(), story.language()));
            } catch (AcfException e) {
                errors.add("Figur '" + member.id() + "': " + e.getMessage());
            }
        }
        if (!errors.isEmpty()) {
            throw new AcfException("Das Video kann so nicht erzeugt werden:\n - " + String.join("\n - ", errors));
        }
        return new Cast(presets, voices);
    }

    // ------------------------------------------------------------------ Sprachausgabe

    private record Speech(double[][] durations, PcmAudio[][] audio) {
    }

    private Speech synthesize(Story story, Cast cast, Path work, Listener listener, CancellationToken token) {
        int total = story.lineCount();
        int done = 0;
        int cached = 0;
        double[][] durations = new double[story.scenes().size()][];
        PcmAudio[][] audio = new PcmAudio[story.scenes().size()][];
        listener.progress(Step.SPEECH, 0, total);
        for (int s = 0; s < story.scenes().size(); s++) {
            Scene scene = story.scenes().get(s);
            durations[s] = new double[scene.lines().size()];
            audio[s] = new PcmAudio[scene.lines().size()];
            for (int l = 0; l < scene.lines().size(); l++) {
                token.throwIfCancelled();
                DialogLine line = scene.lines().get(l);
                PiperVoice voice = cast.voices.get(line.speaker());
                Path raw = work.resolve("tts").resolve(cacheKey(voice, line.text()) + ".wav");
                if (Files.isRegularFile(raw)) {
                    cached++;
                } else {
                    Path partial = raw.resolveSibling(raw.getFileName() + ".part.wav");
                    piper.synthesize(voice, line.text(), partial, token);
                    move(partial, raw);
                }
                Path wav = work.resolve("audio").resolve(String.format(Locale.ROOT, "szene%02d-zeile%02d.wav",
                        scene.number(), l + 1));
                ffmpeg.toMonoWav(raw, wav, AUDIO_RATE, token);
                PcmAudio normalized = AmplitudeEnvelope.normalizeSpeech(WavFile.read(wav), SPEECH_RMS, SPEECH_PEAK);
                WavFile.write(wav, normalized);
                durations[s][l] = ffprobe.duration(wav, token);
                audio[s][l] = normalized;
                listener.progress(Step.SPEECH, ++done, total);
            }
        }
        if (cached > 0) {
            listener.info(cached + " von " + total + " Sprachaufnahmen aus dem Zwischenspeicher übernommen.");
        }
        return new Speech(durations, audio);
    }

    /** Schlüssel für den Zwischenspeicher: Stimme, Konfiguration und Text. */
    static String cacheKey(PiperVoice voice, String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(voice.model().getFileName().toString().getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(Long.toString(Files.size(voice.model())).getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(Files.readAllBytes(voice.config()));
            digest.update((byte) 0);
            digest.update(text.strip().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest.digest(), 0, 16);
        } catch (IOException e) {
            throw new UncheckedIOException("Stimmendateien nicht lesbar: " + voice.model(), e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 nicht verfügbar", e);
        }
    }

    // ------------------------------------------------------------------ Ausgaben

    private static void writeOverview(List<Path> stills, List<Double> times, Path target) {
        int cellWidth = WIDTH / 2;
        int cellHeight = HEIGHT / 2;
        BufferedImage sheet = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        try {
            Draw.quality(g);
            for (int i = 0; i < stills.size(); i++) {
                BufferedImage still = ImageIO.read(stills.get(i).toFile());
                int x = (i % 2) * cellWidth;
                int y = (i / 2) * cellHeight;
                g.drawImage(still, x, y, cellWidth, cellHeight, null);
                String label = String.format(Locale.ROOT, "%.1f s", times.get(i));
                g.setFont(Fonts.extraBold(34));
                g.setColor(new Color(0, 0, 0, 160));
                g.fillRoundRect(x + 16, y + cellHeight - 70, 150, 52, 26, 26);
                g.setColor(Color.WHITE);
                g.drawString(label, x + 34, y + cellHeight - 32);
            }
            ImageIO.write(sheet, "png", target.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException("Übersichtsbild konnte nicht geschrieben werden: " + target, e);
        } finally {
            g.dispose();
        }
    }

    private void writeReport(Path file, Story story, Path storyFile, Path video, QaReport report, Cast cast,
                             List<Double> stillTimes, List<Path> stills, double seconds, Settings settings,
                             CancellationToken token) {
        StringBuilder out = new StringBuilder();
        out.append("QA-Bericht – AI Content Factory Pro\n");
        out.append("===================================\n");
        out.append(settings.label()).append(": ").append(settings.detail()).append("\n\n");
        out.append("Erstellt:   ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))
                .append('\n');
        out.append("Story:      ").append(story.title()).append(" (").append(storyFile.getFileName()).append(")\n");
        out.append("Video:      ").append(video.getFileName()).append('\n');
        out.append("Stil:       ").append((settings.style() != null ? settings.style() : story.styleOrDefault())
                .label()).append('\n');
        out.append("Figuren:    ");
        List<String> figures = new ArrayList<>();
        cast.presets.forEach((id, preset) -> figures.add(preset.name() + " (" + preset.id() + ", Version "
                + preset.presetVersion() + ")"));
        out.append(String.join(", ", figures)).append('\n');
        out.append("Stimmen:    ");
        List<String> voiceInfo = new ArrayList<>();
        cast.voices.forEach((id, v) -> voiceInfo.add(cast.presets.get(id).name() + " = " + v.model().getFileName()));
        out.append(String.join(", ", voiceInfo)).append('\n');
        out.append("FFmpeg:     ").append(ffmpeg.version(token)).append('\n');
        out.append(String.format(Locale.ROOT, "Rechenzeit: %.0f s%n%n", seconds));
        out.append(report.toText()).append('\n');
        out.append("Standbilder (bitte ansehen – technische Prüfungen ersetzen keine Sichtkontrolle):\n");
        for (int i = 0; i < stills.size(); i++) {
            out.append(String.format(Locale.ROOT, "  %5.1f s  %s%n", stillTimes.get(i),
                    file.getParent().relativize(stills.get(i))));
        }
        try {
            Files.writeString(file, out.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("QA-Bericht konnte nicht geschrieben werden: " + file, e);
        }
    }

    private static void createDirectories(Path... dirs) {
        for (Path dir : dirs) {
            try {
                Files.createDirectories(dir);
            } catch (IOException e) {
                throw new UncheckedIOException("Ordner kann nicht angelegt werden: " + dir, e);
            }
        }
    }

    private static void move(Path from, Path to) {
        try {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            try {
                Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException again) {
                throw new UncheckedIOException("Datei konnte nicht verschoben werden: " + from, again);
            }
        }
    }
}
