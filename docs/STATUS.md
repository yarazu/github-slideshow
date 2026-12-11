# Status

Stand nach **Meilenstein 6 – Animations-Engine ausgebaut** (2026-12-11).

**Die Anbindung an Claude ist ungetestet gegen die echte API** – in der Entwicklungsumgebung war
kein Anthropic-Schlüssel hinterlegt. Getestet wurde gegen einen lokalen Mock-Server.
Videos aus Meilenstein 1 und aus dem Fallback sind ein **lokaler Test ohne KI-Anbieter**.

## Funktioniert

- (M6, 2026-12-11) **Renderzeit für ein 60-s-Video gemessen** (Linux-Cloud, 4 Kerne, Story „Die große
  Bewegungs-Show“ ohne Szene 8, 27 Dialogzeilen, 3 Figuren, Kommandozeile mit leerem Sprachzwischenspeicher):

  | Stil | Videolänge | Gesamt | Sprachausgabe | Bilder rendern + kodieren | QA |
  |---|---|---|---|---|---|
  | Modern 2D Cartoon | 63,0 s | 70,2 s | 8,7 s | 51,6 s | 9,0 s |
  | Minimalist Cartoon | 62,3 s | 68,7 s | 9,7 s | 49,3 s | 8,8 s |
  | Comic Animation | 63,3 s | 78,4 s | 9,6 s | 56,9 s | 11,0 s |

  Also etwa 1,1–1,2 s Rechenzeit je Sekunde Video; das volle Demo-Video (68,2 s) brauchte 79,2 s.
- (M6, 2026-12-11) Alle 7 Gesichtsausdrücke aus VISION (neutral, glücklich, traurig, wütend, überrascht,
  verängstigt, verwirrt) mit weichen Übergängen; dazu passende Körperhaltung (traurig: Kopf und Schultern sinken;
  wütend: angewinkelte Arme; verängstigt: Arme hoch und Zittern; verwirrt: Kopf schief, ungleiche Brauen).
- (M6, 2026-12-11) Neue Bewegungen als Keyframe-Vorlagen: Sitzen (Figur setzt sich auf einen Hocker, bleibt sitzen,
  steht vor dem Gehen auf), Aufspringen, Kopfdrehen, Nicken, Kopfschütteln, Zeigen (zum Gegenüber), Winken,
  Erschrecken (Zurückzucken, Arme hoch). Kombinierbar in Ebenen: Körper (`action`), Arme (`gesture`), Kopf
  (`head`), Gesicht (`emotion`) – z. B. sitzend winken oder gehend zeigen.
- (M6, 2026-12-11) Interaktionen zwischen Figuren: anschauen (`lookAt`), zu einer Figur gehen (`walk` + `toward`),
  aufeinander zugehen (`meet`, beide treffen sich in der Mitte); alle Wege einer Szene werden gemeinsam geplant.
- (M6, 2026-12-11) 8 Hintergrundvorlagen (Wohnzimmer, Zukunftsstadt, Zeitamt, Park, Klassenzimmer, Küche, Strand,
  Büro) mit Tageszeit (Himmel, Sonne/Mond/Sterne, Lichtstimmung) und Hauptfarbe; jede mit bewegten Teilen.
- (M6, 2026-12-11) Szenenübergänge Schnitt, Blende, Wischen, Zoom (0,7 s um den Szenenwechsel, ohne Schwarzbild);
  der Portal-Blitz aus M1 bleibt.
- (M6, 2026-12-11) 3 Stile als Konfiguration (Linienstärke, Farbpalette, Schattierung): Modern 2D Cartoon, Minimalist
  Cartoon (dünne Linien, Pastell, flach), Comic Animation (dicke schwarze Linien, kräftige Farben, starker
  Schattenkontrast, Rasterpunkte). Wählbar in der Story, im Video Generator und mit `--stil`.
- (M6, 2026-12-11) Scene Director (Modul `core`) als festes Regelwerk ohne KI und ohne Zufall: wählt fehlende Gesten
  (Begrüßung → winken, Hinweiswörter/wütend → zeigen, glücklich mit „!“ → jubeln, verwirrt/„warum“ → Schulterzucken,
  lange Zeile → erklären), Kopf (Ja → nicken, Nein → schütteln, verwirrt/verängstigt → umschauen), Blickziel
  (genannter Name), Erschrecken (erste verängstigte Zeile), Kamera (erste/letzte Szene, Auftritte, starke Gefühle)
  und Übergänge (gleicher Ort → Schnitt, Höhepunkt → Zoom, andere Tageszeit → Blende, Ortswechsel → Wischen).
  Ausdrückliche Angaben der Story gelten immer.
