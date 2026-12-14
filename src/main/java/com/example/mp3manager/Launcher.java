package com.example.mp3manager;

/**
 * Non-Application launcher entry point so shaded fat JARs and jpackage
 * launch JavaFX cleanly without module-path errors.
 */
public class Launcher {
    public static void main(String[] args) {
        Mp3MetadataManagerApp.main(args);
    }
}
