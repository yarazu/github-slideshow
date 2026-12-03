# Meilensteine – AI Content Factory Pro

Pro Claude-Code-Sitzung genau einen Meilenstein. Kopiere den Prompt-Block in
Claude Code. Jeder Block beginnt mit derselben Einleitung, damit Claude den
Kontext lädt.

Reihenfolge: M1 → M2 → … Nach jedem Meilenstein das Video bzw. die Oberfläche
selbst ansehen, bevor du den nächsten startest.

---

## M1 – Offline-Prototyp: Geschichte → MP4

```
Lies CLAUDE.md und docs/STATUS.md. Baue NUR Meilenstein 1.

ZIEL
Ein CLI-Befehl erzeugt aus einer lokalen Beispielgeschichte ein
Cartoon-Video ≥ 60 s als MP4 – ohne API-Schlüssel, komplett offline.
Kennzeichne es als "lokaler Test ohne KI-Anbieter".

UMFANG
1. Gradle-Multi-Modul-Projekt laut CLAUDE.md anlegen (nur die Module,
   die M1 braucht: core, animation, audio, render, app-cli)
2. Datenmodell Story → Szenen → Dialogzeilen als JSON;
   Beispiel samples/story-zukunft.json (deutsch, 6–8 Szenen,
   "Mann landet versehentlich in der Zukunft")
3. Character-Rig "Max" aus Einzelteilen (Kopf, Augen, Mund, Torso,
   Arme, Beine) mit Drehpunkten; Aussehen aus JSON-Preset
4. Animationen: Idle/Atmen, Blinzeln, Gehen, Sprechen, Gestikulieren;
   Emotionen neutral, glücklich, überrascht
5. Keyframes mit Easing, 2–3 vektorgezeichnete Hintergründe,
   Kamera-Zoom und -Schwenk
6. Piper-TTS pro Dialogzeile → WAV; Szenendauer = gemessene
   Audiolänge (ffprobe) + Pausen
7. Lip-Sync: Mundöffnung aus der Audio-Amplitude
8. Untertitel: SRT aus gemessenen Zeiten + eingebrannt, in der Safe Area
9. Export 1080x1920, 30 fps, H.264 + AAC
10. QA-Check als Code: Dauer, Auflösung, fps, Audiospur, blackdetect

NICHT IN M1: JavaFX, Datenbank, KI-Anbieter, Musik

FERTIG, WENN
- Build und Tests grün
- app-cli erzeugt out/video.mp4 und out/video.srt aus der Beispielgeschichte
- QA-Check besteht; 4 Standbilder extrahiert und angesehen
- README: Installation von FFmpeg und Piper unter Windows, Start
- docs/STATUS.md angelegt, Commit erstellt
```

---

## M2 – Echte Skripterzeugung mit Claude + sichere Schlüsselablage

```
Lies CLAUDE.md und docs/STATUS.md. Baue NUR Meilenstein 2.

ZIEL
Aus einem freien Thema, Genre und einer Ziellänge erzeugt die App per
Anthropic-API eine Story im bestehenden JSON-Format und rendert daraus
mit der M1-Pipeline ein Video.

UMFANG
1. Modul ai mit Interface TextProvider; erste Implementierung für
   Anthropic mit dem offiziellen Java-SDK (Doku prüfen, Quelle notieren)
2. Story-Prompt, der die 8-teilige Struktur aus docs/VISION.md
   (Hook bis Abschluss) und das JSON-Schema erzwingt; Antwort gegen das
   Schema validieren, bei Fehlern einmal mit Fehlerhinweis neu anfragen
3. Längensteuerung: nach TTS die echte Dauer messen; ist sie zu kurz
   oder zu lang (> ±15 %), Skript gezielt kürzen/erweitern lassen
   (max. 2 Runden)
4. Schlüsselablage über Windows Credential Manager (passende
   Java-Bibliothek wählen und begründen); CLI-Befehl zum Setzen,
   Prüfen und Löschen des Schlüssels mit verdeckter Eingabe
5. Verbindungstest gegen die API
6. Token-Verbrauch je Aufruf erfassen und mit den Preisen aus einer
   konfigurierbaren Preistabelle in Kosten umrechnen (Preise nicht
   hart codieren, Quelle angeben)
7. Ohne Schlüssel: Fallback auf die lokale Beispielgeschichte mit
   klarem Hinweis

FERTIG, WENN
- Unit-Tests mit Mock-Server für Erfolg, Fehler, ungültiges JSON, Timeout
- Falls ich einen Schlüssel hinterlegt habe: ein echtes Video aus
  einem Thema erzeugt; sonst Status "ungetestet gegen echte API"
- Erkläre im Bericht, wo man den Anthropic-Schlüssel offiziell bekommt
```