- (M6, 2026-12-11) Story-Prompt und JSON-Schema für Claude kennen alle neuen Werte (nur gegen den Mock-Server geprüft).
- (M6, 2026-12-11) Character Studio: Animations-Test mit allen Bewegungen und allen 7 Emotionen; Video Generator mit
  Stilauswahl (Storytelling- und Explainer-Stil als „noch nicht implementiert“ gesperrt); neue Kommandozeilenbefehle
  `acf figuren liste|importieren` und Option `--stil`.
- (M6, 2026-12-11) Demo-Video (lokaler Test ohne KI-Anbieter) `demo/m6-animation/video.mp4`: 68,2 s, 4 Figuren,
  7 Hintergründe, alle 7 Emotionen, alle neuen Bewegungen und Interaktionen, alle 4 Übergänge; alle 13 QA-Prüfungen
  bestanden. Kontaktbogen mit 20 Standbildern angesehen. Dazu Bilder aller Stile, Hintergründe (alle Tageszeiten)
  und Übergänge im selben Ordner.
- (M6, 2026-12-11) `./gradlew build` grün: 215 Tests (10 neu in M6: Scene-Director-Regeln und
  Determinismus, neue Story-Felder und Prüfungen, Bewegungs-Galerie mit Posenprüfung, Hintergründe zu allen
  Tageszeiten, Stile, Übergänge ohne Schwarzbild, `acf figuren`, `--stil`).

- (M5, 2026-12-11) Figuren-Format 2 (`core`): Körperform (schlank, normal, kräftig), Altersdarstellung (Kind,
  Erwachsen, Senior), Frisur, Ober- und Unterteil, Farben (Haut, Haare, Oberteil, Unterteil, Schuhe, Augen),
  Stimme, Beschreibung, Persönlichkeit; `formatVersion` (Dateiformat) und `presetVersion` (Version der Figur).
  Dateien im alten Format 1 werden beim Lesen umgewandelt, neuere Formate verständlich abgelehnt.
- (M5, 2026-12-11) Parametrisierbare Vektorteile: 6 Frisuren (strubbelig, kurz mit Scheitel, lang, Locken, Dutt,
  Glatze), 3 Körperformen, 3 Altersstufen (Kind: kürzerer Körper, relativ größerer Kopf; Senior: Falten, leicht
  gebeugt), 4 Oberteile (T-Shirt, Kapuzenpulli, Hemd, Ringelpulli), 3 Unterteile (lange Hose, kurze Hose, Rock).
  Schattierungen werden aus den Grundfarben berechnet (Max sieht dadurch minimal anders schattiert aus als in M1).
- (M5, 2026-12-11) Konsistenz: Die Zeichnung hängt nur von Figur und Pose ab. Getestet: dieselbe Figur mit gleicher
  Pose ist in zwei Szenen einer Story pixelgleich, ebenso nach dem Laden aus gespeichertem JSON und an anderer
  Bildposition.
- (M5, 2026-12-11) Figuren in der Datenbank (Migration `V3__figuren.sql`, Tabelle `character_presets`): jede
  gespeicherte Änderung erhöht die Version; mitgelieferte Figuren (Max, NOVA) bleiben im Programm und sind nicht
  überschreibbar. Jede Story speichert die verwendete Version jeder Figur; der QA-Bericht nennt sie.
- (M5, 2026-12-11) Pipeline, Kommandozeile und Desktop verwenden mitgelieferte und eigene Figuren; unbekannte Figuren
  in einer Story-Datei werden vor dem Rendern verständlich gemeldet (mit Liste der vorhandenen).
- (M5, 2026-12-11) Stimme fest pro Figur: Die Story kann sie nicht ändern; das Character Studio bietet die
  installierten Piper-Stimmen an.
- (M5, 2026-12-11) Character Director: Claude sieht alle Figuren (mit Aussehen und Persönlichkeit) und kann mit
  `"preset": "neu"` plus Beschreibung höchstens zwei neue anfordern. Normaler Code prüft zuerst, ob eine vorhandene
  Figur passt (gleicher Name oder sehr ähnliche Beschreibung); nur für die übrigen gestaltet Claude in genau einem
  zusätzlichen Aufruf die Figuren (strukturierte Ausgabe mit Aufzählungen). Ungültige Einzelwerte ersetzt der Code,
  neue Figuren werden gespeichert und sind in den Längenkorrekturen und allen späteren Videos verfügbar. Die
  Kostenschätzung rechnet den zusätzlichen Aufruf in die Obergrenze ein.
