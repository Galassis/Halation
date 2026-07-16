package it.galassio.ui;

import it.galassio.Theme;
import it.galassio.undo.SimpleAction;
import it.galassio.undo.UndoManager;
import javafx.beans.property.IntegerProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

public final class NumberSliderControl extends VBox {
    private final IntegerProperty value;
    private final Slider slider = new Slider(0, 100, 50);
    private final TextField number = new TextField();
    private final int defaultValue;
    private final UndoManager undoManager;
    private boolean syncing;
    private int dragStartValue;

    public NumberSliderControl(String label, IntegerProperty value, int defaultValue, UndoManager undoManager) {
        this.value = value;
        this.defaultValue = defaultValue;
        this.undoManager = undoManager;
        setSpacing(5);

        Label title = new Label(label);
        title.setStyle(labelStyle(11, Theme.TEXT_MUTED, false));

        number.setPrefWidth(48);
        number.setAlignment(Pos.CENTER_RIGHT);
        number.setStyle("-fx-background-color: rgb(18,18,20);"
                + "-fx-border-color: rgb(5,5,6);"
                + "-fx-text-fill: " + Theme.rgb(Theme.TEXT_PRIMARY) + ";"
                + "-fx-font-family: 'Consolas';"
                + "-fx-font-size: 11px;"
                + "-fx-padding: 3 5 3 5;");

        Button reset = new Button("reset");
        reset.setFocusTraversable(false);
        reset.setStyle("-fx-background-color: transparent;"
                + "-fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";"
                + "-fx-font-size: 10px;"
                + "-fx-padding: 0 0 0 0;");
        reset.setOnAction(event -> resetValue());

        HBox header = new HBox(8, title, reset, number);
        header.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(title, Priority.ALWAYS);

        slider.setMin(0);
        slider.setMax(100);
        slider.setBlockIncrement(1);
        slider.setMajorTickUnit(10);
        slider.setFocusTraversable(false);
        slider.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (syncing) {
                return;
            }
            syncing = true;
            value.set(clamp((int) Math.round(newValue.doubleValue())));
            number.setText(Integer.toString(value.get()));
            syncing = false;
        });
        slider.setOnMousePressed(event -> dragStartValue = value.get());
        slider.setOnMouseReleased(event -> recordIfChanged(dragStartValue, value.get()));
        value.addListener((obs, oldValue, newValue) -> syncFromValue());
        number.setOnAction(event -> commitText());
        number.focusedProperty().addListener((obs, wasFocused, focused) -> {
            if (!focused) {
                commitText();
            }
        });

        getChildren().addAll(header, slider);
        syncFromValue();
    }

    private void commitText() {
        int oldValue = value.get();
        int parsed;
        try {
            parsed = clamp(Integer.parseInt(number.getText().trim()));
        } catch (NumberFormatException exception) {
            syncFromValue();
            return;
        }
        if (oldValue == parsed) {
            syncFromValue();
            return;
        }
        undoManager.run(new SimpleAction(() -> value.set(oldValue), () -> value.set(parsed)));
    }

    private void resetValue() {
        int oldValue = value.get();
        if (oldValue == defaultValue) {
            return;
        }
        undoManager.run(new SimpleAction(() -> value.set(oldValue), () -> value.set(defaultValue)));
    }

    private void recordIfChanged(int oldValue, int newValue) {
        if (oldValue == newValue) {
            return;
        }
        undoManager.record(new SimpleAction(() -> value.set(oldValue), () -> value.set(newValue)));
    }

    private void syncFromValue() {
        if (syncing) {
            return;
        }
        syncing = true;
        int clamped = clamp(value.get());
        if (clamped != value.get()) {
            value.set(clamped);
        }
        slider.setValue(clamped);
        number.setText(Integer.toString(clamped));
        syncing = false;
    }

    private int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }

    private String labelStyle(int size, Color color, boolean bold) {
        return "-fx-font-family: '" + Theme.FONT + "';"
                + "-fx-font-size: " + size + "px;"
                + "-fx-font-weight: " + (bold ? "700" : "400") + ";"
                + "-fx-text-fill: " + Theme.rgb(color) + ";";
    }
}
