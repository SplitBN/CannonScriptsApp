package dev.splityosis.cannonscriptsapp.app.ui;

import dev.splityosis.cannonscriptsapp.app.util.ConsoleBuffer;
import dev.splityosis.cannonscriptsapp.core.meta.ScriptInfo;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import org.json.JSONObject;

import java.io.File;
import java.io.FileWriter;
import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.URL;
import java.security.CodeSource;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.jar.Attributes;
import java.util.jar.JarInputStream;
import java.util.jar.Manifest;

public class ScriptTab extends Tab {
    // NOTE: no extends Script here; supports shaded classes too
    private final Class<?> scriptClass;

    // resolved metadata
    private final String scriptName;
    private final String scriptDesc;
    private final String scriptAuthor;
    private final String scriptVersion;

    // UI/state
    private Thread worker;
    private final AtomicInteger resultIndex = new AtomicInteger(0);
    private final Label resultCount = new Label("Results: 0");
    private final Label status = new Label("Idle");
    private final ProgressIndicator spinner = new ProgressIndicator();
    private ConsoleBuffer buffer;

    public ScriptTab(Class<?> scriptClass) {
        this.scriptClass = scriptClass;

        this.scriptName    = resolveName(scriptClass);
        this.scriptDesc    = resolveDesc(scriptClass);
        this.scriptAuthor  = resolveAuthor(scriptClass);
        this.scriptVersion = resolveVersion(scriptClass);

        setText(scriptVersion.isBlank() ? scriptName : scriptName + "  v" + scriptVersion);
        setTooltip(new Tooltip(buildTooltip(scriptName, scriptVersion, scriptAuthor, scriptDesc)));
        setContent(build());
        setClosable(false);
    }

    public static final class EmptyTab extends Tab {
        public EmptyTab() {
            setText("No scripts found");
            setClosable(false);
            setContent(new Label("Drop script JARs into the configured scripts folder, then press Reload."));
        }
    }

    // ============================== UI BUILD ==============================

