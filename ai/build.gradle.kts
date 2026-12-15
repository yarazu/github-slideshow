// KI-Anbieter: Text-Provider (Anthropic Claude über das offizielle Java-SDK),
// Story-Erzeugung mit Prüfung und Längensteuerung, Preistabelle/Kosten,
// sichere Schlüsselablage (Windows Credential Manager über JNA).
plugins {
    `java-library`
    // Mock-Server für Tests (src/testFixtures, auch von app-cli genutzt)
    `java-test-fixtures`
}

dependencies {
    api(project(":core"))
    implementation(libs.anthropic.java)
    implementation(libs.openai.java)
    implementation(libs.jackson.databind)
    implementation(libs.java.keyring)
}
