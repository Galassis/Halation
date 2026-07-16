package it.galassio.ui;

import it.galassio.Theme;
import it.galassio.adjustments.Adjustment;
import it.galassio.adjustments.AdjustmentRegistry;
import it.galassio.model.LayerModel;
import it.galassio.model.ProjectModel;
import it.galassio.undo.UndoManager;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;

public final class AdjustmentPanel extends ScrollPane {
    private final ProjectModel project;
    private final UndoManager undoManager;
    private final VBox content = new VBox(10);
    private final CurveEditor curveEditor;
    private Runnable onChange = () -> {
    };
    private final ChangeListener<Number> adjustmentListener = (obs, oldValue, newValue) -> onChange.run();

    public AdjustmentPanel(ProjectModel project, UndoManager undoManager) {
        this.project = project;
        this.undoManager = undoManager;
        this.curveEditor = new CurveEditor(undoManager);
        curveEditor.setOnChange(() -> onChange.run());
        setFitToWidth(true);
        setPrefWidth(316);
        setStyle("-fx-background-color: " + Theme.rgb(Theme.PANEL) + ";"
                + "-fx-background: " + Theme.rgb(Theme.PANEL) + ";");
        content.setPadding(new Insets(12));
        content.setSpacing(10);
        content.setStyle("-fx-background-color: " + Theme.rgb(Theme.PANEL) + ";"
                + "-fx-border-color: transparent transparent transparent " + Theme.rgb(Theme.BORDER) + ";");
        setContent(content);
        project.activeLayerProperty().addListener((obs, oldLayer, newLayer) -> rebuild(oldLayer, newLayer));
        rebuild(null, project.activeLayerProperty().get());
    }

    public void setOnChange(Runnable onChange) {
        this.onChange = onChange == null ? () -> {
        } : onChange;
    }

    private void rebuild(LayerModel oldLayer, LayerModel layer) {
        if (oldLayer != null) {
            AdjustmentRegistry.all().forEach(adjustment ->
                    oldLayer.adjustment(adjustment.id()).removeListener(adjustmentListener));
            oldLayer.curve().shadowsProperty().removeListener(adjustmentListener);
            oldLayer.curve().midtonesProperty().removeListener(adjustmentListener);
            oldLayer.curve().highlightsProperty().removeListener(adjustmentListener);
        }
        content.getChildren().clear();
        Label title = new Label("Adjustments");
        title.setStyle("-fx-font-family: '" + Theme.FONT + "';"
                + "-fx-font-size: 12px;"
                + "-fx-font-weight: 700;"
                + "-fx-text-fill: " + Theme.rgb(Theme.TEXT_PRIMARY) + ";");
        content.getChildren().add(title);
        if (layer == null) {
            Label empty = new Label("Select a layer to edit.");
            empty.setStyle("-fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";");
            content.getChildren().add(empty);
            curveEditor.setCurve(null);
            return;
        }
        for (Adjustment adjustment : AdjustmentRegistry.all()) {
            layer.adjustment(adjustment.id()).addListener(adjustmentListener);
            content.getChildren().add(new NumberSliderControl(adjustment.label(), layer.adjustment(adjustment.id()),
                    adjustment.defaultValue(), undoManager));
        }
        layer.curve().shadowsProperty().addListener(adjustmentListener);
        layer.curve().midtonesProperty().addListener(adjustmentListener);
        layer.curve().highlightsProperty().addListener(adjustmentListener);
        curveEditor.setCurve(layer.curve());
        content.getChildren().add(curveEditor);
    }
}
