package dev.splityosis.cannonscriptsapp.app.ui;

import javafx.scene.control.TextArea;
import org.json.JSONObject;

public class JsonConsole extends TextArea {
    public JsonConsole() {
        setEditable(false);
        setWrapText(false);
        setStyle("-fx-font-family: 'Consolas', 'Monospaced'; -fx-font-size: 12;");
    }
    public void append(JSONObject o) {
        appendText(o.toString(2) + System.lineSeparator());
    }

    public void appendPlain(String s) {
        appendText(s);
    }
}