- (M5, 2026-12-11) Character Studio (Desktop): Liste aller Figuren, Editor mit allen Bausteinen, Farbwählern,
  Stimme, Untertitelfarbe und Größe; Live-Vorschau mit der Video-Engine bei jeder Änderung; Animations-Test
  Stehen, Gehen, Sprechen (Mund nach Testsignal, ohne Ton), Emotion neutral/glücklich/überrascht, abspielbar in
  drei Hintergründen; Speichern (neue Version), Duplizieren, Löschen mit Rückfrage (nennt die Zahl der Storys, in
  denen die Figur vorkommt), Importieren aus JSON, Warnung bei ungespeicherten Änderungen. Mitgelieferte Figuren
  sind schreibgeschützt.
- (M5, 2026-12-11) Drei Figuren über das Character Studio angelegt (Lena, Opa Karl, Mia – per UI-Automatisierung wie
  ein Nutzer) und über den Video Generator gemeinsam in einem Video gerendert (lokaler Test ohne KI-Anbieter):
  82,6 s, 1080x1920, 30 fps, H.264 + AAC, 31 Untertitel, alle 13 QA-Prüfungen bestanden, keine Schwarzbilder.
  Vier Standbilder angesehen: alle drei Figuren gemeinsam im Bild, in jeder Szene gleich aussehend, in Bewegung.
  Video (CRF 27, 13,5 MB), Untertitel, Story, Figuren und Standbilder in `demo/m5-figuren/`.
- (M5, 2026-12-11) `./gradlew build` grün: 205 Tests (28 neu in M5: Figuren-Format und Umwandlung, Bibliothek,
  Rig-Galerie aller Bausteine, Fußpunkt, Kinderproportionen, Pixel-Konsistenz, Repository mit Versionen, Migration
  V3, Character Director mit Mock-Server (neue Figur, Wiederverwendung, Korrektur, Korrekturrunden, Ersatzwerte,
  Obergrenze), Workflow mit eigener und neu bestellter Figur, Character Studio (UI)).

- (M4, 2026-12-03) Neues Modul `app-desktop` (JavaFX 21.0.13, Dark Mode mit gemeinsamem Theme `theme.css` für
  Fenster und Dialoge). Start: `./gradlew :app-desktop:run` (Windows: `gradlew.bat :app-desktop:run`).
  Navigation mit allen 11 Bereichen aus VISION; Cartoon Studio (M9), Character Studio (M5), Automationen (M10),
  Video Library (M9), Content Planner und Analytics (M12) zeigen „Kommt in Meilenstein X“ mit dem geplanten
  Umfang, Story Studio „noch keinem Meilenstein zugeordnet“ – keine Attrappen, keine Beispieldaten.
- (M4, 2026-12-03) Dashboard mit echten Zahlen aus der Datenbank: Videos gesamt/heute/diese Woche (lokale
  Zeitzone, Woche ab Montag), Läufe erfolgreich/QA nicht bestanden/fehlgeschlagen/abgebrochen (und „ohne
  Abschluss“, falls vorhanden), KI-Kosten je Währung mit Tokens und Hinweis auf Aufrufe ohne Preis, aktive
  Generierung, die letzten 10 Läufe. Leere Datenbank zeigt 0 bzw. „Noch keine Läufe“.
- (M4, 2026-12-03) Video Generator: Skriptquelle (Claude aus Thema / Story-Datei / Beispielgeschichte als lokaler
  Test ohne KI-Anbieter), Thema, Videotyp (Cartoon Story, Comedy Cartoon, Animated Explainer, Mystery Story,
  Educational Cartoon, Eigener Stil → Genre im Prompt), Länge 60–180 s, Sprache, Format, Auflösung, Stil, Modus
  (Schnell = Aufwand low + x264 veryfast/CRF 23, Standard = medium + medium/CRF 20, Hohe Qualität = high +
  slow/CRF 18), Projekt, Ausgabeordner (jeder Lauf in eigenem Unterordner mit Datum/Uhrzeit), „trotzdem
  erzeugen“ bei ähnlichem Thema. Nicht unterstützte Optionen sind sichtbar, aber gesperrt und als „noch nicht
  implementiert“ beschriftet.
