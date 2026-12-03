#!/usr/bin/env bash
# =============================================================================
# AI Content Factory Pro – Einrichtung der Linux-Cloud-Umgebung
#
# Installiert (nur falls nötig, mehrfach ausführbar):
#   - Java 21 (OpenJDK) und FFmpeg/FFprobe über apt
#   - Piper (Offline-Sprachausgabe) nach ./tools/piper
#   - deutsche Piper-Stimmen nach ./tools/voices
#       thorsten (männlich, Lizenz CC0) und kerstin (weiblich, Lizenz CC0)
#   - ALSA-Null-Gerät (~/.asoundrc), damit der Videoplayer der Desktop-App ohne
#     Soundkarte startet
#
# Quellen:
#   Piper-Programm: https://github.com/rhasspy/piper/releases/tag/2023.11.14-2
#   Stimmen:        https://github.com/rhasspy/piper/releases/tag/v0.0.2
#   (Die aktuellen Stimmen liegen auf huggingface.co/rhasspy/piper-voices;
#    dieser Host ist in der Cloud-Umgebung gesperrt, deshalb die GitHub-Quelle.)
#
# Aufruf: bash scripts/setup-cloud.sh
# =============================================================================
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TOOLS="$ROOT/tools"
DOWNLOADS="$TOOLS/.downloads"

PIPER_RELEASE="2023.11.14-2"
PIPER_ARCHIVE="piper_linux_x86_64.tar.gz"
PIPER_SHA256="a50cb45f355b7af1f6d758c1b360717877ba0a398cc8cbe6d2a7a3a26e225992"

VOICE_RELEASE="v0.0.2"
# Name der Stimme : SHA-256 des Archivs
VOICES=(
  "thorsten-low:4d052a7726b77719d0dbc66c845f1d0fe4432bfbd26f878f6dd0883d49e9e43d"
  "kerstin-low:d8ea72fbc0c21db828e901777ba7bb5dff7c843bb943ad19f34c9700b96a8182"
)

log() { printf '\n==> %s\n' "$*"; }

download() { # url ziel sha256
  local url="$1" target="$2" sha="$3"
  if [[ -f "$target" ]] && echo "$sha  $target" | sha256sum -c --status; then
    return 0
  fi
  echo "    lade $url"
  curl -fsSL --retry 4 --retry-delay 3 -o "$target.part" "$url"
  if ! echo "$sha  $target.part" | sha256sum -c --status; then
    echo "FEHLER: Prüfsumme von $(basename "$target") stimmt nicht." >&2
    rm -f "$target.part"
    exit 1
  fi
  mv "$target.part" "$target"
}

java_major() {
  java -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1
}

# --- 1. Systempakete ---------------------------------------------------------
log "Prüfe Java 21 und FFmpeg"
APT_PACKAGES=()
if ! command -v java >/dev/null 2>&1 || [[ "$(java_major)" -lt 21 ]]; then
  APT_PACKAGES+=(openjdk-21-jdk-headless)
fi
if ! command -v ffmpeg >/dev/null 2>&1 || ! command -v ffprobe >/dev/null 2>&1; then
  APT_PACKAGES+=(ffmpeg)
fi
if ((${#APT_PACKAGES[@]})); then
  echo "    installiere: ${APT_PACKAGES[*]}"
  SUDO=""
  if [[ "$(id -u)" -ne 0 ]]; then SUDO="sudo"; fi
  $SUDO apt-get update -qq
  DEBIAN_FRONTEND=noninteractive $SUDO apt-get install -y -qq "${APT_PACKAGES[@]}"
fi
echo "    Java:   $(java -version 2>&1 | grep -m1 ' version ')"
echo "    FFmpeg: $(ffmpeg -version | head -1)"

# --- 2. Piper ----------------------------------------------------------------
mkdir -p "$TOOLS" "$DOWNLOADS" "$TOOLS/voices"
log "Prüfe Piper ($PIPER_RELEASE)"
if [[ ! -x "$TOOLS/piper/piper" ]]; then
  download "https://github.com/rhasspy/piper/releases/download/$PIPER_RELEASE/$PIPER_ARCHIVE" \
    "$DOWNLOADS/$PIPER_ARCHIVE" "$PIPER_SHA256"
  tar -xzf "$DOWNLOADS/$PIPER_ARCHIVE" -C "$TOOLS"
fi
echo "    $TOOLS/piper/piper"

# --- 3. Deutsche Stimmen -----------------------------------------------------
log "Prüfe deutsche Stimmen"
for entry in "${VOICES[@]}"; do
  name="${entry%%:*}"
  sha="${entry##*:}"
  if [[ ! -f "$TOOLS/voices/de-$name.onnx" || ! -f "$TOOLS/voices/de-$name.onnx.json" ]]; then
    archive="voice-de-$name.tar.gz"
    download "https://github.com/rhasspy/piper/releases/download/$VOICE_RELEASE/$archive" \
      "$DOWNLOADS/$archive" "$sha"
    tmp="$(mktemp -d)"
    tar -xzf "$DOWNLOADS/$archive" -C "$tmp"
    mv "$tmp/de-$name.onnx" "$tmp/de-$name.onnx.json" "$TOOLS/voices/"
    mv "$tmp/MODEL_CARD" "$TOOLS/voices/de-$name.MODEL_CARD.md"
    rm -rf "$tmp"
  fi
  echo "    $TOOLS/voices/de-$name.onnx"
done

# --- 4. Audiogerät für JavaFX-Medienwiedergabe --------------------------------
# Die Cloud-Umgebung hat keine Soundkarte. Damit der Videoplayer der Desktop-App
# (JavaFX Media) hier testbar ist, wird ALSA auf ein Null-Gerät umgeleitet (Ton
# wird verworfen). Eine vorhandene ~/.asoundrc bleibt unverändert.
if [[ ! -e "$HOME/.asoundrc" ]]; then
  printf 'pcm.!default { type null }\n' > "$HOME/.asoundrc"
  echo "    ~/.asoundrc: ALSA-Null-Gerät eingerichtet"
fi

# --- 5. Funktionstest --------------------------------------------------------
log "Funktionstest Piper"
TEST_WAV="$(mktemp --suffix=.wav)"
echo "Hallo, ich bin Max." | "$TOOLS/piper/piper" --quiet \
  --model "$TOOLS/voices/de-thorsten-low.onnx" --output_file "$TEST_WAV" >/dev/null 2>&1
DURATION="$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$TEST_WAV")"
rm -f "$TEST_WAV"
echo "    Testsatz erzeugt (${DURATION} s)"

rm -rf "$DOWNLOADS"
log "Fertig. Nächste Schritte:"
echo "    ./gradlew build"
echo "    ./gradlew :app-cli:run --args=\"samples/story-zukunft.json out/\""
echo "    ./gradlew :app-desktop:screenshots   (Screenshots der Desktop-App, headless)"
