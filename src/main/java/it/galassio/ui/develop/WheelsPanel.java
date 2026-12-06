package it.galassio.ui.develop;

import it.galassio.Theme;
import it.galassio.engine.Params;
import it.galassio.model.EditModel;
import it.galassio.undo.UndoManager;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** DaVinci Resolve style primary wheels: Lift, Gamma, Gain, Offset (hue/sat wheel + master). */
public final class WheelsPanel extends HBox {
    public WheelsPanel(EditModel edit, UndoManager undo) {
        setAlignment(Pos.CENTER);
        setSpacing(26);
        setPadding(new Insets(8, 14, 8, 14));
        setStyle("-fx-background-color: rgb(36,36,40); -fx-border-color: " + Theme.rgb(Theme.BORDER) + " transparent transparent transparent;");
        String[] titles = {"Lift", "Gamma", "Gain", "Offset"};
        for (int i = 0; i < 4; i++) {
            String w = Params.WHEELS[i];
            Label l = new Label(titles[i]);
            l.setStyle("-fx-font-size: 11px; -fx-font-weight: 700; -fx-text-fill: " + Theme.rgb(Theme.TEXT_PRIMARY) + ";");
            Label reset = new Label("\u21BA");
            reset.setStyle("-fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + "; -fx-cursor: hand;");
            reset.setOnMouseClicked(e -> {
                edit.prop("wh_" + w + "_hue").set(0);
                edit.prop("wh_" + w + "_sat").set(0);
                edit.prop("wh_" + w + "_lum").set(0);
            });
            HBox head = new HBox(6, l, reset);
            head.setAlignment(Pos.CENTER);
            GradingPanel.Wheel wheel = new GradingPanel.Wheel(edit.prop("wh_" + w + "_hue"), edit.prop("wh_" + w + "_sat"), undo);
            ParamSlider master = new ParamSlider(Params.get("wh_" + w + "_lum"), "Master", edit.prop("wh_" + w + "_lum"), undo, null);
            master.setPrefWidth(130);
            VBox box = new VBox(4, head, wheel, master);
            box.setAlignment(Pos.TOP_CENTER);
            getChildren().add(box);
        }
    }
}