- (M4, 2026-12-03) Kostenschätzung vor dem Start (live bei jeder Eingabe): typischer Lauf ohne Längenkorrektur
  und Obergrenze (6 Aufrufe, zusammen höchstens 120.000 Ausgabe-Tokens), aus Prompt-Länge, Schema und Ziellänge
  mit der Preistabelle; ohne KI „Keine KI-Kosten“. Nach dem Lauf stehen die echten Kosten im Ergebnis.
- (M4, 2026-12-03) Fortschritt je Schritt (Story mit Claude bzw. Beispielgeschichte laden, Story prüfen,
  Sprachausgabe, Bilder rendern und kodieren, QA) mit Balken, Zeilen-/Bildzähler, Laufzeit und Protokoll.
  Der Lauf läuft immer in einem eigenen Thread; Fortschritt wird gebündelt an den UI-Thread übergeben.
- (M4, 2026-12-03) „Abbrechen“ beendet den Lauf wirklich: FFmpeg-/Piper-Prozesse und eine laufende Anfrage an
  Claude werden beendet (im UI-Test geprüft: kein FFmpeg-Prozess mehr, Lauf „abgebrochen“ in der Datenbank).
  Beim Schließen des Fensters während eines Laufs fragt die App nach und bricht dann sauber ab.
- (M4, 2026-12-03) Ergebnis: Meldung, QA-Prüfungen einzeln, Videodaten, KI-Kosten, Video **in der App abspielbar**
  (JavaFX Media; unter Linux mit Null-Audiogerät bis 12,7 s abgespielt und Bild im Screenshot) sowie
  „Mit Standardplayer öffnen“, „Ordner öffnen“, „QA-Bericht öffnen“. Geht die Wiedergabe in der App nicht,
  erscheint eine Meldung mit Verweis auf den Standardplayer.
- (M4, 2026-12-03) Integrationen: Anthropic-Schlüssel hinzufügen, ändern, entfernen (mit Rückfrage), Verbindung
  testen (kostenlos, asynchron); Anzeige immer maskiert mit Quelle; verdecktes Eingabefeld wird nach dem
  Speichern geleert; Link zur offiziellen Schlüsselseite und zur Abrechnung. Ohne sichere Ablage ist Speichern
  gesperrt und der Grund steht daneben.
- (M4, 2026-12-03) Einstellungen zeigt, was die App wirklich verwendet: Datenbank mit Schema-Version, gefundene
  Programme oder die Fehlermeldung mit Installationshinweis, Modell und Preis mit Quelle.
- (M4, 2026-12-03) Fehler als verständliche Meldungen statt Stacktrace (UI-getestet): fehlendes FFmpeg/Piper (mit
  Installationshinweis), kein Schlüssel (mit Verweis auf Integrationen), API-Fehler von Claude (z. B. Schlüssel
  abgelehnt), Datenbankfehler; unerwartete Fehler als Dialog mit Verweis auf `logs/acf.log`.
- (M4, 2026-12-03) Gemeinsamer Ablauf `VideoWorkflow` (Modul `render`) für Kommandozeile und Desktop: Dublettenprüfung,
  Story-Erzeugung, Rendern und Protokollierung an einer Stelle; die CLI verhält sich wie in M3.
- (M4, 2026-12-03) Fehler aus M3 behoben: Story-Dateien mit Szenen ohne `title` (laut Story-Format optional)
  scheiterten beim Speichern („NOT NULL constraint failed: scenes.title“). Neue Migration
  `V2__szenentitel_optional.sql`; Upgrade einer M3-Datenbank mit Daten ist getestet.
- (M4, 2026-12-03) Über die Oberfläche erzeugt (lokaler Test ohne KI-Anbieter): Beispielgeschichte → Video 100,7 s,
  1080x1920, 30 fps, alle QA-Prüfungen bestanden, im Player der App abgespielt. Screenshots der Hauptseiten in
  `docs/screenshots/` (`./gradlew :app-desktop:screenshots` bedient die App headless und erzeugt sie neu).
- (M4, 2026-12-03) `./gradlew build` grün: 177 Tests (23 neu in M4, davon 11 Oberflächen-Tests headless mit
  Monocle: Navigation, leeres Dashboard, Video aus Story-Datei bis zum Dashboard, Abbruch inkl. FFmpeg, kein
  Schlüssel, kein FFmpeg, API-Fehler, gesperrte Optionen, Schlüssel speichern/testen/entfernen, abgelehnter
  Schlüssel, Ablage nicht verfügbar).

