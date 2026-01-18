package dev.splityosis.cannonscriptsapp.app.util;

import java.io.IOException;
import java.lang.reflect.Modifier;
import java.lang.reflect.Method;
import java.lang.reflect.Constructor;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.URISyntaxException;
import java.nio.file.*;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public final class ScriptRegistry {

    /** Discover concrete classes in `cl` whose superclass chain contains a type named "Script". */
    public List<Class<?>> findIn(ClassLoader cl) {
        // If this is a URLClassLoader (your plugins), scan its URLs (jars/dirs).
        URL[] urls = urlsOf(cl);
        if (urls.length > 0) return scanUrls(cl, urls);

        // Fallback (core classes on AppClassLoader): scan current classpath entries.
        return scanClasspath(cl);
    }

    // -------------------- impl --------------------

    private static URL[] urlsOf(ClassLoader cl) {
        if (cl instanceof URLClassLoader urlcl) return urlcl.getURLs();
        try {
            var m = cl.getClass().getMethod("getURLs"); // some custom loaders expose this
            m.setAccessible(true);
            return (URL[]) m.invoke(cl);
        } catch (Throwable ignore) {
            return new URL[0];
        }
    }

    private static List<Class<?>> scanClasspath(ClassLoader cl) {
        String cp = System.getProperty("java.class.path", "");
        if (cp.isEmpty()) return List.of();
        String[] parts = cp.split(System.getProperty("path.separator"));
        List<URL> urlList = new ArrayList<>();
        for (String p : parts) {
            try { urlList.add(Paths.get(p).toUri().toURL()); } catch (Exception ignore) {}
        }
        return scanUrls(cl, urlList.toArray(new URL[0]));
    }

    private static List<Class<?>> scanUrls(ClassLoader cl, URL[] urls) {
        Set<String> classNames = new LinkedHashSet<>();
        for (URL url : urls) {
            try {
                Path p = Paths.get(url.toURI());
                if (Files.isDirectory(p)) collectFromDir(p, classNames);
                else if (p.toString().endsWith(".jar")) collectFromJar(p, classNames);
            } catch (URISyntaxException ignore) {}
        }

        List<Class<?>> out = new ArrayList<>();
        for (String cn : classNames) {
            try {
                Class<?> k = Class.forName(cn, false, cl);
                if (acceptScript(k)) out.add(k);
            } catch (Throwable ignore) { /* skip unloadable */ }
        }
        return out;
    }

    private static void collectFromDir(Path root, Set<String> out) {
        try {
            if (!Files.exists(root)) return;
            Files.walk(root)
                    .filter(f -> f.toString().endsWith(".class"))
                    .filter(f -> !f.getFileName().toString().contains("$")) // skip inner/anon
                    .forEach(f -> {
                        String rel = root.relativize(f).toString();
                        String cn = rel.substring(0, rel.length() - 6).replace('\\', '.').replace('/', '.');
                        out.add(cn);
                    });
        } catch (IOException ignore) {}
    }

    private static void collectFromJar(Path jar, Set<String> out) {
        try (JarFile jf = new JarFile(jar.toFile())) {
            Enumeration<JarEntry> en = jf.entries();
            while (en.hasMoreElements()) {
                JarEntry e = en.nextElement();
                if (e.isDirectory()) continue;
                String name = e.getName();
                if (!name.endsWith(".class")) continue;
                if (name.contains("$")) continue; // skip inner/anon
                String cn = name.substring(0, name.length() - 6).replace('/', '.');
                out.add(cn);
            }
        } catch (IOException ignore) {}
    }

    /** Accept if: concrete, not interface, and any superclass in the chain has simpleName == "Script". */
    private static boolean acceptScript(Class<?> k) {
        if (k.isInterface()) return false;
        if (Modifier.isAbstract(k.getModifiers())) return false;
        if (!inheritsScriptByName(k)) return false;
        // optional: prefer classes with public no-arg ctor (your scripts do)
        try { Constructor<?> c = k.getDeclaredConstructor(); if (!Modifier.isPublic(c.getModifiers())) return false; }
        catch (NoSuchMethodException e) { return false; }
        return hasRunWithResultList(k);
    }

    private static boolean inheritsScriptByName(Class<?> k) {
        for (Class<?> cur = k; cur != null; cur = cur.getSuperclass()) {
            if ("Script".equals(cur.getSimpleName())) return true;
        }
        return false;
    }

    private static boolean hasRunWithResultList(Class<?> k) {
        for (Method m : k.getMethods()) {
            if (!m.getName().equals("run")) continue;
            if (m.getReturnType() != void.class) continue;
            if (m.getParameterCount() != 1) continue;
            if ("ResultList".equals(m.getParameterTypes()[0].getSimpleName())) return true;
        }
        return false;
    }
}