    private Pane build() {
        BorderPane root = new BorderPane();

        Object prototype = newInstance(); // only to read default field values
        ParamPaneBuilder.BuiltPane built = new ParamPaneBuilder().build(prototype);

        // actions bar
        Button run = new Button("Run");
        Button stop = new Button("Stop"); stop.setDisable(true);
        Button export = new Button("Export JSONL");
        Button clear = new Button("Clear");

        spinner.setPrefSize(18, 18);
        spinner.setVisible(false);
        status.getStyleClass().addAll("status-label", "chip");
        resultCount.getStyleClass().addAll("counter-label", "chip");

        Region spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(8, run, stop, export, clear, spacer, spinner, status, resultCount);
        actions.setPadding(new Insets(8));
        actions.getStyleClass().add("toolbar");

        // console
        JsonConsole console = new JsonConsole();
        console.setId("console");
        buffer = new ConsoleBuffer(console);

        // LEFT: author + description + params
        Label authorLbl = new Label(scriptAuthor.isBlank() ? "" : "Script by " + scriptAuthor);
        authorLbl.getStyleClass().add("meta-author");
        Label descLbl = new Label(scriptDesc);
        descLbl.setWrapText(true);
        descLbl.getStyleClass().add("meta-desc");

        VBox leftStack = new VBox(6);
        if (!authorLbl.getText().isBlank()) leftStack.getChildren().add(authorLbl);
        if (!scriptDesc.isBlank())          leftStack.getChildren().add(descLbl);
        leftStack.setId("params-pane");
        leftStack.setFillWidth(true);
        leftStack.getChildren().add(built.node);
        VBox.setVgrow(built.node, Priority.ALWAYS);

        SplitPane split = new SplitPane();
        split.getItems().addAll(leftStack, console);
        split.setDividerPositions(0.33);
        split.getStyleClass().add("h-split");

        root.setTop(actions);
        root.setCenter(split);

        // wiring
        run.setOnAction(e -> {
            if (worker != null && worker.isAlive()) return;

            console.clear();
            resultIndex.set(0);
            resultCount.setText("Results: 0");
            spinner.setVisible(true);
            status.setText("Running");
            run.setDisable(true);
            stop.setDisable(false);
            setInputsDisabled(built, true);
            buffer.start();

            Object instance = newInstance();
            for (ParamPaneBuilder.FieldBinding fb : built.bindings) {
                try {
                    Object val = fb.extractor.get();
                    if (val != null) fb.field.set(instance, val);
                } catch (Exception ex) {
                    error("Invalid value for " + fb.field.getName() + ": " + ex.getMessage());
                    spinner.setVisible(false);
                    status.setText("Idle");
                    run.setDisable(false);
                    stop.setDisable(true);
                    setInputsDisabled(built, false);
                    buffer.stop();
                    return;
                }
            }

            final boolean[] stoppedByUser = { false };

            // find run(ResultList-like) and build a matching ResultList
            Method runMethod = findRunMethod(scriptClass);
            if (runMethod == null) {
                error("No public void run(ResultList) found on " + scriptClass.getName());
                spinner.setVisible(false);
                status.setText("Idle");
                run.setDisable(false);
                stop.setDisable(true);
                setInputsDisabled(built, false);
                buffer.stop();
                return;
            }

            java.util.function.Consumer<JSONObject> onAdd = (jo) -> {
                int n = resultIndex.incrementAndGet();
                String s = "Result #" + n + "\n" + jo.toString(2) + "\n-------------------------\n";
                buffer.enqueue(s);
                Platform.runLater(() -> resultCount.setText("Results: " + n));
            };

            Object resultListArg;
            try {
                resultListArg = newResultListFor(runMethod, onAdd);
            } catch (Throwable ex) {
                error("Cannot create ResultList for " + scriptClass.getName() + ": " + ex.getMessage());
                spinner.setVisible(false);
                status.setText("Idle");
                run.setDisable(false);
                stop.setDisable(true);
                setInputsDisabled(built, false);
                buffer.stop();
                return;
            }

            worker = new Thread(() -> {
                try {
                    runMethod.invoke(instance, resultListArg);
                } catch (Throwable t) {
                    Platform.runLater(() -> error(t.toString()));
                } finally {
                    Platform.runLater(() -> {
                        spinner.setVisible(false);
                        int n = resultIndex.get();
                        if (n == 0) buffer.enqueue("No results found\n");
                        else        buffer.enqueue("Total results: " + n + "\n");
                        buffer.flushNow();
                        status.setText(stoppedByUser[0] ? "Stopped" : "Done");
                        run.setDisable(false);
                        stop.setDisable(true);
                        setInputsDisabled(built, false);
                        buffer.stop();
                    });
                }
            }, "script-runner");

            stop.setOnAction(ev -> {
                if (worker != null && worker.isAlive()) {
                    stoppedByUser[0] = true;
                    status.setText("Stopping…");
                    worker.interrupt();
                }
            });

            export.setOnAction(ev -> exportConsole(console));
            clear.setOnAction(ev -> console.clear());

            worker.setDaemon(true);
            worker.start();
        });

        return root;
    }

    private void setInputsDisabled(ParamPaneBuilder.BuiltPane built, boolean disabled) {
        for (ParamPaneBuilder.FieldBinding fb : built.bindings) fb.node.setDisable(disabled);
    }

