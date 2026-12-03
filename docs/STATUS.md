# Status

Stand nach **Meilenstein 1 – Offline-Prototyp: Geschichte → MP4** (2026-12-03).
Alle Videos sind ein **lokaler Test ohne KI-Anbieter** (Sprachausgabe offline mit Piper).

## Funktioniert

- (M1, 2026-12-03) Gradle-Multi-Modul-Projekt mit Java 21: `core`, `animation`, `audio`, `render`, `app-cli`.
  `./gradlew build` ist grün (80 Tests, davon 3 mit echtem FFmpeg und 1 mit echtem Piper).
- (M1, 2026-12-03) Story-Format JSON (Story → Szenen → Dialogzeilen) mit Prüfung: unbekannte Felder und
  ungültige Werte mit Zeilenangabe, alle inhaltlichen Fehler gesammelt, vor jeder Erzeugung.
  Beispiel `samples/story-zukunft.json`: 8 Szenen, 24 Dialogzeilen, deutsch.
- (M1, 2026-12-03) Figuren aus Einzelteilen mit Drehpunkten: Max (Kopf, Augen, Brauen, Mund, Torso,
  Arme, Beine) und die Drohne NOVA; Aussehen und Stimme aus JSON-Presets.
- (M1, 2026-12-03) Animationen: Atmen/Idle, Blinzeln, Gehen (Schrittzyklus passend zur Strecke),
  Sprechen, Gestikulieren, Schulterzucken, Jubeln, Fallen mit Landung, Schweben/Fliegen, Blickwechsel,
  Nicken; Emotionen neutral, glücklich, überrascht mit weichen Übergängen.
- (M1, 2026-12-03) Keyframes mit Easing; drei vektorgezeichnete Hintergründe (Wohnzimmer, Zukunftsstadt,
  Zeitamt) mit animierten Details; Portal mit Blitz-Übergang; Kamera mit Zoom, Schwenk,
  Heranzoomen bei Überraschung und Wackeln bei der Landung.
- (M1, 2026-12-03) Sprachausgabe offline mit Piper pro Dialogzeile (Zwischenspeicher für bereits
  gesprochene Zeilen); Länge jeder Aufnahme mit ffprobe gemessen; Szenendauer = gemessene Länge + Pausen.
- (M1, 2026-12-03) Lip-Sync: Mundöffnung aus dem Lautstärkeverlauf der Aufnahme.
- (M1, 2026-12-03) Untertitel: `video.srt` aus den gemessenen Zeiten und ins Bild eingebrannt
  (Safe Area, max. 2 Zeilen, Farbe je Sprecher, Teilung an Satzgrenzen und Kommas).
- (M1, 2026-12-03) Export 1080x1920, 30 fps, H.264 (yuv420p) + AAC 48 kHz als MP4; Kennzeichnung
  „Lokaler Test ohne KI-Anbieter“ im Bild und in den Metadaten.
- (M1, 2026-12-03) QA-Check als Code mit Bericht `qa-report.txt`: Datei, ffprobe-Lesbarkeit, Mindestlänge,
  Länge laut Zeitplan, Auflösung, Bildrate, Codec, Audiospur, blackdetect, volumedetect,
  fehlerfreie Dekodierung, SRT-Prüfung, Bewegung im Bild; 4 Standbilder + Übersichtsbild.
- (M1, 2026-12-03) Kommandozeile `acf` (über `./gradlew :app-cli:run` oder `installDist`): Fortschritt pro
  Schritt mit Restzeit, Rückgabewerte, verständliche Fehlermeldungen (Story-Fehler werden vor der
  Programmsuche gemeldet); Programme über Optionen, Umgebungsvariablen, `tools/` oder `PATH`.
- (M1, 2026-12-03) Abbruch mit Strg+C unter Linux getestet (direkt und über `gradlew run`): FFmpeg wird
  beendet, das halbfertige Video gelöscht, Rückgabewert 130.
- (M1, 2026-12-03) Letzter vollständiger Lauf (lokaler Test ohne KI-Anbieter): `out/video.mp4` und
  `out/video.srt` aus der Beispielgeschichte, 100,4 s, 32,2 MB, alle 13 QA-Prüfungen bestanden.
  Vier Standbilder und ein Kontaktbogen mit 12 Bildern angesehen: Figuren sichtbar und in Bewegung,
  Untertitel in der Safe Area. Beispiel (101,6 s, 17,4 MB, ebenfalls alle Prüfungen bestanden) in `demo/`.
- (M1, 2026-12-03) Lokal getestet mit echten Programmen (Linux-Cloud, offline): Piper 2023.11.14-2 mit
  den Stimmen thorsten-low und kerstin-low, FFmpeg/FFprobe 6.1.1.

## Eingeschränkt

- (M1, 2026-12-03) **Windows: unter Windows ungetestet** – `gradlew.bat`, `acf.bat`, Programmsuche mit `.exe`,
  Piper für Windows, Installationsanleitung im README, Abbruch mit Strg+C.
- (M1, 2026-12-03) Stimmen in der Cloud nur in Qualität „low“ (16 kHz, Piper-Release v0.0.2), weil
  huggingface.co dort gesperrt ist. Bessere Stimmen (z. B. thorsten-medium) werden automatisch
  verwendet, wenn sie in `tools/voices` liegen – damit noch ungetestet.
- (M1, 2026-12-03) Piper spricht mit Zufallsanteil: Die Videolänge schwankt von Lauf zu Lauf um
  einige Zehntelsekunden (Zeitplan und Untertitel folgen immer den gemessenen Längen).
- (M1, 2026-12-03) Lip-Sync nur aus der Lautstärke, ohne Laute/Viseme (geplant in M7).
- (M1, 2026-12-03) Nur zwei Figuren-Presets (Max, NOVA), drei Hintergründe und ein Effekt (Portal);
  Neues erfordert Code.
- (M1, 2026-12-03) Demo-Video in `demo/` mit `--crf 27` kodiert, damit es unter 20 MB bleibt;
  die Standardausgabe (`--crf 20`) ist ca. 32 MB groß.
- (M1, 2026-12-03) Rechenzeit: ca. 1:30–1:45 min für ein 100-s-Video (4 Kerne, Cloud).
- (M1, 2026-12-03) Nach einem Abbruch bleibt `video.srt` neben dem gelöschten Video liegen; der nächste Lauf überschreibt sie.
- (M1, 2026-12-03) Die Bewegungsprüfung der QA vergleicht nur vier Bildpaare; sie ersetzt keine Sichtkontrolle.
- (M1, 2026-12-03) Dateien der früheren GitHub-Lernvorlage (reveal.js) liegen noch im Repository, werden nicht verwendet.

## Fehlt noch

- Skripterzeugung mit Claude und sichere Schlüsselablage (Windows Credential Manager) – M2
- Datenbank (SQLite/Flyway), Projektverwaltung, Content Memory – M3
- Desktop-Oberfläche (JavaFX) mit Video Generator – M4
- Character Studio, weitere Figuren – M5; Ausbau der Animations-Engine – M6
- Cloud-Stimmen und besseres Lip-Sync – M7; Musik, Soundeffekte, TikTok-Untertitel – M8
- Render-Warteschlange, Video Library, Cartoon Studio – M9; Autopilot und Budget – M10
- Connector Hub – M11; Analytics, Kostenmanagement, Content Planner – M12; Installer – M13
