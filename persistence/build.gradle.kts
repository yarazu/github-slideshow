// Datenbank: SQLite (sqlite-jdbc) mit Flyway-Migrationen unter src/main/resources/db/migration.
// Speichert Projekte, Stories, Szenen, Figuren, Videos, Workflow-Läufe mit Schritten und KI-Aufrufe.
plugins {
    `java-library`
}

dependencies {
    api(project(":core"))
    implementation(libs.sqlite.jdbc)
    implementation(libs.flyway.core)
}
