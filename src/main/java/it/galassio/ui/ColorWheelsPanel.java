package it.galassio.ui;

import it.galassio.Theme;
import it.galassio.adjustments.BrightnessAdjustment;
import it.galassio.adjustments.GainAdjustment;
import it.galassio.adjustments.HueAdjustment;
import it.galassio.adjustments.ShadowsAdjustment;
import it.galassio.adjustments.VibranceAdjustment;
import it.galassio.model.LayerModel;
import it.galassio.model.ProjectModel;
import it.galassio.undo.SimpleAction;
import it.galassio.undo.UndoManager;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;

public final class ColorWheelsPanel extends HBox {
    private final ProjectModel project;
    private final UndoManager undoManager;
    private final Map<String, Integer> beforeValues = new LinkedHashMap<>();

    public ColorWheelsPanel(ProjectModel project, UndoManager undoManager) {
        this.project = project;
        this.undoManager = undoManager;
        setAlignment(Pos.CENTER);
        setSpacing(24);
        setPadding(new Insets(10, 14, 10, 14));
        setPrefHeight(230);
        setStyle("-fx-background-color: rgb(36,36,40);"
                + "-fx-border-color: " + Theme.rgb(Theme.BORDER) + " transparent transparent transparent;");
        addWheel("Lift", (x, y, radius) -> setAdjustment(ShadowsAdjustment.ID, 50 - y * 50.0));
        addWheel("Gamma", (x, y, radius) -> setAdjustment(VibranceAdjustment.ID, 50 + radius * 50.0));
        addWheel("Gain", (x, y, radius) -> setAdjustment(GainAdjustment.ID, radius * 100.0));
        addWheel("Offset", (x, y, radius) -> {
            setAdjustment(HueAdjustment.ID, 50 + x * 50.0);
            setAdjustment(BrightnessAdjustment.ID, 50 - y * 50.0);
        });
    }

    private void addWheel(String label, WheelControl.WheelHandler handler) {
        WheelControl wheel = new WheelControl(label);
        wheel.setOnStart(this::captureBeforeValues);
        wheel.setOnChange(handler);
        wheel.setOnEnd(this::recordWheelChange);
        getChildren().add(wheel);
    }

    private void setAdjustment(String id, double value) {
        LayerModel layer = project.activeLayerProperty().get();
        if (layer == null) {
            return;
        }
        layer.adjustment(id).set(Math.max(0, Math.min(100, (int) Math.round(value))));
    }

    private void captureBeforeValues() {
        beforeValues.clear();
        LayerModel layer = project.activeLayerProperty().get();
        if (layer == null) {
            return;
        }
        for (String id : new String[] {
                ShadowsAdjustment.ID, VibranceAdjustment.ID, GainAdjustment.ID,
                HueAdjustment.ID, BrightnessAdjustment.ID
        }) {
            beforeValues.put(id, layer.adjustment(id).get());
        }
    }

    private void recordWheelChange() {
        LayerModel layer = project.activeLayerProperty().get();
        if (layer == null || beforeValues.isEmpty()) {
            return;
        }
        Map<String, Integer> afterValues = new LinkedHashMap<>();
        beforeValues.keySet().forEach(id -> afterValues.put(id, layer.adjustment(id).get()));
        boolean changed = afterValues.entrySet().stream().anyMatch(entry -> !entry.getValue().equals(beforeValues.get(entry.getKey())));
        if (!changed) {
            return;
        }
        Map<String, Integer> before = new LinkedHashMap<>(beforeValues);
        undoManager.record(new SimpleAction(
                () -> before.forEach((id, value) -> layer.adjustment(id).set(value)),
                () -> afterValues.forEach((id, value) -> layer.adjustment(id).set(value))));
        beforeValues.clear();
    }
}
