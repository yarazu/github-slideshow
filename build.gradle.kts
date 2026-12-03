// Gemeinsame Einstellungen für alle Java-Module.
plugins {
    base
}

allprojects {
    group = "de.acf"
    version = "0.1.0-m1"
}

subprojects {
    plugins.withType<JavaPlugin> {
        extensions.configure<JavaPluginExtension> {
            toolchain.languageVersion = JavaLanguageVersion.of(21)
        }

        tasks.withType<JavaCompile>().configureEach {
            options.encoding = "UTF-8"
            options.compilerArgs.addAll(listOf("-Xlint:all,-serial,-processing", "-parameters"))
        }

        tasks.withType<Test>().configureEach {
            useJUnitPlatform()
            systemProperty("java.awt.headless", "true")
            testLogging {
                events("failed", "skipped")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }

        dependencies {
            "implementation"(libs.slf4j.api)
            "testImplementation"(platform(libs.junit.bom))
            "testImplementation"(libs.junit.jupiter)
            "testImplementation"(libs.assertj.core)
            "testRuntimeOnly"(libs.junit.platform.launcher)
            "testRuntimeOnly"(libs.logback.classic)
        }
    }
}