---

## M3 – Datenbank, Projektverwaltung, Content Memory (Basis)

```
Lies CLAUDE.md und docs/STATUS.md. Baue NUR Meilenstein 3.

ZIEL
Alle Generierungen werden dauerhaft gespeichert und sind abfragbar;
neue Themen werden auf Dubletten geprüft.

UMFANG
1. Modul persistence: SQLite + Flyway; Tabellen für Projekte, Stories,
   Szenen, Charaktere, Videos, Workflow-Läufe (Status, Dauer, Fehler),
   API-Aufrufe (Anbieter, Tokens/Zeichen, Kosten)
2. Pipeline schreibt jeden Schritt eines Laufs mit Status in die DB
3. Dublettenprüfung für Themen: zuerst normalisierter Textvergleich
   + Trigramm-Ähnlichkeit (lokal, ohne KI); Schwellwert konfigurierbar
4. Der Story-Prompt bekommt die letzten N Themen als "nicht wiederholen"
5. CLI-Befehle: Videos auflisten, Lauf-Details anzeigen, Video löschen
   (Datei + DB-Eintrag, mit Rückfrage)

FERTIG, WENN
- Migrationen laufen auf leerer und bestehender DB
- Tests für Repository-Klassen und Dublettenprüfung grün
- Ein Lauf ist nach Neustart vollständig nachvollziehbar
```

---

## M4 – Desktop-Oberfläche: Grundgerüst + Video Generator

```
Lies CLAUDE.md und docs/STATUS.md. Baue NUR Meilenstein 4.

ZIEL
JavaFX-App im Dark-Mode, mit der ich ein Video vollständig über die
Oberfläche erzeugen und ansehen kann.

UMFANG
1. Modul app-desktop; Navigation mit allen 11 Bereichen aus
   docs/VISION.md – nicht gebaute Bereiche zeigen eine klare
   "Kommt in Meilenstein X"-Seite, keine leeren Attrappen
2. Dashboard mit echten Kennzahlen aus der DB (Videos gesamt/heute/
   Woche, erfolgreich/fehlgeschlagen, Kosten)
3. Video Generator: Thema, Videotyp, Länge, Sprache, Format, Auflösung,
   Stil, Modus; Start-Button; Fortschritt pro Pipeline-Schritt;
   Abbrechen-Button, der den Lauf wirklich stoppt (inkl. FFmpeg-Prozess)
4. Kostenschätzung vor dem Start anzeigen
5. Integrationen-Seite: Anthropic-Schlüssel hinzufügen/ändern/entfernen,
   maskiert, Verbindung testen, Link zur offiziellen Schlüssel-Seite
6. Fertiges Video in der App abspielen oder mit dem Standardplayer öffnen
7. Gemeinsames CSS-Theme; Pipeline läuft nicht im UI-Thread

FERTIG, WENN
- Video lässt sich ohne Kommandozeile erzeugen, abbrechen, ansehen
- Fehler (kein FFmpeg, kein Schlüssel, API-Fehler) erscheinen als
  verständliche Meldung, nicht als Stacktrace
- Screenshots der Hauptseiten in docs/screenshots/
```

---

## M5 – Character-System + Character Studio

```
Lies CLAUDE.md und docs/STATUS.md. Baue NUR Meilenstein 5.

ZIEL
Ich kann eigene Figuren erstellen, speichern und in Videos verwenden;
sie sehen in jeder Szene gleich aus.

UMFANG
1. Character-Preset-Format: Körperform, Hautfarbe, Frisur, Haarfarbe,
   Kleidung (Ober-/Unterteil, Farben), Altersdarstellung, Stimme,
   Persönlichkeit; Versionierung im Preset
2. Mindestens 4 Frisuren, 3 Körperformen, 4 Oberteile, 3 Unterteile
   als parametrisierbare Vektorteile
3. Character Studio: Editor mit Live-Vorschau, Animations-Test
   (Idle, Gehen, Sprechen, jede Emotion), Speichern, Duplizieren, Löschen
4. Figuren in DB; Story-Generierung wählt vorhandene Figuren oder
   legt passende neue an (Character Director als normaler Code +
   ein LLM-Aufruf nur für neue Figuren)
5. Stimme fest pro Figur

FERTIG, WENN
- 3 verschiedene Figuren erstellt und in einem Video gemeinsam sichtbar
- Konsistenz-Test: dieselbe Figur rendert in zwei Szenen pixelgleich
  bei gleicher Pose
```

