# CLAUDE.md – AI Content Factory Pro

Diese Datei gilt für jede Sitzung. Lies sie zuerst, danach `docs/STATUS.md`.
Die vollständige Produktvision steht in `docs/VISION.md` – sie ist Nachschlagewerk,
kein Auftrag. Der Auftrag einer Sitzung ist immer genau ein Meilenstein aus
`docs/MEILENSTEINE.md`.

## Projekt in einem Satz

Desktop-Anwendung (Windows zuerst), die aus einem Thema automatisch ein
animiertes 2D-Cartoon-Video (60–180 s, 9:16, mit Stimme und Untertiteln) als MP4 erzeugt.

## Festgelegte Technik (nicht neu bewerten)

- Java 21, Gradle (Kotlin DSL), Multi-Modul-Projekt
- Module: `core` (Domain, keine Abhängigkeiten nach außen), `animation`, `audio`,
  `render`, `ai` (LLM-/TTS-Provider), `persistence`, `app-cli`, `app-desktop` (JavaFX)
- Frame-Rendering headless mit Java2D (`BufferedImage`), Frames per Pipe an FFmpeg
- JavaFX nur für die Oberfläche, nicht für das Video-Rendering
- FFmpeg/FFprobe als externe Programme, Pfad konfigurierbar
- Offline-TTS: Piper; Cloud-TTS über Provider-Interface
- Datenbank: SQLite (sqlite-jdbc) mit Flyway-Migrationen
- Standard-Export: 1080x1920, 30 fps, H.264 + AAC, MP4

Wer eine dieser Entscheidungen ändern will, schlägt das vor und wartet auf Zustimmung.

## Umgebung

- Entwickelt wird mit Claude Code im Browser, also in einer Cloud-Umgebung
  mit Linux. Zielplattform der fertigen App bleibt Windows.
- Fehlende Werkzeuge (Java 21, FFmpeg, Piper mit deutscher Stimme) installierst
  du zu Beginn jeder Sitzung selbst in der Umgebung. Lege dafür ein Skript
  `scripts/setup-cloud.sh` an und halte es aktuell.
- Windows-Spezifisches (Credential Manager, Installer, `gradlew.bat`) so
  schreiben, dass es unter Windows läuft, auch wenn du es hier nicht testen
  kannst – in `docs/STATUS.md` als „unter Windows ungetestet“ markieren.
- Der Nutzer hat keinen lokalen Zugriff auf die Umgebung. Jedes Video, das er
  ansehen soll, legst du unter `demo/` ab und committest es (max. ca. 20 MB,
  sonst kürzere Vorschau). Screenshots der Oberfläche unter `docs/screenshots/`.
- Am Ende jedes Meilensteins einen Pull Request erstellen. Der Nutzer merged ihn,
  bevor der nächste Meilenstein beginnt.

## Befehle

- Setup in der Cloud: `bash scripts/setup-cloud.sh`
- Build + Tests: `./gradlew build` (Windows: `gradlew.bat build`)
- Beispielvideo: `./gradlew :app-cli:run --args="samples/story-zukunft.json out/"`
- Desktop-App: `gradlew.bat :app-desktop:run` (Linux nur mit Bildschirm, z. B. `xvfb-run -a ./gradlew :app-desktop:run`)
- Screenshots der Desktop-App (headless, erzeugt ein echtes Video): `./gradlew :app-desktop:screenshots`
- Video aus Thema mit Claude: `./gradlew :app-cli:run --args="generieren --thema 'Ein Roboter lernt Kochen' --laenge 90 out/"`
  (ohne Schlüssel: Fallback auf die Beispielgeschichte)
- Schlüssel verwalten (verdeckte Eingabe, daher ohne Gradle starten): `./gradlew :app-cli:installDist`,
  dann `app-cli/build/install/acf/bin/acf schluessel setzen|pruefen|loeschen` (Windows: `acf.bat`)
- Verlauf (Datenbank `daten/acf.db`, sonst `--datenbank`/`ACF_DB`): `./gradlew :app-cli:run --args="laeufe liste"`,
  `--args="laeufe zeigen 1"`, `--args="videos liste"`, `--args="videos loeschen 1"` (Rückfrage; `--ja` ohne)
