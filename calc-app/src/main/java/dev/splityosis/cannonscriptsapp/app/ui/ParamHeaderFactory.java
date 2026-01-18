package dev.splityosis.cannonscriptsapp.app.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.util.Duration;

public final class ParamHeaderFactory {

    public static Node buildHeader(String labelText, String helpText) {
        Label label = new Label(labelText);
        label.getStyleClass().add("param-label");

        if (helpText == null || helpText.isBlank()) {
            return label; // no help → just the label
        }

        Label help = new Label("?");
        help.getStyleClass().add("param-help-icon");
        help.setMnemonicParsing(false);

        Tooltip tip = new Tooltip(helpText);
        tip.setShowDelay(Duration.millis(120));
        tip.setHideDelay(Duration.millis(80));
        tip.setShowDuration(Duration.seconds(30));
        tip.setWrapText(true);
        tip.setMaxWidth(360);
        help.setTooltip(tip);

        HBox header = new HBox(6, label, help);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("param-header");
        return header;
    }
}
