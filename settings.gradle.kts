plugins {
    // Lädt bei Bedarf automatisch ein passendes JDK 21 herunter (Gradle-Toolchains).
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.10.0"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "ai-content-factory-pro"

include("core", "animation", "audio", "render", "ai", "persistence", "app-cli", "app-desktop")
