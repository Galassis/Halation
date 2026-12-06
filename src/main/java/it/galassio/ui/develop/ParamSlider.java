package it.galassio.ui.develop;

import it.galassio.Theme;
import it.galassio.engine.Param;
import it.galassio.undo.SimpleAction;
import it.galassio.undo.UndoManager;
import javafx.beans.property.DoubleProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Slider bound to a real-valued {@link Param}: double-click label to reset, type a value, Shift for fine steps. */
public final class ParamSlider extends VBox {
    private final Param param;
    private final DoubleProperty value;
    private final Slider slider;
    private final TextField field = new TextField();
    private final UndoManager undo;
    private boolean syncing;
    private double dragStart;

    public ParamSlider(Param param, DoubleProperty value, UndoManager undo) {
        this(param, param.label(), value, undo, null);
    }

    public ParamSlider(Param param, String label, DoubleProperty value, UndoManager undo, String trackCss) {
        this.param = param;
        this.value = value;
        this.undo = undo;
        setSpacing(2);
        Label title = new Label(label);
        title.setStyle("-fx-font-family: '" + Theme.FONT + "'; -fx-font-size: 11px; -fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";");
        title.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                reset();
            }
        });
        javafx.scene.control.Tooltip.install(title, new javafx.scene.control.Tooltip("Double-click to reset. Mouse wheel to nudge (Shift = fine)."));
        field.setPrefWidth(52);
        field.setAlignment(Pos.CENTER_RIGHT);
        field.setStyle("-fx-background-color: rgb(18,18,20); -fx-border-color: transparent; -fx-text-fill: "
                + Theme.rgb(Theme.TEXT_PRIMARY) + "; -fx-font-family: 'Consolas'; -fx-font-size: 11px; -fx-padding: 2 5 2 5;");
        HBox header = new HBox(6, title, field);
        header.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(title, Priority.ALWAYS);
        slider = new Slider(param.min(), param.max(), value.get());
        slider.setFocusTraversable(false);
        slider.setBlockIncrement(param.step());
        if (trackCss != null) {
            slider.setStyle(trackCss);
        }
        slider.valueProperty().addListener((o, a, b) -> {
            if (syncing) {
                return;
            }
            double v = snap(b.doubleValue());
            syncing = true;
            value.set(v);
            field.setText(format(v));
            syncing = false;
        });
        slider.setOnMousePressed(e -> dragStart = value.get());
        slider.setOnMouseReleased(e -> record(dragStart, value.get()));
        slider.setOnScroll(e -> {
            double step = e.isShiftDown() ? param.step() : param.step() * 5;
            double nv = param.clamp(snap(value.get() + Math.signum(e.getDeltaY()) * step));
            apply(nv);
            e.consume();
        });
        value.addListener((o, a, b) -> sync());
        field.setOnAction(e -> commitText());
        field.focusedProperty().addListener((o, a, f) -> {
            if (!f) {
                commitText();
            }
        });
        getChildren().addAll(header, slider);
        sync();
    }

    private double snap(double v) {
        double step = param.step();
        double s = Math.round(v / step) * step;
        return param.clamp(Math.round(s * 1e6) / 1e6);
    }

    private String format(double v) {
        return String.format(java.util.Locale.ROOT, "%." + param.decimals() + "f", v);
    }

    private void sync() {
        if (syncing) {
            return;
        }
        syncing = true;
        slider.setValue(value.get());
        field.setText(format(value.get()));
        syncing = false;
    }

    private void commitText() {
        try {
            double nv = param.clamp(Double.parseDouble(field.getText().trim().replace(',', '.')));
            apply(nv);
        } catch (NumberFormatException e) {
            sync();
        }
    }

    private void apply(double nv) {
        double old = value.get();
        if (Math.abs(old - nv) < 1e-9) {
            sync();
            return;
        }
        undo.run(new SimpleAction(() -> value.set(old), () -> value.set(nv)));
    }

    private void reset() {
        apply(param.def());
    }

    private void record(double a, double b) {
        if (Math.abs(a - b) < 1e-9) {
            return;
        }
        undo.record(new SimpleAction(() -> value.set(a), () -> value.set(b)));
    }
}