---

## M6 – Animations-Engine ausbauen

```
Lies CLAUDE.md und docs/STATUS.md. Baue NUR Meilenstein 6.

ZIEL
Abwechslungsreichere, lebendigere Videos mit mehreren Figuren.

UMFANG
1. Alle 7 Gesichtsausdrücke aus docs/VISION.md
2. Weitere Bewegungen: Sitzen, Aufspringen, Kopfdrehen, Zeigen,
   Winken, Erschrecken; Animationen kombinierbar (Ebenen: Körper,
   Arme, Gesicht)
3. Einfache Interaktionen zwischen 2 Figuren (anschauen, aufeinander
   zugehen)
4. Mindestens 8 Hintergrundvorlagen, parametrisierbar (Tageszeit, Farben)
5. Szenenübergänge: Schnitt, Blende, Wischen, Zoom
6. 3 der Animationsstile aus der Vision als Stil-Konfiguration
   (Linienstärke, Farbpalette, Schattierung)
7. Scene Director: wählt Animation, Kamera und Übergang aus
   Emotion/Handlung per Regelwerk, nicht per KI

FERTIG, WENN
- Demo-Video zeigt jede neue Animation, jede Emotion, jeden Übergang
- Renderzeit für 60 s Video gemessen und in STATUS.md notiert
```

---

## M7 – Cloud-Stimmen + besseres Lip-Sync

```
Lies CLAUDE.md und docs/STATUS.md. Baue NUR Meilenstein 7.

ZIEL
Hochwertige Stimmen über ElevenLabs und OpenAI TTS, Piper bleibt Fallback.

UMFANG
1. Interface TtsProvider; Implementierungen ElevenLabs, OpenAI TTS
   (offizielle Doku prüfen, Endpunkte und Quelle notieren)
2. Prüfen, welcher Anbieter Zeitmarken pro Wort/Zeichen liefert;
   wenn ja, für Untertitel und Lip-Sync nutzen, sonst Amplitude
3. Lip-Sync mit mindestens 5 Mundformen statt nur offen/zu
4. Stimmenauswahl pro Figur in Character Studio, inkl. Hörprobe
5. Sprechgeschwindigkeit und Pausen konfigurierbar
6. Kosten pro TTS-Aufruf erfassen
7. Schlüsselverwaltung für beide Anbieter auf der Integrationen-Seite

FERTIG, WENN
- Mock-Tests für beide Anbieter grün
- Echter Test nur, wenn ich Schlüssel hinterlegt habe; sonst ehrlich
  als ungetestet markieren
```

---

## M8 – Audio-Engine + TikTok-Untertitel

```
Lies CLAUDE.md und docs/STATUS.md. Baue NUR Meilenstein 8.

UMFANG
1. Musik: Ordner assets/music/ mit Stimmungs-Tags (Nutzer legt
   lizenzierte Dateien ab) + selbst synthetisierte Fallback-Musik je
   Stimmung (Comedy, Mystery, Horror, neutral)
2. Soundeffekte: kleine selbst erzeugte SFX-Bibliothek + eigener Ordner
3. Mischung: Ducking der Musik unter Sprache, Fades, Loudness-
   Normalisierung (ffmpeg loudnorm, Zielwert für Social Media)
4. Untertitel-Stile: wortweise Hervorhebung, 2–3 Presets (Schrift,
   Farbe, Umrandung, Animation), Zeilenumbruch nie außerhalb der Safe Area
5. Lizenzliste assets/LIZENZEN.md pflegen

FERTIG, WENN
- Lautheit des fertigen Videos gemessen und im QA-Check enthalten
- Demo-Video mit Musik, SFX und wortweisen Untertiteln
```

---

## M9 – Render-Warteschlange + Video Library + Cartoon Studio (Basis)

```
Lies CLAUDE.md und docs/STATUS.md. Baue NUR Meilenstein 9.

UMFANG
1. Render-Warteschlange mit Priorität, Parallelität konfigurierbar,
   Wiederholungsversuche bei transienten Fehlern, Abbruch einzelner Jobs
2. Video Library: Raster mit Vorschaubild, Suche, Filter (Kategorie,
   Datum, Status), Abspielen, Exportieren, Löschen mit Rückfrage,
   Metadaten aus VISION Abschnitt 21
3. Cartoon Studio (Basis): Szenenliste eines Projekts, Dialog, Figur,
   Hintergrund, Animation, Dauer und Untertitel pro Szene bearbeiten,
   einzelne Szene als Vorschau rendern, Video neu rendern

FERTIG, WENN
- 3 Jobs gleichzeitig in der Warteschlange, einer abgebrochen,
  einer mit simuliertem Fehler wiederholt
- Eine Szene bearbeitet und das Video korrekt neu gerendert
```

