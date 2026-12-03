// Audio: Piper-Sprachausgabe, WAV-Verarbeitung, Amplituden-Analyse für Lip-Sync,
// Aufruf von FFmpeg/FFprobe als externe Programme.
plugins {
    `java-library`
}

dependencies {
    api(project(":core"))
    implementation(libs.jackson.databind)
}
