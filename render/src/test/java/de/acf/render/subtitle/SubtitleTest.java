package de.acf.render.subtitle;

import de.acf.animation.draw.Draw;
import de.acf.core.json.StoryJson;
import de.acf.core.story.Story;
import de.acf.core.timeline.LineTiming;
import de.acf.core.timeline.Timeline;
import de.acf.core.timeline.TimelineBuilder;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SubtitleTest {

    /** Einfaches Breitenmaß für Tests: 34 Pixel pro Zeichen. */
    private static final Function<String, Double> WIDTH = text -> text.length() * 34.0;
    private static final double MAX = 766;

    private static final String STORY = """
            {
              "schemaVersion": 1, "title": "T", "language": "de",
              "characters": [ {"id": "max", "name": "Max", "preset": "max"} ],
              "scenes": [ { "number": 1, "background": "wohnzimmer",
                "characters": [ {"id": "max", "position": 0.5} ],
                "lines": [
                  {"speaker": "max", "text": "Hallo!"},
                  {"speaker": "max", "text": "Heute passiert garantiert nichts Aufregendes mehr."},
                  {"speaker": "max", "text": "Bitte füllen Sie dieses Formular aus, nehmen Sie eine Nummer und warten Sie, bis Sie aufgerufen werden. Vielen Dank!"}
                ] } ]
            }
            """;

    @Test
    void sentencesKeepTheirPunctuation() {
        assertThat(SubtitleTrack.sentences("Hallo! Wie geht's?  Gut… Danke."))
                .containsExactly("Hallo!", "Wie geht's?", "Gut…", "Danke.");
    }

    @Test
    void wrapRespectsMaximumWidthAndBalancesTwoLines() {
        List<String> lines = SubtitleTrack.wrap("Sofa, Chips und meine Lieblingsserie.", WIDTH, MAX);
        assertThat(lines).hasSize(2);
        assertThat(lines).allSatisfy(line -> assertThat(WIDTH.apply(line)).isLessThanOrEqualTo(MAX));
        assertThat(String.join(" ", lines)).isEqualTo("Sofa, Chips und meine Lieblingsserie.");
    }

    @Test
    void longSentenceIsDividedWithoutOrphanWords() {
        String text = "Heute passiert garantiert nichts Aufregendes mehr.";
        List<List<String>> chunks = SubtitleTrack.split(text, WIDTH, 600);
        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks).allSatisfy(chunk -> {
            assertThat(chunk).hasSizeLessThanOrEqualTo(SubtitleStyle.MAX_LINES);
            assertThat(String.join(" ", chunk).split(" ")).hasSizeGreaterThan(1);
        });
        assertThat(chunks.stream().map(c -> String.join(" ", c)).reduce((a, b) -> a + " " + b).orElseThrow())
                .isEqualTo(text);
    }

    @Test
    void divisionPrefersCommas() {
        List<String> parts = SubtitleTrack.divide("Bitte füllen Sie das Formular aus, dann warten Sie hier.",
                WIDTH, MAX);
        assertThat(parts).containsExactly("Bitte füllen Sie das Formular aus,", "dann warten Sie hier.");
    }

    @Test
    void shortSentencesAreCombined() {
        assertThat(SubtitleTrack.split("Ja. Nein. Vielleicht.", WIDTH, MAX)).hasSize(1);
    }

    @Test
    void cuesFollowTheMeasuredLineTimes() {
        Story story = StoryJson.parse(STORY);
        Timeline timeline = TimelineBuilder.build(story, new double[][] {{1.0, 2.5, 7.0}});
        SubtitleTrack track = SubtitleTrack.build(timeline, Map.of("max", Color.YELLOW));
        List<SubtitleCue> cues = track.cues();
        assertThat(cues.size()).isGreaterThanOrEqualTo(4);
        for (int i = 0; i < cues.size(); i++) {
            SubtitleCue cue = cues.get(i);
            assertThat(cue.index()).isEqualTo(i + 1);
            assertThat(cue.end()).isGreaterThan(cue.start());
            assertThat(cue.lines()).hasSizeLessThanOrEqualTo(SubtitleStyle.MAX_LINES);
            assertThat(cue.color()).isEqualTo(Color.YELLOW);
            if (i > 0) {
                assertThat(cue.start()).isGreaterThanOrEqualTo(cues.get(i - 1).end() - 1e-9);
            }
        }
        LineTiming last = timeline.lines().get(2);
        assertThat(cues.get(cues.size() - 1).end()).isCloseTo(last.end(), within(1e-9));
        assertThat(track.cueAt(last.start() + 0.01)).isNotNull();
        assertThat(track.cueAt(timeline.lines().get(0).end() + 0.1)).isNull();
        assertThat(track.cueAt(-1)).isNull();
    }

    @Test
    void renderedSubtitlesStayInsideTheSafeArea() {
        Story story = StoryJson.parse(STORY);
        Timeline timeline = TimelineBuilder.build(story, new double[][] {{1.0, 2.5, 7.0}});
        SubtitleTrack track = SubtitleTrack.build(timeline, Map.of());
        SubtitleRenderer renderer = new SubtitleRenderer(track);
        BufferedImage image = new BufferedImage(1080, 1920, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        Draw.quality(g);
        try {
            for (SubtitleCue cue : track.cues()) {
                List<Shape> lines = renderer.layout(g, cue);
                Rectangle2D bounds = SubtitleRenderer.bounds(lines);
                double outline = SubtitleStyle.OUTLINE / 2;
                assertThat(bounds.getMinX() - outline).as(cue.text()).isGreaterThanOrEqualTo(SubtitleStyle.SAFE_LEFT);
                assertThat(bounds.getMaxX() + outline).as(cue.text()).isLessThanOrEqualTo(SubtitleStyle.SAFE_RIGHT);
                assertThat(bounds.getMaxY() + outline).as(cue.text()).isLessThanOrEqualTo(SubtitleStyle.SAFE_BOTTOM);
                assertThat(bounds.getMinY()).as(cue.text()).isGreaterThanOrEqualTo(SubtitleStyle.SAFE_TOP);
            }
            renderer.draw(g, timeline.lines().get(1).start() + 0.5);
        } finally {
            g.dispose();
        }
        // Weißer Text mit dunkler Kontur wurde gezeichnet.
        int white = 0;
        for (int y = 1200; y < 1440; y += 2) {
            for (int x = 150; x < 930; x += 2) {
                if ((image.getRGB(x, y) & 0xFFFFFF) == 0xFFFFFF) {
                    white++;
                }
            }
        }
        assertThat(white).isGreaterThan(500);
    }

    @Test
    void srtTimestampsAndFormat() {
        assertThat(SrtWriter.timestamp(0)).isEqualTo("00:00:00,000");
        assertThat(SrtWriter.timestamp(3661.2346)).isEqualTo("01:01:01,235");
        String srt = SrtWriter.format(List.of(
                new SubtitleCue(1, 0.4, 2.5, List.of("Zeile eins", "Zeile zwei"), "max", Color.WHITE),
                new SubtitleCue(2, 2.5, 4.0, List.of("Ende."), "max", Color.WHITE)));
        assertThat(srt).isEqualTo("""
                1
                00:00:00,400 --> 00:00:02,500
                Zeile eins
                Zeile zwei

                2
                00:00:02,500 --> 00:00:04,000
                Ende.

                """);
    }
}