---

## M10 – Autopilot + Budget

```
Lies CLAUDE.md und docs/STATUS.md. Baue NUR Meilenstein 10.

UMFANG
1. Autopilot-Konfiguration: Videos pro Tag, Länge, Kategorie, Sprache,
   Stil, Startzeit, Speicherort, Budget pro Tag und Monat
2. Scheduler innerhalb der App (läuft, solange die App offen ist);
   prüfen und dokumentieren, ob zusätzlich die Windows-Aufgabenplanung
   sinnvoll ist
3. Ideen-Generator: Themen erzeugen, gegen Content Memory prüfen
4. Vor jedem Lauf Kostenschätzung; Lauf wird übersprungen, wenn das
   Budget überschritten würde – nie darüber hinaus
5. Pausieren/Fortsetzen; fehlgeschlagene Läufe automatisch bis zu
   N-mal wiederholen, danach als fehlgeschlagen markieren
6. Live-Anzeige laufender Workflows im Dashboard

FERTIG, WENN
- Test mit 3 Videos im Schnelldurchlauf (Zeitplan verkürzt)
- Test, dass bei erreichtem Budget kein weiterer kostenpflichtiger
  Aufruf erfolgt
```

---

## M11 – Integrations-Recherche + Connector Hub

```
Lies CLAUDE.md und docs/STATUS.md. Baue NUR Meilenstein 11.

SCHRITT 1 – NUR RECHERCHE, NOCH KEIN CODE
Erstelle docs/INTEGRATIONEN.md mit einer Tabelle für: Google Gemini,
OpenAI (Text), Runway, Pika, Kling AI, OpusClip, n8n, TikTok, YouTube,
Instagram. Pro Anbieter: öffentliche API ja/nein, relevante Funktionen,
Authentifizierung, Kosten, Einschränkungen (z. B. App-Prüfung für
Uploads), ob unsere Nutzung erlaubt ist, Quelle mit Datum.
Erfinde nichts; wo die Doku unklar ist, schreibe "unklar".
Stoppe danach und zeige mir die Tabelle.

SCHRITT 2 – nach meiner Freigabe
Implementiere die Integrationen, die ich auswähle. Wo keine API
existiert: Export/Import-Workflow statt Integration, klar als
eingeschränkt markiert. Die App muss ohne jede dieser Integrationen
voll funktionieren.
```

---

## M12 – Analytics, Kostenmanagement, Content Planner

```
Lies CLAUDE.md und docs/STATUS.md. Baue NUR Meilenstein 12.

UMFANG
1. Analytics aus eigenen Daten: Erfolgsquote, Ø Generierungsdauer,
   Renderzeiten, Fehlerraten, Kategorien
2. Kosten: pro Video, pro Anbieter, pro Monat, Budget-Warnungen
3. Plattformdaten (Aufrufe, Likes …) nur, wenn in M11 eine offizielle
   API angebunden wurde – sonst Bereich klar als "nicht verbunden" zeigen
4. Content Planner: Kalenderansicht, geplante Videos, wiederkehrende
   Aufträge, Status; geplante Einträge starten über die Warteschlange
5. Provider-Auswahl: Modi günstigste / schnellste / beste Qualität /
   automatisch, basierend auf erfassten echten Kosten und Laufzeiten

FERTIG, WENN
- Keine erfundenen Zahlen; leere Zustände sind als leer erkennbar
- Tests für Kostenberechnung und Provider-Auswahl grün
```

---

## M13 – Stabilisierung + Installer

```
Lies CLAUDE.md und docs/STATUS.md. Baue NUR Meilenstein 13.

UMFANG
1. Alle offenen Punkte unter "Eingeschränkt" in STATUS.md prüfen und
   die wichtigsten beheben
2. Fehlerfälle durchtesten: kein Internet, FFmpeg fehlt, voller
   Datenträger, ungültiger Schlüssel, Abbruch mitten im Rendern
3. Performance: Renderzeit messen und Engpässe beheben
4. Windows-Installer mit jpackage (inkl. eigener Java-Runtime);
   Anleitung, wie FFmpeg und Piper eingebunden werden
5. Nutzerhandbuch docs/HANDBUCH.md

FERTIG, WENN
- Installer läuft auf einem frischen Windows-Benutzerkonto
- STATUS.md ist vollständig und ehrlich
```
