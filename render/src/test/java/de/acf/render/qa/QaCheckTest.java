package de.acf.render.qa;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class QaCheckTest {

    private static final QaCheck.Expectation EXPECT = new QaCheck.Expectation(1080, 1920, 30, 60, 10, 2);

    @Test
    void validSrtPasses(@TempDir Path dir) throws Exception {
        Path srt = dir.resolve("a.srt");
        Files.writeString(srt, "1\n00:00:00,400 --> 00:00:02,500\nHallo\n\n2\n00:00:02,500 --> 00:00:04,000\nTschüss\n\n");
        QaReport.Item item = QaCheck.subtitleCheck(srt, EXPECT, 10);
        assertThat(item.passed()).as(item.detail()).isTrue();
    }

    @Test
    void srtProblemsAreFound(@TempDir Path dir) throws Exception {
        Path overlapping = dir.resolve("b.srt");
        Files.writeString(overlapping, "1\n00:00:01,000 --> 00:00:03,000\nA\n\n2\n00:00:02,000 --> 00:00:04,000\nB\n");
        assertThat(QaCheck.subtitleCheck(overlapping, EXPECT, 10).passed()).isFalse();

        Path tooLong = dir.resolve("c.srt");
        Files.writeString(tooLong, "1\n00:00:01,000 --> 00:00:03,000\nA\n\n2\n00:00:03,000 --> 00:00:12,000\nB\n");
        assertThat(QaCheck.subtitleCheck(tooLong, EXPECT, 10).passed()).isFalse();

        Path wrongCount = dir.resolve("d.srt");
        Files.writeString(wrongCount, "1\n00:00:01,000 --> 00:00:03,000\nA\n");
        assertThat(QaCheck.subtitleCheck(wrongCount, EXPECT, 10).passed()).isFalse();

        assertThat(QaCheck.subtitleCheck(dir.resolve("fehlt.srt"), EXPECT, 10).passed()).isFalse();
    }

    @Test
    void blockDifferenceDetectsSmallLocalChanges() {
        BufferedImage a = new BufferedImage(240, 400, BufferedImage.TYPE_INT_RGB);
        BufferedImage b = new BufferedImage(240, 400, BufferedImage.TYPE_INT_RGB);
        assertThat(QaCheck.maxBlockDifference(a, b)).isZero();
        Graphics2D g = b.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(100, 100, 12, 12);
        g.dispose();
        assertThat(QaCheck.maxBlockDifference(a, b)).isGreaterThan(QaCheck.MOTION_THRESHOLD);
    }

    @Test
    void reportTextListsEveryCheck() {
        QaReport report = new QaReport(List.of(new QaReport.Item("Eins", true, "gut"),
                new QaReport.Item("Zwei", false, "schlecht")));
        assertThat(report.passed()).isFalse();
        assertThat(report.toText()).contains("[OK]").contains("[FEHLER]").contains("Zwei").contains("schlecht");
    }
}
