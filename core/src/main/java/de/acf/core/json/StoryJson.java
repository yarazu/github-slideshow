package de.acf.core.json;

import de.acf.core.story.Story;
import de.acf.core.story.StoryValidator;

import java.nio.file.Path;

/** Lesen und Schreiben von Story-Dateien (JSON) inklusive inhaltlicher Prüfung. */
public final class StoryJson {

    private StoryJson() {
    }

    /** Liest und prüft eine Story-Datei. */
    public static Story read(Path file) {
        Story story = AcfJson.read(file, Story.class, "Story-Datei");
        StoryValidator.requireValid(story);
        return story;
    }

    /** Liest und prüft eine Story aus einem JSON-Text. */
    public static Story parse(String json) {
        Story story = AcfJson.parse(json, Story.class, "Story");
        StoryValidator.requireValid(story);
        return story;
    }

    public static String toJson(Story story) {
        return AcfJson.write(story);
    }
}
