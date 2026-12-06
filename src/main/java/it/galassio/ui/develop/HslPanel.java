package it.galassio.ui.develop;

import it.galassio.engine.Params;
import it.galassio.model.EditModel;
import it.galassio.undo.UndoManager;
import javafx.geometry.Pos;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.scene.paint.Color;

/** HSL colour mixer: eight colour bands x Hue / Saturation / Luminance. */
public final class HslPanel extends VBox {
    private static final Color[] SWATCH = {
        Color.web("#ff3b30"), Color.web("#ff9500"), Color.web("#ffd60a"), Color.web("#34c759"),
        Color.web("#32d4d4"), Color.web("#2f7bff"), Color.web("#9b59ff"), Color.web("#ff4fcf")
    };
    private final VBox rows = new VBox(8);
    private final EditModel edit;
    private final UndoManager undo;
    private String kind = "hue";

    public HslPanel(EditModel edit, UndoManager undo) {
        this.edit = edit;
        this.undo = undo;
        setSpacing(8);
        ToggleGroup g = new ToggleGroup();
        HBox tabs = new HBox(4);
        tabs.setAlignment(Pos.CENTER_LEFT);
        String[][] modes = {{"hue", "Hue"}, {"sat", "Saturation"}, {"lum", "Luminance"}};
        for (String[] m : modes) {
            ToggleButton b = new ToggleButton(m[1]);
            b.setToggleGroup(g);
            b.setSelected(m[0].equals(kind));
            b.setFocusTraversable(false);
            b.setStyle("-fx-font-size: 10px; -fx-padding: 3 8 3 8;");
            b.setOnAction(e -> {
                if (!b.isSelected()) {
                    b.setSelected(true);
                }
                kind = m[0];
                rebuild();
            });
            tabs.getChildren().add(b);
        }
        getChildren().addAll(tabs, rows);
        rebuild();
    }

    private void rebuild() {
        rows.getChildren().clear();
        for (int b = 0; b < Params.BANDS.length; b++) {
            String id = Params.hsl(kind, b);
            Rectangle sw = new Rectangle(8, 8, SWATCH[b]);
            sw.setArcWidth(3);
            sw.setArcHeight(3);
            ParamSlider ps = new ParamSlider(Params.get(id), Params.BAND_LABELS[b], edit.prop(id), undo, null);
            HBox row = new HBox(6, sw, ps);
            row.setAlignment(Pos.TOP_LEFT);
            HBox.setHgrow(ps, javafx.scene.layout.Priority.ALWAYS);
            sw.setTranslateY(4);
            rows.getChildren().add(row);
        }
    }
}
