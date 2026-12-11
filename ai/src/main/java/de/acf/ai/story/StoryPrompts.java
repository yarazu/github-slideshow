package de.acf.ai.story;

import de.acf.core.story.Story;
import de.acf.core.story.StoryBeat;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Texte der Anfragen an das Sprachmodell. Erzwingt die 8-teilige Struktur aus
 * docs/VISION.md (Hook bis Abschluss) und das Story-JSON-Format.
 */
final class StoryPrompts {

    private StoryPrompts() {
    }

    static String system(StoryCatalog catalog) {
        return system(catalog, false);
    }

    static String system(StoryCatalog catalog, boolean allowNew) {
        return """
                Du bist Drehbuchautor für kurze, animierte 2D-Cartoon-Videos im Hochformat (9:16) für \
                Social Media. Du schreibst deutsche Dialoge, die eine Sprachausgabe vorliest; jede \
                Dialogzeile erscheint auch als Untertitel.

                Antworte ausschließlich mit einem JSON-Objekt im vorgegebenen Schema (schemaVersion 1), \
                ohne Erklärungen davor oder danach.

                STRUKTUR (Pflicht): Die Geschichte folgt genau diesen 8 Abschnitten in dieser Reihenfolge, \
                jeder Abschnitt kommt mindestens einmal als "beat" einer Szene vor:
                %s
                Die erste Szene ist "hook" (ein starker erster Satz direkt in die Kamera), die letzte \
                "abschluss". Eine Szene gehört zu genau einem Abschnitt; ein Abschnitt darf mehrere \
                Szenen haben. Insgesamt 8 bis 10 Szenen.

                FIGUREN (vorhandene Presets; "preset" muss eines davon sein):
                %s
                %s Höchstens zwei Figuren pro Szene.

                HINTERGRÜNDE ("background"):
                %s

                ELEMENTE ("props", optional):
                %s

                REGELN:
                - Jede Szene platziert in "characters" alle Figuren, die darin sprechen; Positionen \
                zwischen 0.2 und 0.8, zwei Figuren mindestens 0.3 auseinander.
                - "emotion" (Gesicht): neutral, happy, sad, angry, surprised, scared oder confused – \
                wechsle die Gefühle passend zur Handlung.
                - "action" (Körper): talk (Standard), walk (gehen; mit "to" = Zielposition 0..1 oder \
                "toward" = Kennung einer Figur), sit (hinsetzen), jump-up (aufspringen), startle \
                (erschrecken) oder meet (mit "toward": beide Figuren gehen aufeinander zu). "to" nur bei walk.
                - "gesture" (Arme, optional): explain, shrug, cheer, point (zeigt auf "lookAt" bzw. das \
                Gegenüber), wave oder none. "head" (optional): turn (umschauen), nod, shake oder none. \
                Ohne Angabe wählt ein Regelwerk passende Gesten; Ebenen sind kombinierbar (z. B. walk + wave).
                - "lookAt" (optional): Kennung der Figur, die der Sprecher anschaut.
                - "entrance" optional: none, from-left, from-right oder fall (Sturz von oben mit Landung).
                - "camera": auto (empfohlen), static, push-in, pull-out, pan-left oder pan-right.
                - Szene optional: "transition" (auto, cut, fade, wipe, zoom), "time" (morning, day, \
                evening, night) für Licht und Himmel, "color" (#RRGGBB, Hauptfarbe des Hintergrunds).
                - Dialogzeilen kurz und sprechbar: höchstens 160 Zeichen, keine Regieanweisungen, keine \
                Emojis, keine Lautschrift, Zahlen möglichst als Wort.
                - Pausen ("pauseBefore", "pauseAfter") nur sparsam, jeweils höchstens 2 Sekunden.
                - Familienfreundlich, keine realen Personen, keine Marken.
                """.formatted(beats(), options(catalog.characters()), allowNew ? NEW_FIGURES
                : "Verwende als \"id\" der Figur die Preset-Kennung.", options(catalog.backgrounds()),
                options(catalog.props()));
    }

