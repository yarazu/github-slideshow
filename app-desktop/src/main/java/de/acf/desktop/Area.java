package de.acf.desktop;

/**
 * Die elf Bereiche der App (siehe docs/VISION.md). Bereiche ohne Umsetzung zeigen eine klare
 * „Kommt in Meilenstein X“-Seite.
 */
enum Area {
    DASHBOARD("Dashboard", null, null),
    GENERATOR("Video Generator", null, null),
    CARTOON_STUDIO("Cartoon Studio", "Meilenstein 9",
            "Szenenliste eines Projekts; Dialog, Figur, Hintergrund, Animation, Dauer und Untertitel pro Szene "
                    + "bearbeiten; einzelne Szene als Vorschau rendern; Video neu rendern."),
    CHARACTER_STUDIO("Character Studio", "Meilenstein 5",
            "Eigene Figuren mit Live-Vorschau erstellen (Körperform, Frisur, Kleidung, Farben, Stimme), "
                    + "Animations-Test, Speichern, Duplizieren, Löschen."),
    STORY_STUDIO("Story Studio", "",
            "Storys von Hand schreiben und bearbeiten. Dieser Bereich ist noch keinem Meilenstein zugeordnet. "
                    + "Bis dahin: Story-Datei (JSON) im Video Generator unter „Skriptquelle: Story-Datei“ "
                    + "verwenden – Format siehe README.md, Abschnitt „Eigene Geschichte schreiben“."),
    AUTOMATIONS("Automationen", "Meilenstein 10",
            "Autopilot: Videos pro Tag, Startzeit, Budget pro Tag und Monat, Ideen-Generator, Pausieren und "
                    + "automatische Wiederholung fehlgeschlagener Läufe."),
    LIBRARY("Video Library", "Meilenstein 9",
            "Raster aller Videos mit Vorschaubild, Suche, Filter, Abspielen, Exportieren und Löschen. "
                    + "Bis dahin: die letzten Läufe stehen im Dashboard, fertige Videos zeigt der Video Generator."),
    PLANNER("Content Planner", "Meilenstein 12",
            "Kalenderansicht, geplante Videos, wiederkehrende Aufträge und deren Status."),
    INTEGRATIONS("Integrationen", null, null),
    ANALYTICS("Analytics", "Meilenstein 12",
            "Erfolgsquote, Ø Generierungsdauer, Renderzeiten, Fehlerraten und Kosten pro Video, Anbieter und Monat. "
                    + "Bis dahin: Kennzahlen im Dashboard."),
    SETTINGS("Einstellungen", null, null);

    final String title;
    /** Meilenstein, in dem der Bereich kommt; {@code ""} = noch keinem zugeordnet; {@code null} = vorhanden. */
    final String milestone;
    final String plan;

    Area(String title, String milestone, String plan) {
        this.title = title;
        this.milestone = milestone;
        this.plan = plan;
    }

    boolean implemented() {
        return milestone == null;
    }
}
