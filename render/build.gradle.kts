// Rendering: Bilder per Pipe an FFmpeg, Untertitel (SRT + eingebrannt),
// Pipeline Story -> MP4 und automatischer QA-Check.
plugins {
    `java-library`
}

dependencies {
    api(project(":animation"))
    api(project(":audio"))
}