    private void exportConsole(TextArea console) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Export results as JSONL");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON Lines (*.jsonl)", "*.jsonl"));
        File f = fc.showSaveDialog(getTabPane().getScene().getWindow());
        if (f == null) return;
        try (FileWriter w = new FileWriter(f)) {
            w.write(console.getText());
        } catch (Exception ex) {
            error("Export failed: " + ex.getMessage());
        }
    }

    private Object newInstance() {
        try { return scriptClass.getDeclaredConstructor().newInstance(); }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    private void error(String msg) {
        Alert a = new Alert(Alert.AlertType.ERROR, msg, ButtonType.OK);
        a.setHeaderText(null);
        a.showAndWait();
    }

    // ============================== REFLECTION HELPERS ==============================

    /** Find public void run(X) where X's simple name is "ResultList". */
    private static Method findRunMethod(Class<?> c) {
        for (Method m : c.getMethods()) {
            if (!m.getName().equals("run")) continue;
            if (m.getParameterCount() != 1)  continue;
            if (m.getReturnType() != void.class) continue;
            if ("ResultList".equals(m.getParameterTypes()[0].getSimpleName())) return m;
        }
        return null;
    }

    /** Create an instance of the run(..) parameter type and attach onAdd if available. */
    private static Object newResultListFor(Method runMethod, java.util.function.Consumer<JSONObject> onAdd) throws Exception {
        Class<?> rl = runMethod.getParameterTypes()[0];
        Constructor<?> ctor = rl.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object instance = ctor.newInstance();

        // Try shaded/normal setOnAdd(Consumer)
        try {
            Method setOnAdd = rl.getMethod("setOnAdd", java.util.function.Consumer.class);
            setOnAdd.invoke(instance, onAdd);
        } catch (NoSuchMethodException ignored) {
            // no streaming callback; results still accumulate internally
        }
        return instance;
    }

    // ============================== METADATA HELPERS ==============================

    private static String buildTooltip(String name, String ver, String author, String desc) {
        StringBuilder sb = new StringBuilder();
        sb.append(name);
        if (!ver.isBlank())    sb.append("  v").append(ver);
        if (!author.isBlank()) sb.append("\nby ").append(author);
        if (!desc.isBlank())   sb.append("\n\n").append(desc);
        return sb.toString();
    }

    private static String resolveName(Class<?> c) {
        ScriptInfo info = c.getAnnotation(ScriptInfo.class);
        if (info != null && !info.name().isBlank()) return info.name();
        String[] meta = reflectScriptInfoAny(c);
        if (meta != null && meta[0] != null && !meta[0].isBlank()) return meta[0];
        return c.getSimpleName();
    }

    private static String resolveDesc(Class<?> c) {
        ScriptInfo info = c.getAnnotation(ScriptInfo.class);
        if (info != null && !info.description().isBlank()) return info.description();
        String[] meta = reflectScriptInfoAny(c);
        return (meta != null && meta[1] != null) ? meta[1] : "";
    }

    private static String resolveAuthor(Class<?> c) {
        ScriptInfo info = c.getAnnotation(ScriptInfo.class);
        if (info != null && !info.author().isBlank()) return info.author();
        String[] meta = reflectScriptInfoAny(c);
        if (meta != null && meta[2] != null && !meta[2].isBlank()) return meta[2];
        String vendor = (c.getPackage() != null) ? c.getPackage().getImplementationVendor() : null;
        return vendor != null ? vendor : "";
    }

    private static String resolveVersion(Class<?> c) {
        ScriptInfo info = c.getAnnotation(ScriptInfo.class);
        if (info != null && !info.version().isBlank()) return info.version();

        String[] meta = reflectScriptInfoAny(c);
        if (meta != null && meta[3] != null && !meta[3].isBlank()) return meta[3];

        String v = (c.getPackage() != null) ? c.getPackage().getImplementationVersion() : null;
        if (v != null && !v.isBlank()) return v;

        try {
            CodeSource cs = c.getProtectionDomain().getCodeSource();
            if (cs != null) {
                URL url = cs.getLocation();
                try (JarInputStream jis = new JarInputStream(url.openStream())) {
                    Manifest m = jis.getManifest();
                    if (m != null) {
                        Attributes a = m.getMainAttributes();
                        String mv = a.getValue("Implementation-Version");
                        if (mv == null || mv.isBlank()) mv = a.getValue("Bundle-Version");
                        if (mv != null && !mv.isBlank()) return mv;
                    }
                }
            }
        } catch (Throwable ignored) {}
        return "";
    }

    /** Return [name, description, author, version] from ANY annotation whose simple name is ScriptInfo. */
    private static String[] reflectScriptInfoAny(Class<?> c) {
        try {
            for (Annotation a : c.getAnnotations()) {
                Class<?> at = a.annotationType();
                if (!"ScriptInfo".equals(at.getSimpleName())) continue;
                return new String[] {
                        safeAnnoValue(a,"name"),
                        safeAnnoValue(a,"description"),
                        safeAnnoValue(a,"author"),
                        safeAnnoValue(a,"version")
                };
            }
        } catch (Throwable ignored) {}
        return null;
    }
    private static String safeAnnoValue(Annotation a, String method) {
        try { return String.valueOf(a.annotationType().getMethod(method).invoke(a)); }
        catch (NoSuchMethodException e) { return null; }
        catch (Throwable t) { return null; }
    }
}