- (M3, 2026-12-03) Neues Modul `persistence`: SQLite (sqlite-jdbc 3.54.1.0) mit Flyway 13.13.0; Migration
  `V1__grundschema.sql` mit Tabellen für Projekte, Workflow-Läufe (Status, Dauer, Fehler), Schritte je Lauf,
  Stories, Szenen, Charaktere, Videos und API-Aufrufe (Anbieter, Modell, Tokens bzw. Zeichen, Dauer, Kosten).
  Fremdschlüssel werden erzwungen. Ort: `daten/acf.db`, änderbar mit `--datenbank` oder `ACF_DB`.
- (M3, 2026-12-03) Migrationen getestet auf leerer Datenbank, beim erneuten Öffnen einer gefüllten Datenbank
  (nichts doppelt) und mit einer zusätzlichen Test-Migration V2 auf einer bestehenden Datenbank mit Daten.
  Eine kaputte Datei ergibt eine verständliche Fehlermeldung.
- (M3, 2026-12-03) Jeder Lauf von `acf STORY` und `acf generieren` (auch der Fallback ohne Schlüssel) wird mit
  jedem Schritt gespeichert: KI-Schritte (Entwurf, Länge messen, Korrekturrunden) und Pipeline-Schritte
  (Story prüfen, Sprachausgabe, Bilder rendern, QA) mit Status, Start, Ende, Dauer und Fehler; dazu Story mit
  Szenen und Figuren, jeder KI-Aufruf (ohne Inhalte) und das Video mit Länge, Format, Größe und QA-Ergebnis.
  Status: läuft, erfolgreich, QA fehlgeschlagen, fehlgeschlagen, abgebrochen.
- (M3, 2026-12-03) Nachvollziehbar nach Neustart: Ende-zu-Ende geprüft mit getrennten Prozessen – Beispielvideo
  rendern (101,4 s, alle QA-Prüfungen bestanden), danach `acf laeufe zeigen 1` in einem neuen Prozess zeigt alle
  4 Schritte mit Dauer, Story, Figuren und Video; Fallback-Lauf aus `generieren` ebenso; ein mit SIGTERM
  abgebrochener Lauf steht als „abgebrochen“ mit dem abgebrochenen Schritt in der Datenbank.
- (M3, 2026-12-03) Dublettenprüfung lokal ohne KI, vor dem ersten Aufruf an Claude: normalisierter Vergleich
  (Kleinschreibung, Umlaute, Satzzeichen, Füllwörter wie „ein“, „der“) und Trigramm-Ähnlichkeit (Jaccard).
  Schwellwert `--aehnlichkeit` (Standard 0,6); bei Treffern wird nichts erzeugt (Rückgabewert 2), mit
  `--trotzdem` bewusst doch. Es zählen nur Themen, aus denen Claude wirklich eine Story geschrieben hat.
- (M3, 2026-12-03) Die letzten N Themen (`--verlauf`, Standard 20, 0 = aus) gehen als „NICHT WIEDERHOLEN“ in
  den Story-Prompt (im Test am Inhalt der Anfrage an den Mock-Server geprüft).
- (M3, 2026-12-03) Neue Befehle: `acf videos liste [--projekt] [--anzahl]`, `acf videos loeschen ID [--ja]`
  (MP4 + SRT + Datenbank-Eintrag, Rückfrage j/N; Lauf und Story bleiben im Verlauf), `acf laeufe liste`,
  `acf laeufe zeigen ID`. Läufe lassen sich mit `--projekt NAME` einem Projekt zuordnen.
- (M3, 2026-12-03) Wird eine Videodatei von einem späteren Lauf überschrieben (gleicher Ausgabeordner), wird der
  ältere Eintrag als „überschrieben“ markiert; Löschen des alten Eintrags lässt die neue Datei stehen.
- (M3, 2026-12-03) `./gradlew build` grün: 154 Tests (34 neu in M3: Migrationen, Repositories, Lauf-Protokoll,
  Dublettenprüfung, Normalisierung/Trigramme, CLI-Befehle `videos`/`laeufe`, Dublette ohne Anfrage an Claude,
  Themen im Prompt, fehlgeschlagener KI-Lauf vollständig gespeichert).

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

- (M2, 2026-12-03) Neues Modul `ai`: Interface `TextProvider`, Implementierung `AnthropicTextProvider` mit dem
  offiziellen Java-SDK `com.anthropic:anthropic-java` 3.16.0 (Messages API, strukturierte Ausgabe mit JSON-Schema,
  Aufwand `medium`, Modell `claude-opus-5-5`, wählbar). Quellen in `docs/INTEGRATIONEN.md`.
