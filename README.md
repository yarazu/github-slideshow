# AI Content Factory Pro

Desktop-Anwendung (Windows zuerst), die aus einem Thema automatisch ein animiertes
2D-Cartoon-Video (60–180 s, 9:16, mit Stimme und Untertiteln) als MP4 erzeugt.

> **Stand: Meilenstein 6 – Animations-Engine ausgebaut.** Alle 7 Gesichtsausdrücke, neue Bewegungen
> (Sitzen, Aufspringen, Kopfdrehen, Zeigen, Winken, Erschrecken), kombinierbare Ebenen (Körper, Arme,
> Kopf, Gesicht), Interaktionen zwischen Figuren, 8 Hintergrundvorlagen mit Tageszeit und Farbe,
> Szenenübergänge (Schnitt, Blende, Wischen, Zoom), 3 Zeichenstile und ein regelbasierter Scene Director.
> Eigene Figuren entstehen im Character Studio der Desktop-App. Die Anbindung an Claude ist bisher **nur
> gegen einen Mock-Server getestet, ungetestet gegen die echte API**; die Desktop-App ist **unter Windows
> ungetestet**. Was genau funktioniert, steht in [docs/STATUS.md](docs/STATUS.md).

![Video Generator mit fertigem Video](docs/screenshots/04-generator-ergebnis.png)

## Was Meilenstein 1 kann

