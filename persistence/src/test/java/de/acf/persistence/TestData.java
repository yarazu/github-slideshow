package de.acf.persistence;

import de.acf.core.json.StoryJson;
import de.acf.core.story.Story;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Gemeinsame Testdaten: die Beispielgeschichte und eine Uhr, die bei jedem Ablesen eine Sekunde weiterläuft. */
final class TestData {

    static final Instant T0 = Instant.parse("2026-12-03T10:00:00Z");

    private TestData() {
    }

    static Story sampleStory() {
        return StoryJson.read(repoRoot().resolve("samples/story-zukunft.json"));
    }

    static Path repoRoot() {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("samples/story-zukunft.json"))) {
            root = root.getParent();
        }
        return root;
    }

    /** Uhr, die bei jedem {@link #instant()} um eine Sekunde weiterläuft. */
    static final class TickingClock extends Clock {
        private Instant now;

        TickingClock(Instant start) {
            this.now = start;
        }

        @Override
        public synchronized Instant instant() {
            Instant current = now;
            now = now.plusSeconds(1);
            return current;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
