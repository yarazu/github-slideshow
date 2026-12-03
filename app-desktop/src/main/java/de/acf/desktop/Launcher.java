package de.acf.desktop;

import javafx.application.Application;

/**
 * Startklasse. Sie erbt bewusst nicht von {@link Application}: So startet JavaFX auch vom
 * Klassenpfad (ohne Modulpfad), wie bei {@code gradlew :app-desktop:run} und im Installer.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(DesktopApp.class, args);
    }
}
