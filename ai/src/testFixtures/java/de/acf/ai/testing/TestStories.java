package de.acf.ai.testing;

import java.util.ArrayList;
import java.util.List;

/** Erzeugt Story-JSON für Tests (nur mit Max und NOVA, Hintergründen aus Meilenstein 1). */
public final class TestStories {

    private static final String[] BEATS = {"hook", "einfuehrung", "ausgangssituation", "konflikt",
            "spannungsaufbau", "hoehepunkt", "aufloesung", "abschluss"};

    private TestStories() {
    }

    /** Gültige Story mit allen 8 Abschnitten und {@code linesPerScene} Zeilen je Szene. */
    public static String valid(String title, int linesPerScene) {
        List<String> scenes = new ArrayList<>();
        for (int i = 0; i < BEATS.length; i++) {
            List<String> lines = new ArrayList<>();
            for (int l = 0; l < linesPerScene; l++) {
                String speaker = l % 2 == 0 ? "max" : "nova";
                lines.add("""
                        {"speaker":"%s","text":"Das ist Zeile %d in Szene %d.","emotion":"neutral","action":"talk"}"""
                        .formatted(speaker, l + 1, i + 1));
            }
            scenes.add("""
                    {"number":%d,"beat":"%s","title":"Szene %d","background":"%s","camera":"static",
                     "characters":[{"id":"max","position":0.3},{"id":"nova","position":0.7}],
                     "lines":[%s]}""".formatted(i + 1, BEATS[i], i + 1, i < 4 ? "wohnzimmer" : "zukunftsstadt",
                    String.join(",", lines)));
        }
        return """
                {"schemaVersion":1,"id":"test-story","title":"%s","language":"de","genre":"comedy",
                 "logline":"Ein Test.",
                 "characters":[{"id":"max","name":"Max","preset":"max"},{"id":"nova","name":"NOVA","preset":"nova"}],
                 "scenes":[%s]}""".formatted(title, String.join(",", scenes));
    }
}