- liest eine Geschichte (Szenen, Figuren, Dialogzeilen) aus `samples/story-zukunft.json`
- spricht jede Dialogzeile offline mit [Piper](https://github.com/rhasspy/piper) (deutsche Stimmen)
- misst die Länge jeder Sprachaufnahme mit FFprobe; daraus ergibt sich die Länge jeder Szene
- animiert die Figuren aus Einzelteilen: Atmen, Blinzeln, Gehen, Sprechen (Lippenbewegung
  aus der Lautstärke), Gesten, Emotionen (neutral, glücklich, überrascht)
- zeichnet drei Hintergründe (Wohnzimmer, Zukunftsstadt, Zeitamt) mit Kamerafahrten
- erzeugt Untertitel als SRT-Datei und brennt sie ins Bild ein
- exportiert 1080x1920 (9:16), 30 fps, H.264 + AAC als MP4
- prüft das Ergebnis automatisch (Länge, Auflösung, Bildrate, Tonspur, Schwarzbilder,
  Untertitel, Bewegung) und speichert vier Standbilder zur Sichtkontrolle

Ein mit diesem Stand erzeugtes Beispiel liegt in [`demo/`](demo/).

## Was Meilenstein 2 dazu kann

- `acf generieren --thema "…" --genre comedy --laenge 90`: Claude schreibt eine Story im
  bestehenden JSON-Format mit der 8-teiligen Struktur (Hook bis Abschluss); die Antwort wird
  gegen Schema und Regeln geprüft, bei Fehlern einmal mit Fehlerhinweis neu angefragt
- Längensteuerung: Nach der Sprachausgabe wird die echte Länge gemessen; weicht sie mehr als
  ±15 % ab, wird das Skript gezielt gekürzt oder erweitert (höchstens 2 Runden)
- Schlüssel sicher in der Windows-Anmeldeinformationsverwaltung: `acf schluessel setzen`
  (verdeckte Eingabe), `acf schluessel pruefen` (mit Verbindungstest), `acf schluessel loeschen`
- Token-Verbrauch und Kosten je Aufruf aus einer Preistabelle ([`config/preise.json`](config/preise.json))
- ohne Schlüssel: Fallback auf die Beispielgeschichte mit deutlichem Hinweis

## Was Meilenstein 3 dazu kann

- jeder Lauf landet mit allen Schritten (Status, Dauer, Fehler), Story, Szenen, Figuren,
  KI-Aufrufen (Tokens, Kosten – keine Inhalte) und Video in `daten/acf.db` (SQLite, Flyway-Migrationen)
- `acf laeufe liste` / `acf laeufe zeigen ID`: jeden Lauf auch nach einem Neustart nachvollziehen
- `acf videos liste` / `acf videos loeschen ID`: Videos anzeigen und löschen (Datei + Eintrag, mit Rückfrage)
- Dublettenprüfung vor dem Aufruf an Claude: gleiche oder sehr ähnliche Themen werden erkannt
  (lokal, Trigramm-Ähnlichkeit, Schwellwert einstellbar)
- Claude bekommt die letzten Themen als „nicht wiederholen“ mit

## Was Meilenstein 4 dazu kann

- Desktop-App (JavaFX, Dark Mode) mit Navigation über alle 11 Bereiche; noch nicht gebaute Bereiche
  sagen, in welchem Meilenstein sie kommen
- **Dashboard** mit echten Zahlen aus der Datenbank (Videos gesamt/heute/Woche, erfolgreiche und
  fehlgeschlagene Läufe, KI-Kosten, letzte Läufe)
- **Video Generator**: Thema, Videotyp, Länge, Sprache, Format, Auflösung, Stil, Modus; Kostenschätzung
  vor dem Start; Fortschritt je Schritt; „Abbrechen“ beendet auch FFmpeg und die Anfrage an Claude;
  fertiges Video in der App abspielen oder mit dem Standardplayer öffnen
- **Integrationen**: Anthropic-Schlüssel hinzufügen, ändern, entfernen (immer maskiert), Verbindung testen
- **Einstellungen**: zeigt Datenbank, gefundene Programme und Preise

Screenshots: [docs/screenshots/](docs/screenshots/)

## Was Meilenstein 5 dazu kann

- **Character Studio** (Desktop-App): Figuren anlegen, ändern, duplizieren, löschen und als JSON
  importieren; Live-Vorschau mit der Video-Engine und Animations-Test (Stehen, Gehen, Sprechen, jede Emotion)
- Bausteine: 6 Frisuren, 3 Körperformen, 3 Altersstufen (Kind, Erwachsen, Senior), 4 Oberteile,
  3 Unterteile, frei wählbare Farben; feste Stimme pro Figur
- Figuren liegen in der Datenbank; jede gespeicherte Änderung erhöht die Version, und jede Story merkt
  sich, mit welcher Version sie erzeugt wurde
- **Character Director**: Claude wählt beim Schreiben vorhandene Figuren oder fordert neue an
  (`"preset": "neu"` mit kurzer Beschreibung). Normaler Code prüft, ob eine vorhandene Figur passt;
  nur für die übrigen gestaltet Claude in einem einzigen zusätzlichen Aufruf neue Figuren, die gespeichert werden
- Demo mit drei im Studio angelegten Figuren: [`demo/m5-figuren/`](demo/m5-figuren/)

![Character Studio](docs/screenshots/08-character-studio.png)

## Was Meilenstein 6 dazu kann

- **7 Gesichtsausdrücke** (neutral, glücklich, traurig, wütend, überrascht, verängstigt, verwirrt), jeweils mit
  passender Körperhaltung (z. B. hängende Schultern, Zittern)
- **Bewegungen**: Sitzen (auf einem Hocker), Aufspringen, Kopfdrehen, Nicken, Kopfschütteln, Zeigen, Winken,
  Erschrecken – kombinierbar in Ebenen: Körper (`action`), Arme (`gesture`), Kopf (`head`), Gesicht (`emotion`)
- **Interaktionen**: eine Figur anschauen (`lookAt`), zu einer Figur gehen (`walk` + `toward`),
  aufeinander zugehen (`meet`); Zuhörer schauen den Sprecher an
- **8 Hintergründe**: Wohnzimmer, Zukunftsstadt, Zeitamt, Park, Klassenzimmer, Küche, Strand, Büro –
  je mit Tageszeit (`time`: morning, day, evening, night) und Hauptfarbe (`color`)
- **Übergänge** je Szene (`transition`): Schnitt, Blende, Wischen, Zoom
- **3 Stile**: Modern 2D Cartoon, Minimalist Cartoon, Comic Animation (Linienstärke, Farbpalette, Schattierung) –
  in der Story (`style`), im Video Generator oder mit `--stil`
- **Scene Director**: ein festes Regelwerk (keine KI) wählt fehlende Gesten, Kopfbewegungen, Blickziele, Kamera und
  Übergänge aus Gefühl, Text und Handlung; was in der Story steht, gilt
- Demo: [`demo/m6-animation/`](demo/m6-animation/) (Video, Kontaktbogen, Stile, Hintergründe, Übergänge)

![Drei Stile](demo/m6-animation/stile.png)

## Installation unter Windows

> **Unter Windows ungetestet.** Entwickelt und getestet wurde bisher in einer
> Linux-Umgebung. Die Schritte unten sind für Windows 10/11 geschrieben.
> Wenn etwas nicht klappt: Fehlermeldung und `logs\acf.log` mitschicken.

Benötigt werden: **Java 21**, **FFmpeg** (mit FFprobe), **Piper** und **deutsche Piper-Stimmen**.
Alle Befehle in der *Eingabeaufforderung* (cmd) im Projektordner ausführen.

### 1. Java 21 (JDK)

```bat
winget install EclipseAdoptium.Temurin.21.JDK
```

Alternativ von <https://adoptium.net/> herunterladen. Danach ein **neues** Fenster öffnen
und mit `java -version` prüfen (es muss „21“ erscheinen).

### 2. FFmpeg und FFprobe

```bat
winget install Gyan.FFmpeg
```

Alternativ ein „release essentials“-Paket von <https://www.gyan.dev/ffmpeg/builds/>
(verlinkt auf <https://ffmpeg.org/download.html>) nach `tools\ffmpeg\` entpacken, sodass
`tools\ffmpeg\bin\ffmpeg.exe` und `tools\ffmpeg\bin\ffprobe.exe` existieren.
Prüfen in einem neuen Fenster: `ffmpeg -version`.

### 3. Piper (Offline-Sprachausgabe)

1. Von <https://github.com/rhasspy/piper/releases/tag/2023.11.14-2> die Datei
   `piper_windows_amd64.zip` herunterladen.
2. In den Projektordner `tools\` entpacken, sodass die Datei `tools\piper\piper.exe`
   existiert (daneben liegen u. a. `espeak-ng-data` und `onnxruntime.dll`).

### 4. Deutsche Stimmen

Die Figur **Max** spricht mit der Stimme *thorsten*, die Drohne **NOVA** mit *kerstin*.
Pro Stimme werden zwei Dateien benötigt (`.onnx` und `.onnx.json`), beide in `tools\voices\`:

| Stimme | Quelle | Dateien |
|---|---|---|
| thorsten | <https://huggingface.co/rhasspy/piper-voices/tree/main/de/de_DE/thorsten/medium> | `de_DE-thorsten-medium.onnx`, `de_DE-thorsten-medium.onnx.json` |
| kerstin | <https://huggingface.co/rhasspy/piper-voices/tree/main/de/de_DE/kerstin/low> | `de_DE-kerstin-low.onnx`, `de_DE-kerstin-low.onnx.json` |

Liegen mehrere Qualitätsstufen einer Stimme im Ordner, wird automatisch die beste
verwendet (high > medium > low > x_low). Ältere Stimmen aus dem Piper-Release
[v0.0.2](https://github.com/rhasspy/piper/releases/tag/v0.0.2) (`de-thorsten-low.onnx` …)
funktionieren ebenfalls – diese verwendet die Cloud-Umgebung.

Lizenzen der Stimmen: siehe [assets/LIZENZEN.md](assets/LIZENZEN.md).

### Andere Speicherorte

Statt `tools\` können die Programme auch woanders liegen. Reihenfolge der Suche:

1. Kommandozeilen-Optionen `--ffmpeg`, `--ffprobe`, `--piper`, `--voices`
2. Umgebungsvariablen `ACF_FFMPEG`, `ACF_FFPROBE`, `ACF_PIPER`, `ACF_VOICES`
3. Projektordner `tools\ffmpeg\bin\`, `tools\ffmpeg\`, `tools\piper\`, `tools\voices\`
4. `PATH` (FFprobe wird zuerst neben FFmpeg gesucht)

## Video erzeugen

Windows (cmd):

```bat
gradlew.bat :app-cli:run --args="samples/story-zukunft.json out/"
```

Linux/macOS:

```bash
./gradlew :app-cli:run --args="samples/story-zukunft.json out/"
```

Beim ersten Start lädt Gradle sich selbst und die Bibliotheken herunter (Internet nötig;
danach offline). Die Erzeugung dauert je nach Rechner einige Minuten; der Fortschritt wird pro
Schritt mit geschätzter Restzeit angezeigt. Abbrechen mit **Strg+C**: laufende FFmpeg- und
Piper-Prozesse werden beendet, ein halbfertiges Video wird gelöscht (unter Linux getestet,
unter Windows ungetestet).

Alternativ das Programm einmal installieren und dann ohne Gradle starten
(im Projektordner, damit `tools\` gefunden wird):

```bat
gradlew.bat :app-cli:installDist
app-cli\build\install\acf\bin\acf.bat samples\story-zukunft.json out
```

Ergebnis im Ordner `out/`:

| Datei | Inhalt |
|---|---|
| `video.mp4` | das Video (1080x1920, 30 fps, H.264 + AAC, Untertitel eingebrannt) |
| `video.srt` | Untertitel als Textdatei |
| `qa-report.txt` | Ergebnis der automatischen Prüfung |
| `frames/standbild-1.png` … `-4.png`, `frames/uebersicht.png` | Standbilder bei 20/40/60/80 % zur Sichtkontrolle |
| `work/` | Zwischendateien (Sprachaufnahmen, Tonspur); bereits gesprochene Zeilen werden beim nächsten Lauf wiederverwendet |

Die technischen Prüfungen ersetzen keine Sichtkontrolle – bitte das Video ansehen.

### Optionen

| Option | Bedeutung |
|---|---|
| `STORY` | Story-Datei (JSON) |
| `AUSGABE` | Ausgabeordner (Standard: `out`) |
| `--ffmpeg`, `--ffprobe`, `--piper` | Pfad zum jeweiligen Programm |
| `--voices` | Ordner mit den Piper-Stimmen |
| `--threads N` | Anzahl paralleler Zeichen-Threads (Standard: Prozessorkerne − 1) |
| `--crf N` | Qualität des H.264-Videos, 0–51, kleiner = besser und größer (Standard: 20) |
| `--preset NAME` | x264-Voreinstellung, z. B. `fast`, `medium`, `slow` (Standard: `medium`) |
| `--help` | Hilfe mit allen Optionen und Rückgabewerten |

Rückgabewerte: `0` Video erzeugt und QA bestanden · `1` Video erzeugt, QA fehlgeschlagen ·
`2` Eingabe- oder Einrichtungsfehler (Story ungültig, Programme fehlen) ·
`3` Fehler während der Erzeugung · `4` Fehler beim KI-Anbieter · `130` abgebrochen.

## Video aus einem Thema (Claude)

> Ungetestet gegen die echte API (bisher nur mit Mock-Server getestet). Die Schlüsselablage
> in der Windows-Anmeldeinformationsverwaltung ist unter Windows ungetestet.

### Anthropic-Schlüssel besorgen und hinterlegen

1. In der Claude Console anmelden bzw. registrieren: <https://platform.claude.com/>
2. Guthaben aufladen – die API hat keine Gratisstufe: <https://platform.claude.com/settings/billing>
3. Schlüssel erstellen: <https://platform.claude.com/settings/keys> – am besten auf einen
   Arbeitsbereich (Workspace) beschränkt
4. Im Terminal (nicht über Gradle, sonst ist keine verdeckte Eingabe möglich):

```bat
gradlew.bat :app-cli:installDist
app-cli\build\install\acf\bin\acf.bat schluessel setzen
```

Der Schlüssel wird verdeckt eingegeben, in der Windows-Anmeldeinformationsverwaltung
gespeichert (Eintrag „AI Content Factory Pro“, Konto `anthropic`) und sofort mit einem
kostenlosen Verbindungstest geprüft. Angezeigt wird er nur maskiert (`sk-ant-…abcd`).
`acf schluessel pruefen` zeigt Quelle und testet die Verbindung, `acf schluessel loeschen`
entfernt ihn (mit Rückfrage). Ohne Windows (Linux, CI) liest das Programm stattdessen die
Umgebungsvariable `ANTHROPIC_API_KEY`; gespeichert wird dort nichts.

### Erzeugen

```bat
app-cli\build\install\acf\bin\acf.bat generieren --thema "Ein Roboter lernt Kochen" --genre comedy --laenge 90 out
```

Ablauf: Story-Entwurf mit Claude → Prüfung → Sprachausgabe und Messung der echten Länge →
bei Bedarf bis zu 2 Korrekturrunden → `out/story.json` → Video wie oben. Im Bild steht
„Skript: KI (Claude) – Stimme: Piper offline“. Zusätzliche Dateien in `out/`:

| Datei | Inhalt |
|---|---|
| `story.json` | die erzeugte Story (kann mit `acf out/story.json out2` erneut gerendert werden) |
| `ki-kosten.json`, `ki-kosten.txt` | jeder KI-Aufruf mit Modell, Tokens, Dauer und Kosten (ohne Inhalte) |

| Option | Bedeutung |
|---|---|
| `--thema TEXT` | freies Thema (Pflicht) |
| `--genre NAME` | z. B. `comedy`, `abenteuer`, `mystery` (Standard: `comedy`) |
| `--laenge SEKUNDEN` | Ziellänge 60–180, Toleranz ±15 % (Standard: 90) |
| `--modell ID` | Claude-Modell (Standard: `claude-opus-5-5`) |
| `--aufwand STUFE` | `low`, `medium`, `high`, `xhigh`, `max` (Standard: `medium`) |
| `--preise DATEI` | Preistabelle (Standard: `config/preise.json`) |
| `--zeitlimit SEKUNDEN` | Zeitlimit je Anfrage (Standard: 600) |
| `--projekt NAME` | Projekt, unter dem der Lauf gespeichert wird (Standard: `Standard`; gibt es auch ohne `generieren`) |
| `--aehnlichkeit WERT` | ab dieser Trigramm-Ähnlichkeit (0–1) gilt ein Thema als schon umgesetzt (Standard: 0.6) |
| `--trotzdem` | auch bei gleichem oder sehr ähnlichem Thema erzeugen |
| `--verlauf ANZAHL` | so viele frühere Themen bekommt Claude als „nicht wiederholen“ (Standard: 20, 0 = aus) |
| `--datenbank DATEI` | andere Verlaufsdatenbank (gibt es bei allen Befehlen, sonst `ACF_DB` oder `daten/acf.db`) |

Kosten: Die Preise stehen nicht im Code, sondern in [`config/preise.json`](config/preise.json)
mit Quelle (<https://platform.claude.com/docs/en/about-claude/pricing>) und Abrufdatum –
bei Preisänderungen dort anpassen. Ohne Schlüssel rendert `generieren` die Beispielgeschichte
und weist deutlich darauf hin, dass das Thema nicht umgesetzt wurde.

Bevor Claude gefragt wird, vergleicht das Programm das Thema mit allen Themen, aus denen
schon eine Story entstanden ist. Ist es gleich (nach Normalisierung: Groß-/Kleinschreibung,
Umlaute, Satzzeichen, Füllwörter) oder ähnlicher als der Schwellwert, bricht es ab, ohne etwas
an Claude zu senden, und listet die Treffer – hier für das Thema „Ein Robotter lernt kochen“:

```text
ÄHNLICHES THEMA: Zu diesem Thema gibt es schon 1 Story/Storys:
  - "Ein Roboter lernt Kochen" (Ähnlichkeit 87 %, Story 4 vom 03.12.2026 15:12:32)
```

## Verlauf: Läufe und Videos

Alle Läufe stehen in der SQLite-Datenbank `daten/acf.db` (wird beim ersten Start angelegt und
bei neuen Programmversionen automatisch migriert).

```bat
app-cli\build\install\acf\bin\acf.bat laeufe liste
app-cli\build\install\acf\bin\acf.bat laeufe zeigen 3
app-cli\build\install\acf\bin\acf.bat videos liste --projekt Standard
app-cli\build\install\acf\bin\acf.bat videos loeschen 3
```

| Befehl | Inhalt |
|---|---|
| `laeufe liste [--anzahl N]` | Läufe, neueste zuerst: Art, Thema bzw. Story-Datei, Dauer, Status |
| `laeufe zeigen ID` | ein Lauf mit allen Schritten (Status, Dauer, Fehler), Story, Figuren, KI-Aufrufen mit Kosten und Video |
| `videos liste [--projekt NAME] [--anzahl N]` | Videos mit Titel, Länge, QA-Ergebnis und ob die Datei noch da ist |
| `videos loeschen ID [--ja]` | löscht MP4 und Untertitel und den Eintrag (Rückfrage j/N, `--ja` ohne Rückfrage); Lauf und Story bleiben im Verlauf |

Ein Lauf, der auf „läuft (oder unterbrochen)“ steht, obwohl kein Programm mehr läuft, wurde
hart beendet (z. B. Absturz). Mit Strg+C abgebrochene Läufe stehen als „abgebrochen“ drin.

## Eigene Geschichte schreiben

Vorlage: [`samples/story-zukunft.json`](samples/story-zukunft.json). Unbekannte Felder und
ungültige Werte werden mit Zeilenangabe gemeldet; alle inhaltlichen Fehler werden gesammelt
ausgegeben, bevor etwas erzeugt wird.

| Feld | Erlaubte Werte |
|---|---|
| `characters[].preset` | `max` (Mensch), `nova` (Drohne) oder die Kennung einer eigenen Figur aus dem Character Studio (z. B. `lena`) – mitgelieferte Figuren stehen in `core/src/main/resources/characters/*.json`, eigene in der Datenbank |
| `style` | optional: `modern`, `minimalist`, `comic` |
| `scenes[].background` | `wohnzimmer`, `zukunftsstadt`, `zeitamt`, `park`, `klassenzimmer`, `kueche`, `strand`, `buero` |
| `scenes[].time`, `scenes[].color` | optional: Tageszeit `morning`, `day`, `evening`, `night`; Hauptfarbe `#RRGGBB` |
| `scenes[].camera` | `auto` (Standard, Scene Director), `static`, `push-in`, `pull-out`, `pan-left`, `pan-right` |
| `scenes[].transition` | `auto` (Standard), `cut`, `fade`, `wipe`, `zoom` – Übergang in diese Szene |
| `scenes[].characters[]` | `id`, `position` (0 = linker, 1 = rechter Bildrand), `entrance`: `none`, `from-left`, `from-right`, `fall` |
| `scenes[].props[]` | `type`: `portal`, optional `appearAtLine` (Zeilennummer, ab der es erscheint) |
| `scenes[].lines[]` | `speaker`, `text`, `emotion`: `neutral`, `happy`, `sad`, `angry`, `surprised`, `scared`, `confused` |
| `lines[].action` (Körper) | `talk`, `walk` (mit `to` = Position oder `toward` = Figur), `sit`, `jump-up`, `startle`, `meet` (mit `toward`); alt: `gesture`, `shrug`, `cheer` |
| `lines[].gesture` (Arme) | `explain`, `shrug`, `cheer`, `point`, `wave`, `none` – ohne Angabe wählt der Scene Director |
| `lines[].head` (Kopf) | `turn`, `nod`, `shake`, `none` – ohne Angabe wählt der Scene Director |
| `lines[].lookAt` | Figur, die der Sprecher anschaut (optional) |
| `scenes[].pauseBefore`, `pauseAfter`, `lines[].pauseAfter` | Pausen in Sekunden (0–5) |

Die Demo-Storys in `demo/m5-figuren/` und `demo/m6-animation/` verwenden die Figuren `lena`, `opa-karl`
und `mia`. Zum Nachbauen die Dateien `figur-*.json` im Character Studio mit „Importieren …“ laden oder per
Kommandozeile:

```bash
./gradlew :app-cli:run --args="figuren importieren demo/m6-animation/figur-lena.json demo/m6-animation/figur-mia.json demo/m6-animation/figur-opa-karl.json"
```

```bash
./gradlew :app-cli:run --args="demo/m6-animation/story.json out/ --stil comic"
```

## Figuren-Format

Eine Figur ist eine JSON-Datei im Format 2 (ältere Dateien ohne `formatVersion` werden beim Lesen
umgewandelt). Beispiel: [`demo/m5-figuren/figur-lena.json`](demo/m5-figuren/figur-lena.json).

| Feld | Werte |
|---|---|
| `formatVersion`, `presetVersion` | Version des Dateiformats (2) bzw. der Figur (steigt mit jeder gespeicherten Änderung) |
| `id`, `name` | Kennung (a–z, 0–9, `-`, `_`) und Anzeigename |
| `rig` | `human` (Mensch); `drone` nur für die mitgelieferte NOVA |
| `body` | `slim`, `average`, `sturdy` |
| `age` | `child`, `adult`, `senior` |
| `hairStyle` | `spiky`, `short`, `long`, `curly`, `bun`, `bald` |
| `top` | `tshirt`, `hoodie`, `shirt`, `sweater` |
| `bottom` | `pants`, `shorts`, `skirt` |
| `colors` | `skin`, `hair`, `top`, `bottom`, `shoes` (Pflicht), `eyes`, `outline` (optional), je `#RRGGBB` |
| `voice` | Piper-Stimme, fest für die Figur (derzeit `thorsten` oder `kerstin`) |
| `description`, `personality` | kurze Texte, die Claude beim Schreiben der Story sieht |
| `subtitleColor`, `scale`, `outlineWidth` | Untertitelfarbe, Größe (0,3–3), Strichstärke |

## Desktop-App starten

```bat
gradlew.bat :app-desktop:run
```

Linux/macOS (mit Bildschirm): `./gradlew :app-desktop:run`. Alternativ einmal
`gradlew.bat :app-desktop:installDist` und dann `app-desktop\build\install\acf-desktop\bin\acf-desktop.bat`
**aus dem Projektordner** starten (relative Pfade wie `daten/`, `tools/`, `config/` beziehen sich auf den
Arbeitsordner). Programme sucht die App wie die Kommandozeile in `tools/`, über `ACF_FFMPEG`, `ACF_FFPROBE`,
`ACF_PIPER`, `ACF_VOICES` oder im `PATH`; die Seite „Einstellungen“ zeigt, was gefunden wurde.

1. **Integrationen** → Anthropic-Schlüssel einfügen → „Hinzufügen“ → „Verbindung testen“
   (ohne Schlüssel geht weiter alles mit Story-Datei oder Beispielgeschichte).
2. **Video Generator** → Thema und Optionen wählen, Kostenschätzung ansehen → „Video erzeugen“.
3. Fortschritt beobachten; „Abbrechen“ stoppt sofort. Danach das Video in der App abspielen oder
   „Mit Standardplayer öffnen“. Jeder Lauf landet in `ausgabe/<Datum_Uhrzeit>/`.

Beim Start meldet JavaFX „Unsupported JavaFX configuration: classes were loaded from 'unnamed module'“ –
das ist harmlos (JavaFX liegt auf dem Klassenpfad).

## Build und Tests

```bat
gradlew.bat build
```

Linux/macOS: `./gradlew build`. Die Tests, die echte Programme brauchen (FFmpeg-Kodierung
und QA, Piper-Sprachausgabe), werden übersprungen, wenn FFmpeg bzw. Piper nicht gefunden werden.
Die Oberflächen-Tests laufen ohne Bildschirm (JavaFX Monocle, headless).
`./gradlew :app-desktop:screenshots` bedient die App headless, erzeugt dabei ein echtes Video und
legt Screenshots der Hauptseiten in `docs/screenshots/` ab (dauert einige Minuten).

## Entwicklung in der Cloud-Umgebung (Linux)

```bash
bash scripts/setup-cloud.sh
```

Das Skript installiert bei Bedarf Java 21 und FFmpeg (apt) sowie Piper und die Stimmen
*thorsten* und *kerstin* nach `tools/` (Prüfsummen werden kontrolliert). Danach wie oben
`./gradlew build` und `./gradlew :app-cli:run --args="samples/story-zukunft.json out/"`.

## Projektaufbau

| Modul | Aufgabe |
|---|---|
| `core` | Datenmodell (Story, Szenen, Dialogzeilen), JSON-Lesen und -Prüfen, Character-Presets, Zeitplan, Themen-Ähnlichkeit (Trigramme), Scene Director (Regelwerk) |
| `animation` | Figuren aus parametrisierbaren Vektorteilen (Rigs), Keyframes und Easing, Bewegungen in Ebenen, 7 Emotionen, Interaktionen, 8 Hintergrundvorlagen, Kamera, Übergänge, Stile |
| `audio` | Piper-Sprachausgabe, WAV-Verarbeitung, Lautstärkeverlauf für Lippenbewegung, Aufruf von FFmpeg/FFprobe |
| `render` | Bilder per Pipe an FFmpeg, Untertitel (SRT + eingebrannt), Pipeline Story → MP4, QA-Prüfung; gemeinsamer Ablauf `VideoWorkflow` (Story beschaffen, rendern, protokollieren) für Kommandozeile und Desktop |
| `ai` | `TextProvider` mit Anthropic-Implementierung (offizielles Java-SDK), Story-Erzeugung mit Prüfung und Längensteuerung, Preistabelle und Kosten, Schlüsselablage (Windows Credential Manager) |
| `persistence` | SQLite-Datenbank mit Flyway-Migrationen, Repositories für Projekte, Läufe, Stories, Videos und API-Aufrufe, Dublettenprüfung |
| `app-cli` | Kommandozeilen-Programm `acf` (`generieren`, `schluessel`, `videos`, `laeufe`, `figuren`) |
| `app-desktop` | Desktop-App (JavaFX): Dashboard, Video Generator, Character Studio, Integrationen, Einstellungen |

Festgelegte Technik und Arbeitsregeln: [CLAUDE.md](CLAUDE.md) · Produktvision: [docs/VISION.md](docs/VISION.md) ·
Meilensteine: [docs/MEILENSTEINE.md](docs/MEILENSTEINE.md) · Quellen der Integrationen:
[docs/INTEGRATIONEN.md](docs/INTEGRATIONEN.md).

## Fehlerbehebung

- **„Benötigte Programme fehlen“** – die Meldung nennt das fehlende Programm und wo es erhältlich ist.
  Pfade notfalls mit `--ffmpeg`, `--piper`, `--voices` angeben.
- **„Piper-Stimme … nicht gefunden“** – beide Dateien (`.onnx` und `.onnx.json`) müssen im
  Stimmenordner liegen; der Dateiname muss mit dem Sprachcode beginnen (z. B. `de_DE-thorsten-medium.onnx`).
- **„Der Anthropic-Schlüssel wurde abgelehnt (HTTP 401)“** – Schlüssel neu erstellen und in der
  Desktop-App unter „Integrationen“ bzw. mit `acf schluessel setzen` speichern. **HTTP 400 mit „anthropic-workspace-id“** – der Schlüssel ist
  für die ganze Organisation erstellt; einen auf einen Arbeitsbereich beschränkten Schlüssel verwenden.
- **„Abrechnungsproblem (HTTP 402)“ / „Ausgabenlimit erreicht“** – Guthaben bzw. Limits in der Claude Console prüfen.
- **„Wiedergabe in der App auf diesem System nicht möglich“** – „Mit Standardplayer öffnen“ verwenden.
  Unter Linux ohne Soundkarte hilft ein ALSA-Null-Gerät (`bash scripts/setup-cloud.sh` richtet es ein).
- **Details zu Fehlern** stehen in `logs/acf.log` (ohne Dialogtexte, Prompts und Schlüssel).

## Hinweis zu alten Dateien im Repository

Das Repository war zuvor eine GitHub-Lernvorlage (reveal.js-Folien). Deren Dateien
(`_config.yml`, `_includes/`, `_layouts/`, `_posts/`, `index.html`, `Gemfile*`, `node_modules/`,
`package-lock.json`, `script/`) werden von AI Content Factory Pro nicht verwendet und können
bei Bedarf entfernt werden.
