package dev.splityosis.cannonscriptsapp.app;

import com.sun.javafx.css.PseudoClassState;
import dev.splityosis.cannonscriptsapp.app.ui.ScriptTab;
import dev.splityosis.cannonscriptsapp.app.util.AppConfig;
import dev.splityosis.cannonscriptsapp.app.util.PluginLoader;
import dev.splityosis.cannonscriptsapp.app.util.ScriptRegistry;
import dev.splityosis.cannonscriptsapp.core.Script;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class MainApp extends Application {

    private final TabPane tabs = new TabPane();
    private final ScriptRegistry registry = new ScriptRegistry();

    private Path scriptsDir;
    private Label dirLabel;

    @Override
    public void start(Stage stage) {
        stage.setTitle("Cannon Scripts");
        stage.getIcons().add(new Image("cannoncalc.png"));


        // load or init scripts directory
        scriptsDir = ensureDir(AppConfig.getScriptsDir());

        // toolbar
        Button reload = new Button("Reload");
        reload.setOnAction(e -> reloadScripts());

        Button openFolder = new Button("Open Folder");
        openFolder.setOnAction(e -> openScriptsFolder());

        Button changeFolder = new Button("Change Folder…");
        changeFolder.setOnAction(e -> {
            DirectoryChooser dc = new DirectoryChooser();
            dc.setTitle("Select scripts folder");
            File init = scriptsDir.toFile();
            if (init.exists() && init.isDirectory()) dc.setInitialDirectory(init);
            File chosen = dc.showDialog(stage);
            if (chosen != null) {
                scriptsDir = ensureDir(chosen.toPath());
                AppConfig.setScriptsDir(scriptsDir);
                updateDirLabel();
                reloadScripts();
            }
        });

        dirLabel = new Label();
        dirLabel.getStyleClass().add("counter-label"); // neon look in your CSS
        dirLabel.setTooltip(new Tooltip());
        updateDirLabel();

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        ToolBar bar = new ToolBar(reload, openFolder, changeFolder, spacer, dirLabel);
        bar.getStyleClass().add("toolbar");

        tabs.setTabMinHeight(36);
        tabs.setTabMaxHeight(36);

        BorderPane root = new BorderPane(tabs, bar, null, null, null);
        Scene scene = new Scene(root, 1200, 800);
        // load your theme (pick one)
        scene.getStylesheets().add(
                getClass().getResource("/style/neon-cyber-3.css").toExternalForm()
        );
        stage.setScene(scene);
        stage.show();

        reloadScripts();
    }

    private void updateDirLabel() {
        String full = scriptsDir.toAbsolutePath().toString();
        String shorty = abbreviatePath(full, 64);
        dirLabel.setText(shorty);
        dirLabel.getTooltip().setText(full);
    }

    private static String abbreviatePath(String p, int max) {
        if (p.length() <= max) return p;
        // keep start + end
        int keep = Math.max(10, max / 3);
        return p.substring(0, keep) + " … " + p.substring(p.length() - keep);
    }

    private Path ensureDir(Path dir) {
        try {
            if (!Files.exists(dir)) Files.createDirectories(dir);
            return dir;
        } catch (IOException e) {
            throw new RuntimeException("Cannot create scripts dir: " + dir, e);
        }
    }

    private void openScriptsFolder() {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(scriptsDir.toFile());
            } else {
                // fallback per OS
                String os = System.getProperty("os.name").toLowerCase();
                if (os.contains("win")) {
                    new ProcessBuilder("explorer.exe", scriptsDir.toAbsolutePath().toString()).start();
                } else if (os.contains("mac")) {
                    new ProcessBuilder("open", scriptsDir.toAbsolutePath().toString()).start();
                } else {
                    new ProcessBuilder("xdg-open", scriptsDir.toAbsolutePath().toString()).start();
                }
            }
        } catch (Exception e) {
            new Alert(Alert.AlertType.ERROR, "Failed to open folder:\n" + e, ButtonType.OK).showAndWait();
        }
    }

    private void reloadScripts() {
        tabs.getTabs().clear();

        // 1) core
        List<Class<?>> core = registry.findIn(getClass().getClassLoader());

        // 2) plugins
        ClassLoader pluginCl = PluginLoader.buildPluginsClassLoader(scriptsDir);
        List<Class<?>> plugins = registry.findIn(pluginCl);

        // dedupe by FQCN
        java.util.Set<String> seen = new java.util.LinkedHashSet<>();
        java.util.function.Consumer<Class<?>> add = cls -> {
            if (seen.add(cls.getName())) tabs.getTabs().add(new ScriptTab(cls));
        };

        core.forEach(add);
        plugins.forEach(add);

        if (tabs.getTabs().isEmpty()) tabs.getTabs().add(new ScriptTab.EmptyTab());
    }


    public static void main(String[] args) { launch(args); }
}