- Figuren: `./gradlew :app-cli:run --args="figuren liste"`, `--args="figuren importieren demo/m6-animation/figur-mia.json"`
- Zeichenstil beim Rendern: `--stil modern|minimalist|comic` (z. B. `--args="samples/story-zukunft.json out/ --stil comic"`)
- Hilfe zur Kommandozeile: `./gradlew :app-cli:run --args="--help"`

Halte diesen Abschnitt aktuell, wenn sich Befehle ändern.

## Arbeitsregeln

1. Nur echten, ausführbaren Code. Keine Fake-Funktionen, keine Dummy-Daten,
   die wie echte Ergebnisse aussehen.
2. Jeder sichtbare Button funktioniert oder ist deaktiviert und klar als
   „noch nicht implementiert“ beschriftet.
3. Keine erfundenen API-Endpunkte. Vor jeder Integration die offizielle
   Dokumentation prüfen und die Quelle (URL) im Code-Kommentar oder in
   `docs/INTEGRATIONEN.md` vermerken. Offizielle SDKs bevorzugen.
4. Einfache Aufgaben mit normalem Code lösen, nicht mit KI-Aufrufen.
5. Vor neuem Code prüfen, ob es schon eine passende Komponente gibt.
6. Keine unnötige Komplexität: keine Abstraktion ohne zweiten Anwendungsfall.
7. Lange Aufgaben asynchron, mit Fortschritt, Abbruch und verständlichen Fehlern.
8. Logging mit SLF4J/Logback; nie Schlüssel, Tokens oder vollständige
   Prompts mit personenbezogenen Daten loggen.
9. Nur Audio-/Bild-Assets verwenden, die selbst erzeugt, im Projekt
   mitgeliefert und lizenziert oder vom Nutzer bereitgestellt sind.
   Lizenz jedes Assets in `assets/LIZENZEN.md` eintragen.
10. Am Ende jedes Meilensteins: Build und Tests ausführen, `docs/STATUS.md`
    aktualisieren, committen, Pull Request erstellen, dann stoppen und berichten.
    Nicht eigenständig mit dem nächsten Meilenstein beginnen.

## Sicherheit

- API-Schlüssel nur über den Konfigurationsdialog bzw. die Credential-Ablage
  des Betriebssystems (Windows Credential Manager) speichern.
- Keine Schlüssel im Quellcode, in Konfigurationsdateien im Repo, in Logs
  oder in Testdaten. `.gitignore` entsprechend pflegen.
- In der Oberfläche Schlüssel immer maskiert anzeigen.
- Niemals Schlüssel im Chat anfordern. Wenn einer gebraucht wird: erklären,
  welcher, wo er offiziell erhältlich ist und was er freischaltet.

## Ehrlichkeit beim Testen

- Behaupte nie, eine externe Integration getestet zu haben, ohne echte
  Verbindung. Ohne Schlüssel: Unit-Tests mit Mock-Server und den Status
  „ungetestet gegen echte API“ in `docs/STATUS.md`.
- Ergebnisse aus dem Offline-Modus als „lokaler Test ohne KI-Anbieter“ kennzeichnen.

## Definition of Done

Eine Funktion ist fertig, wenn:
- der Code implementiert ist und das Projekt kompiliert,
- relevante Tests grün sind,
- die Funktion tatsächlich bedienbar ist,
- Fehler verständlich angezeigt werden,
- sie in `docs/STATUS.md` dokumentiert ist.

Ein Video-Workflow ist fertig, wenn:
- eine echte MP4-Datei entstanden und mit ffprobe lesbar ist,
- die Mindestlänge erreicht ist (gemessen, nicht geschätzt),
- Auflösung, fps, Audiospur und Untertitel stimmen,
- `blackdetect` keine Schwarzbild-Phasen meldet,
- du mehrere Standbilder extrahiert und angesehen hast und die Figur sichtbar
  ist und sich bewegt.

Technische Prüfungen ersetzen keine visuelle Kontrolle durch den Nutzer –
weise im Bericht darauf hin.

## Format von docs/STATUS.md

Drei Abschnitte: **Funktioniert**, **Eingeschränkt**, **Fehlt noch** – jeweils
kurze Stichpunkte mit Datum des Meilensteins.