- (M2, 2026-12-03) `acf generieren --thema … --genre … --laenge 60–180`: Story-Prompt erzwingt die 8-teilige
  Struktur (Hook bis Abschluss) und das Story-JSON-Schema; die Antwort wird lokal geprüft (JSON, Story-Regeln,
  Struktur, Darstellbarkeit); bei Fehlern genau eine erneute Anfrage mit Fehlerliste.
- (M2, 2026-12-03) Längensteuerung: nach der Sprachausgabe echte Länge messen; außerhalb ±15 % (nie unter 60 s)
  gezielt kürzen/erweitern lassen, höchstens 2 Runden, Wortzahl-Ziel aus der Messung berechnet.
  Bereits gesprochene Zeilen werden beim Messen und Rendern wiederverwendet.
- (M2, 2026-12-03) Token-Verbrauch je Aufruf erfasst und mit der konfigurierbaren Preistabelle
  `config/preise.json` (Quelle und Abrufdatum in der Datei) in Kosten umgerechnet; Ausgabe auf der Konsole sowie
  `ki-kosten.json`/`ki-kosten.txt` (ohne Prompt- oder Antwortinhalte), auch bei Fehlern und Abbruch.
- (M2, 2026-12-03) Schlüsselverwaltung `acf schluessel setzen` (verdeckte Eingabe, alternativ `--stdin` per Pipe),
  `pruefen` (maskierte Anzeige mit Quelle + Verbindungstest), `loeschen` (mit Rückfrage). Schlüssel werden
  nur maskiert angezeigt (`sk-ant-…abcd`) und nie geloggt.
- (M2, 2026-12-03) Verbindungstest über `GET /v1/models/{modell}` (kostenlos); Fehler verständlich nach Art:
  Schlüssel abgelehnt, Abrechnung/Ausgabenlimit, Berechtigung, Modell unbekannt, Rate-Limit, überlastet,
  Zeitüberschreitung, keine Verbindung, Ablehnung, abgeschnittene Antwort.
- (M2, 2026-12-03) Ohne Schlüssel: `generieren` rendert die Beispielgeschichte mit deutlichem Hinweis, dass das
  Thema nicht umgesetzt wurde, und erklärt, wo es den Schlüssel gibt.
- (M2, 2026-12-03) Abbruch mit Strg+C bricht auch eine laufende Anfrage an Claude ab (asynchroner SDK-Aufruf).
- (M2, 2026-12-03) Herkunftshinweis im Bild, in den Metadaten und im QA-Bericht: „Skript: KI (Claude) – Stimme:
  Piper offline“ bzw. weiterhin „Lokaler Test ohne KI-Anbieter“.
- (M2, 2026-12-03) Tests mit Mock-Server (`MockAnthropicServer`, JDK-HttpServer): Erfolg, Fehler (401, 404, 429,
  500, 529), ungültiges JSON (einmal neu angefragt, zweiter Fehlschlag gemeldet), Regelverstöße, fehlende
  Abschnitte, abgeschnittene Antwort, Ablehnung, Zeitüberschreitung, keine Verbindung, Abbruch, Längenkorrektur
  (erweitern, kürzen, Höchstzahl Runden), Verbindungstest, Schlüsselbefehle. `./gradlew build` grün
  (120 Tests, davon 40 neu in M2).
- (M2, 2026-12-03) Ende-zu-Ende-Lauf von `acf generieren` gegen einen lokalen Mock-Server (keine echte KI;
  der Mock lieferte eine gekürzte und dann die volle Beispielgeschichte): Entwurf 38,3 s gemessen →
  1 Korrekturrunde → 100,1 s (Ziel 90 s, erlaubt 77–103 s) → Video 100,2 s, alle 13 QA-Prüfungen bestanden,
  Standbilder angesehen. Dieses Video liegt **nicht** in `demo/`, weil die Story nicht von Claude stammt.

## Eingeschränkt

- (M6, 2026-12-11) Sitzen ist eine Vorderansicht (Oberschenkel verkürzt auf einem Hocker); Hinsetzen auf Möbel im
  Hintergrund (z. B. Sofa, Parkbank) gibt es nicht. Drohnen „sitzen“, indem sie tiefer schweben.
- (M6, 2026-12-11) Das Regelwerk des Scene Directors erkennt Wörter, nicht Bedeutungen (z. B. Ironie); bei zu vielen
  oder falschen Gesten hilft `"gesture": "none"` in der Story.
- (M6, 2026-12-11) Stile wirken auf Figuren und die vorberechnete Hintergrundebene; kleine bewegte Hintergrundteile
  (Uhrzeiger, Wellen, Bildschirme) bleiben im Originalstil. Storytelling- und Explainer-Stil fehlen noch.
