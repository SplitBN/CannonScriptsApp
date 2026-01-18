package dev.splityosis.cannonscriptsapp.app.util;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.prefs.Preferences;

public final class AppConfig {
    private static final String KEY = "scriptsDir";
    private static final Preferences PREFS = Preferences.userNodeForPackage(AppConfig.class);

    private AppConfig() {}

    public static Path defaultDir() {
        return Paths.get(System.getProperty("user.dir"), "scripts");
    }

    public static Path getScriptsDir() {
        String p = PREFS.get(KEY, "");
        if (p == null || p.isBlank()) return defaultDir();
        return Paths.get(p);
    }

    public static void setScriptsDir(Path dir) {
        PREFS.put(KEY, dir.toAbsolutePath().toString());
    }
}
