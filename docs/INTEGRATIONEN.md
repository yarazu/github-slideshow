# Integrationen und Quellen

Für jede externe Integration: verwendete Schnittstelle, offizielle Dokumentation und Teststand.
In Meilenstein 1 gibt es **keine Cloud-Dienste und keine API-Schlüssel** – nur lokale Programme.

## FFmpeg / FFprobe (lokale Programme)

Aufruf als externer Prozess (`audio/.../ExternalProcess.java`), Pfad konfigurierbar
(`--ffmpeg`, `--ffprobe`, `ACF_FFMPEG`, `ACF_FFPROBE`, `tools/`, `PATH`).

| Verwendung | Code | Dokumentation |
|---|---|---|
| Rohbilder per Pipe (`-f rawvideo -pix_fmt bgr0 -s WxH -framerate 30 -i pipe:0`) | `render/.../encode/FfmpegVideoEncoder.java` | <https://ffmpeg.org/ffmpeg-formats.html#rawvideo>, <https://ffmpeg.org/ffmpeg.html> |
| H.264 mit libx264 (`-preset`, `-tune animation`, `-crf`, `-pix_fmt yuv420p`, `-g`) | `FfmpegVideoEncoder.java` | <https://trac.ffmpeg.org/wiki/Encode/H.264>, <https://ffmpeg.org/ffmpeg-codecs.html#libx264_002c-libx264rgb> |
| AAC-Ton (`-c:a aac -b:a 160k -ar 48000 -ac 2`) | `FfmpegVideoEncoder.java` | <https://trac.ffmpeg.org/wiki/Encode/AAC>, <https://ffmpeg.org/ffmpeg-codecs.html#aac> |
| MP4 mit `-movflags +faststart`, Metadaten `title`/`comment` | `FfmpegVideoEncoder.java` | <https://ffmpeg.org/ffmpeg-formats.html#mov_002c-mp4_002c-ismv> |
| Umwandlung der Sprachaufnahmen in WAV mono 48 kHz (`-ac 1 -ar 48000 -c:a pcm_s16le`) | `audio/.../ffmpeg/Ffmpeg.java` | <https://ffmpeg.org/ffmpeg.html#Audio-Options> |
| Schwarzbild-Prüfung (`blackdetect=d=0.1:pix_th=0.10`) | `render/.../qa/QaCheck.java` | <https://ffmpeg.org/ffmpeg-filters.html#blackdetect> |
| Lautstärke-Prüfung (`volumedetect`) | `QaCheck.java` | <https://ffmpeg.org/ffmpeg-filters.html#volumedetect> |
| Einzelbild-Export (`-ss T -i video -frames:v 1 bild.png`) | `QaCheck.java` | <https://ffmpeg.org/ffmpeg.html#Main-options> |
| Medien-Infos als JSON (`-v error -print_format json -show_format -show_streams`) | `audio/.../ffmpeg/Ffprobe.java` | <https://ffmpeg.org/ffprobe.html> |

Teststand: lokal getestet mit FFmpeg 6.1.1 (Ubuntu-Paket) in der Linux-Cloud-Umgebung –
Unit-Tests mit echter Kodierung (`EncodeAndQaIntegrationTest`) und vollständiger Videolauf.
Unter Windows ungetestet.

## Piper (lokale Offline-Sprachausgabe)

| Punkt | Wert |
|---|---|
| Programm | Piper 2023.11.14-2, <https://github.com/rhasspy/piper/releases/tag/2023.11.14-2> |
| Aufruf | `piper --model M.onnx --config M.onnx.json --output_file A.wav [--espeak_data DIR]`, Text über die Standardeingabe (UTF-8) – siehe <https://github.com/rhasspy/piper#usage> und `piper --help` |
| Code | `audio/.../piper/PiperTts.java`, Stimmensuche `PiperVoiceCatalog.java` |
| Stimmen | aktuell: <https://huggingface.co/rhasspy/piper-voices> (Dateien `de_DE-<name>-<qualität>.onnx` + `.onnx.json`); in der Cloud verwendet: Release v0.0.2, <https://github.com/rhasspy/piper/releases/tag/v0.0.2> |
| Besonderheit | Stimmen aus v0.0.2 enthalten in `phoneme_id_map` nur „ç“; das aktuelle Piper zerlegt es in „c“ + U+0327. `PiperVoiceCatalog` schreibt dann eine korrigierte Kopie der Konfiguration (Original bleibt unverändert). |

Teststand: lokal getestet (Linux, Stimmen thorsten-low und kerstin-low) – `PiperIntegrationTest`
und vollständiger Videolauf. Windows-Version von Piper und Stimmen von Hugging Face: ungetestet.

## Cloud-Dienste und API-Schlüssel

Keine in Meilenstein 1. Die Anbindung von Claude (Skripterzeugung) und die sichere
Schlüsselablage folgen in Meilenstein 2.