- (M6, 2026-12-11) In der Zukunftsstadt bleiben die Neonfenster auch am Tag erleuchtet.
- (M6, 2026-12-11) Die Renderzeit wurde nur in der Cloud gemessen; **unter Windows ungemessen**.

- (M5, 2026-12-11) **Character Director ungetestet gegen die echte API** (nur Mock-Server). Ob Claude die Option
  „neu“ sinnvoll und sparsam nutzt, ist offen.
- (M5, 2026-12-11) Es gibt nur zwei Stimmen (thorsten, männlich; kerstin, weiblich), beide erwachsen: Kinder und
  Senioren klingen wie Erwachsene, mehrere Figuren teilen sich eine Stimme. Bessere Stimmen und Hörprobe folgen in M7.
- (M5, 2026-12-11) Die Ähnlichkeit „Wunsch ↔ vorhandene Figur“ vergleicht Buchstabenfolgen, nicht Bedeutungen
  (z. B. „Oma“ vs. „ältere Frau“ wird nicht als gleich erkannt). Dann entsteht eher eine neue Figur.
- (M5, 2026-12-11) Drohnen (NOVA) lassen sich nicht bearbeiten, duplizieren oder importieren; neue Figuren sind
  immer Menschen. Kein Geschlechtsmerkmal im Format – Aussehen entsteht nur über Frisur, Kleidung und Farben.
- (M5, 2026-12-11) Mit drei Figuren in einer Szene schneidet die Kamera bei Nahaufnahmen des Sprechers die äußeren
  Figuren teilweise an (Kameraführung wird in M6 ausgebaut).
- (M5, 2026-12-11) Wird eine Figur gelöscht, lassen sich Storys mit ihr nicht mehr neu rendern (fertige Videos bleiben).
  Ältere Versionen einer Figur werden nicht aufbewahrt, nur die Versionsnummer in der Story.
- (M5, 2026-12-11) **Character Studio unter Windows ungetestet** (wie die übrige Desktop-App).

- (M4, 2026-12-03) **Desktop-App unter Windows ungetestet** (entwickelt und getestet unter Linux: headless mit Monocle
  und echter Start unter Xvfb/GTK). Insbesondere ungetestet: Darstellung mit Segoe UI, Wiedergabe mit dem
  Windows-Mediensystem, „Mit Standardplayer öffnen“ (HostServices), Datei-/Ordnerauswahl, Speichern in der
  Windows-Anmeldeinformationsverwaltung über die Oberfläche.
- (M4, 2026-12-03) JavaFX liegt auf dem Klassenpfad (Startklasse `Launcher`); beim Start erscheint die harmlose
  Warnung „Unsupported JavaFX configuration: classes were loaded from 'unnamed module'“. Die passenden
  JavaFX-Bibliotheken werden für das Betriebssystem gewählt, auf dem gebaut wird.
- (M4, 2026-12-03) Die Kostenschätzung ist eine lokale Faustregel (≈ 3 Zeichen je Token, Story-JSON ≈ 32 Zeichen je
  Wort, gleich viel Denken wie Story) – nicht gegen echte Abrechnungen geprüft. Die Obergrenze ist sicher, die
  typische Angabe kann bei Aufwand „high“ deutlich überschritten werden.
- (M4, 2026-12-03) Es läuft immer nur eine Generierung gleichzeitig (Warteschlange folgt in M9). Pfade zu Programmen
  und Datenbank lassen sich in der App noch nicht ändern, nur über `tools/` bzw. Umgebungsvariablen.
- (M4, 2026-12-03) Der Verbindungstest der Oberfläche ist wie in M2 nur gegen den Mock-Server geprüft
  (**ungetestet gegen die echte API**).
- (M4, 2026-12-03) Sprache, Format, Auflösung und Stil haben je nur eine verfügbare Option; Videotyp wirkt nur als
  Genre-Angabe im Prompt.

- (M3, 2026-12-03) **Datenbank unter Windows ungetestet** (sqlite-jdbc bringt die native Bibliothek für Windows mit;
  geprüft nur unter Linux). Der Standardort `daten/acf.db` ist relativ zum Arbeitsordner; ein fester Ort im
  Benutzerprofil folgt mit der Oberfläche bzw. dem Installer.
- (M3, 2026-12-03) Wird das Programm hart beendet (Absturz, `kill -9`, Stromausfall), bleibt der Lauf auf „läuft“;
  die Anzeige lautet deshalb „läuft (oder unterbrochen)“. Strg+C/SIGTERM werden sauber als „abgebrochen“ gespeichert.
