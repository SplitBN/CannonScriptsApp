package dev.splityosis.cannonscriptsapp.app.util;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

public final class PluginLoader {
    private PluginLoader() {}
    public static ClassLoader buildPluginsClassLoader(Path dir) {
        try {
            if (!Files.exists(dir)) Files.createDirectories(dir);
            List<URL> urls = new ArrayList<>();
            try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.jar")) {
                for (Path p : ds) urls.add(p.toUri().toURL());
            }
            if (urls.isEmpty()) return Thread.currentThread().getContextClassLoader();
            return new URLClassLoader(urls.toArray(new URL[0]), Thread.currentThread().getContextClassLoader());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