    private static final String NEW_FIGURES = ("Bevorzuge vorhandene Figuren. Braucht die Geschichte eine Figur, "
            + "die es nicht gibt (z. B. eine Oma, ein Kind, eine Lehrerin), setze bei ihr \"preset\": \"%s\" und "
            + "beschreibe sie in \"newCharacters\" (castId = ihre \"id\"; Aussehen, Alter, Rolle, "
            + "Persönlichkeit). Höchstens %d neue Figuren. Die \"id\" einer Figur ist klein geschrieben, z. B. "
            + "\"oma\".").formatted(CharacterDirector.NEW, CharacterDirector.MAX_NEW);

    static String draft(String topic, String genre, LengthTarget target, List<String> avoidTopics) {
        String prompt = """
                Schreibe eine neue Geschichte.
                Thema: %s
                Genre: %s
                Ziellänge des fertigen Videos: %d Sekunden. Das entspricht erfahrungsgemäß etwa %d \
                gesprochenen Wörtern insgesamt (die echte Länge wird nach der Sprachausgabe gemessen).
                """.formatted(topic.strip(), genre.strip(), target.seconds(), target.initialWords());
        if (avoidTopics.isEmpty()) {
            return prompt;
        }
        return prompt + """

                NICHT WIEDERHOLEN: Zu diesen Themen gibt es schon Videos. Erfinde eine eigene Handlung, \
                Pointe und einen anderen Einstieg; wiederhole keine dieser Geschichten, auch nicht sinngemäß:
                %s
                """.formatted(avoidTopics.stream().map(t -> "- " + t.strip()).collect(Collectors.joining("\n")));
    }

    static String fix(List<String> errors) {
        return """
                Deine Antwort ist so nicht verwendbar. Gefundene Fehler:
                %s
                Gib die vollständige, korrigierte Story als JSON zurück.
                """.formatted(errors.stream().map(e -> "- " + e).collect(Collectors.joining("\n")));
    }

    static String revise(Story story, String storyJson, double measured, LengthTarget target) {
        int words = story.wordCount();
        double wordsPerSecond = words / measured;
        int delta = (int) Math.round((target.seconds() - measured) * wordsPerSecond);
        String direction = delta > 0
                ? "Erweitere die Geschichte um etwa %d gesprochene Wörter (z. B. zusätzliche Dialogzeilen im "
                        .formatted(delta) + "Spannungsaufbau oder eine weitere Szene), ohne die Struktur zu ändern."
                : "Kürze die Geschichte um etwa %d gesprochene Wörter (Zeilen straffen oder streichen), "
                        .formatted(-delta) + "ohne einen der 8 Abschnitte zu entfernen.";
        return String.format(Locale.ROOT, """
                Hier ist eine Story im JSON-Format. Nach der Sprachausgabe ist das Video %.1f Sekunden lang \
                (gemessen). Ziel: %s. Die Story hat %d gesprochene Wörter.
                %s
                Gib die vollständige überarbeitete Story als JSON zurück; Thema, Figuren und Ton bleiben gleich.

                %s
                """, measured, target.describe(), words, direction, storyJson);
    }

    private static String beats() {
        String[] meaning = {
                "Hook – ein überraschender Einstieg, der sofort neugierig macht",
                "Einführung – Hauptfigur und Alltag",
                "Ausgangssituation – was ist normal, was wird gleich anders",
                "Konflikt – das Problem tritt auf",
                "Spannungsaufbau – es wird schwieriger oder lustiger",
                "Höhepunkt – der entscheidende Moment",
                "Auflösung – das Problem wird gelöst",
                "Abschluss – Pointe oder Schlusssatz"};
        StringBuilder out = new StringBuilder();
        List<String> ids = StorySchema.values(StoryBeat.values());
        for (int i = 0; i < ids.size(); i++) {
            out.append(i + 1).append(". \"").append(ids.get(i)).append("\": ").append(meaning[i]).append('\n');
        }
        return out.toString().stripTrailing();
    }

    private static String options(List<StoryCatalog.Option> options) {
        return options.stream().map(o -> "- \"" + o.id() + "\": " + o.description())
                .collect(Collectors.joining("\n"));
    }
}
