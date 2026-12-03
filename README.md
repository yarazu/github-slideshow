# AI Content Factory Pro

Desktop-Anwendung (Windows zuerst), die aus einem Thema automatisch ein animiertes
2D-Cartoon-Video (60–180 s, 9:16, mit Stimme und Untertiteln) als MP4 erzeugt.

> **Stand: Meilenstein 1 – Offline-Prototyp.** Es gibt noch keine Oberfläche und keine
> KI-Anbindung. Ein Kommandozeilen-Befehl macht aus einer fertigen Beispielgeschichte
> (JSON) ein Video – komplett offline, ohne API-Schlüssel. Alle Ergebnisse sind ein
> **„lokaler Test ohne KI-Anbieter“**. Was genau funktioniert, steht in
> [docs/STATUS.md](docs/STATUS.md).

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
`3` Fehler während der Erzeugung · `130` abgebrochen.

## Eigene Geschichte schreiben

Vorlage: [`samples/story-zukunft.json`](samples/story-zukunft.json). Unbekannte Felder und
ungültige Werte werden mit Zeilenangabe gemeldet; alle inhaltlichen Fehler werden gesammelt
ausgegeben, bevor etwas erzeugt wird.

| Feld | Erlaubte Werte |
|---|---|
| `characters[].preset` | `max` (Mensch), `nova` (Drohne) – Aussehen und Stimme stehen in `core/src/main/resources/characters/*.json` |
| `scenes[].background` | `wohnzimmer`, `zukunftsstadt`, `zeitamt` |
| `scenes[].camera` | `static`, `push-in`, `pull-out`, `pan-left`, `pan-right` |
| `scenes[].characters[]` | `id`, `position` (0 = linker, 1 = rechter Bildrand), `entrance`: `none`, `from-left`, `from-right`, `fall` |
| `scenes[].props[]` | `type`: `portal`, optional `appearAtLine` (Zeilennummer, ab der es erscheint) |
| `scenes[].lines[]` | `speaker`, `text`, `emotion`: `neutral`, `happy`, `surprised`; `action`: `talk`, `gesture`, `shrug`, `cheer`, `walk` (mit Zielposition `to`); optional `pauseAfter` |
| `scenes[].pauseBefore`, `pauseAfter` | Pausen in Sekunden (0–5) |

## Build und Tests

```bat
gradlew.bat build
```

Linux/macOS: `./gradlew build`. Die Tests, die echte Programme brauchen (FFmpeg-Kodierung
und QA, Piper-Sprachausgabe), werden übersprungen, wenn FFmpeg bzw. Piper nicht gefunden werden.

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
| `core` | Datenmodell (Story, Szenen, Dialogzeilen), JSON-Lesen und -Prüfen, Character-Presets, Zeitplan |
| `animation` | Figuren aus Einzelteilen (Rigs), Keyframes und Easing, Bewegungen, Emotionen, Hintergründe, Kamera |
| `audio` | Piper-Sprachausgabe, WAV-Verarbeitung, Lautstärkeverlauf für Lippenbewegung, Aufruf von FFmpeg/FFprobe |
| `render` | Bilder per Pipe an FFmpeg, Untertitel (SRT + eingebrannt), Pipeline Story → MP4, QA-Prüfung |
| `app-cli` | Kommandozeilen-Programm `acf` |

Festgelegte Technik und Arbeitsregeln: [CLAUDE.md](CLAUDE.md) · Produktvision: [docs/VISION.md](docs/VISION.md) ·
Meilensteine: [docs/MEILENSTEINE.md](docs/MEILENSTEINE.md) · Quellen der Integrationen:
[docs/INTEGRATIONEN.md](docs/INTEGRATIONEN.md).

## Fehlerbehebung

- **„Benötigte Programme fehlen“** – die Meldung nennt das fehlende Programm und wo es erhältlich ist.
  Pfade notfalls mit `--ffmpeg`, `--piper`, `--voices` angeben.
- **„Piper-Stimme … nicht gefunden“** – beide Dateien (`.onnx` und `.onnx.json`) müssen im
  Stimmenordner liegen; der Dateiname muss mit dem Sprachcode beginnen (z. B. `de_DE-thorsten-medium.onnx`).
- **Details zu Fehlern** stehen in `logs/acf.log` (ohne Dialogtexte und ohne Schlüssel).

## Hinweis zu alten Dateien im Repository

Das Repository war zuvor eine GitHub-Lernvorlage (reveal.js-Folien). Deren Dateien
(`_config.yml`, `_includes/`, `_layouts/`, `_posts/`, `index.html`, `Gemfile*`, `node_modules/`,
`package-lock.json`, `script/`) werden von AI Content Factory Pro nicht verwendet und können
bei Bedarf entfernt werden.