- (M3, 2026-12-03) Die Dublettenprüfung vergleicht Schreibweisen, nicht Bedeutungen: „Roboter kocht“ und „Maschine
  am Herd“ gelten als verschieden. Der Schwellwert 0,6 beruht auf wenigen Beispielen (Tippfehler/Plural ≈ 0,7–0,9,
  anderes Verb ≈ 0,4–0,5, fremdes Thema < 0,15).
- (M3, 2026-12-03) Gelöscht werden nur Video und Untertitel; QA-Bericht, Standbilder und `story.json` bleiben im
  Ausgabeordner. Läufe und Stories selbst lassen sich noch nicht löschen.
- (M3, 2026-12-03) Die Spalte für TTS-Zeichen in `api_calls` ist angelegt, wird aber erst mit Cloud-Stimmen (M7) befüllt;
  Piper-Aufrufe sind lokal und werden nicht als API-Aufruf gezählt.
- (M3, 2026-12-03) Kein eigenes Kommando zum Anlegen/Umbenennen von Projekten; ein Projekt entsteht beim ersten
  Lauf mit `--projekt NAME`.

- (M2, 2026-12-03) **Ungetestet gegen die echte Anthropic-API**: Story-Erzeugung, Längenkorrektur, Verbindungstest,
  Fehlertexte und Token-Zählung sind nur gegen den Mock-Server geprüft. Ob Claude mit dem Prompt zuverlässig
  gültige Geschichten in passender Länge liefert und ob die API das JSON-Schema ohne Beanstandung annimmt, ist offen.
  Es gibt deshalb noch kein mit Claude erzeugtes Video in `demo/`.
- (M2, 2026-12-03) **Windows-Anmeldeinformationsverwaltung: unter Windows ungetestet** (Bibliothek java-keyring 1.0.4
  über JNA). Unter Linux ist die Ablage nicht verfügbar; dort wird nur `ANTHROPIC_API_KEY` gelesen.
- (M2, 2026-12-03) Verdeckte Eingabe funktioniert nur im Terminal, nicht über `gradlew run` (dort keine Konsole);
  das Programm erklärt das und verweist auf `installDist` bzw. `--stdin`.
- (M2, 2026-12-03) Claude kann nur die vorhandenen Figuren (Max, NOVA), drei Hintergründe und das Portal verwenden;
  Themen werden darauf zugeschnitten. Neue Figuren folgen in M5.
- (M2, 2026-12-03) Schlüssel mit Geltungsbereich „ganze Organisation“ (Header `anthropic-workspace-id`) werden nicht
  unterstützt; die Meldung der API wird angezeigt.
- (M2, 2026-12-03) Keine server-seitigen Fallbacks bei Ablehnung (`refusal`), kein Streaming, kein Prompt-Caching
  (Begründung in `docs/INTEGRATIONEN.md`).
- (M2, 2026-12-03) Preise in `config/preise.json` müssen bei Preisänderungen von Hand angepasst werden
  (Stand 2026-12-03); Modelle ohne Eintrag werden als „Preis unbekannt“ ausgewiesen. Haiku 5.5 nur mit der
  Preisstufe bis 100.000 Tokens.
- (M2, 2026-12-03) Ziellänge: Das Video ist nach höchstens 2 Korrekturrunden fertig, auch wenn die Länge dann noch
  außerhalb der Toleranz liegt (Hinweis in der Ausgabe). Die Beispielgeschichte selbst enthält den Abschnitt
  „Auflösung“ nicht als eigenen `beat`; sie dient nur als Fallback.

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

- Echter Test von `acf generieren`, des Video Generators und des Character Directors mit einem Anthropic-Schlüssel und ein Claude-Demo-Video in `demo/` (sobald ein Schlüssel hinterlegt ist)
- Storytelling- und Explainer-Stil; Kamera, die bei drei Figuren alle im Bild hält
- Cloud-Stimmen und besseres Lip-Sync – M7; Musik, Soundeffekte, TikTok-Untertitel – M8
- Render-Warteschlange, Video Library, Cartoon Studio – M9; Autopilot und Budget – M10
- Connector Hub – M11; Analytics, Kostenmanagement, Content Planner – M12; Installer – M13
- Desktop-App unter Windows ausprobieren (Start, Wiedergabe, Schlüsselablage, Standardplayer)
- Story Studio: noch keinem Meilenstein zugeordnet
