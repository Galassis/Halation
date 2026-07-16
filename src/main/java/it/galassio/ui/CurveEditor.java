package it.galassio.ui;

import it.galassio.Theme;
import it.galassio.model.CurveModel;
import it.galassio.undo.SimpleAction;
import it.galassio.undo.UndoManager;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Insets;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

public final class CurveEditor extends VBox {
    private final Canvas canvas = new Canvas(258, 145);
    private final UndoManager undoManager;
    private CurveModel curve;
    private Runnable onChange = () -> {
    };
    private int activePoint = 1;
    private int startShadows;
    private int startMidtones;
    private int startHighlights;
    private final ChangeListener<Number> redraw = (obs, oldValue, newValue) -> {
        draw();
        onChange.run();
    };

    public CurveEditor(UndoManager undoManager) {
        this.undoManager = undoManager;
        setSpacing(8);
        setPadding(new Insets(2, 0, 0, 0));
        Label title = new Label("Curves");
        title.setStyle("-fx-font-family: '" + Theme.FONT + "';"
                + "-fx-font-size: 12px;"
                + "-fx-font-weight: 700;"
                + "-fx-text-fill: " + Theme.rgb(Theme.TEXT_PRIMARY) + ";");
        Button reset = new Button("reset curve");
        reset.setStyle("-fx-background-color: transparent;"
                + "-fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";"
                + "-fx-font-size: 10px;"
                + "-fx-padding: 0;");
        reset.setOnAction(event -> resetCurve());
        HBox header = new HBox(12, title, reset);
        getChildren().addAll(header, canvas);
        canvas.addEventHandler(MouseEvent.MOUSE_PRESSED, this::startDrag);
        canvas.addEventHandler(MouseEvent.MOUSE_DRAGGED, this::dragPoint);
        canvas.addEventHandler(MouseEvent.MOUSE_RELEASED, this::finishDrag);
        drawEmpty();
    }

    public void setOnChange(Runnable onChange) {
        this.onChange = onChange == null ? () -> {
        } : onChange;
    }

    public void setCurve(CurveModel curve) {
        if (this.curve != null) {
            this.curve.shadowsProperty().removeListener(redraw);
            this.curve.midtonesProperty().removeListener(redraw);
            this.curve.highlightsProperty().removeListener(redraw);
        }
        this.curve = curve;
        if (curve != null) {
            curve.shadowsProperty().addListener(redraw);
            curve.midtonesProperty().addListener(redraw);
            curve.highlightsProperty().addListener(redraw);
        }
        draw();
    }

    private void startDrag(MouseEvent event) {
        if (curve == null) {
            return;
        }
        startShadows = curve.shadowsProperty().get();
        startMidtones = curve.midtonesProperty().get();
        startHighlights = curve.highlightsProperty().get();
        activePoint = nearestPoint(event.getX());
        dragPoint(event);
    }

    private void dragPoint(MouseEvent event) {
        if (curve == null) {
            return;
        }
        int value = yToValue(event.getY());
        switch (activePoint) {
            case 0 -> curve.shadowsProperty().set(value);
            case 1 -> curve.midtonesProperty().set(value);
            default -> curve.highlightsProperty().set(value);
        }
    }

    private void finishDrag(MouseEvent event) {
        if (curve == null) {
            return;
        }
        int endShadows = curve.shadowsProperty().get();
        int endMidtones = curve.midtonesProperty().get();
        int endHighlights = curve.highlightsProperty().get();
        if (startShadows == endShadows && startMidtones == endMidtones && startHighlights == endHighlights) {
            return;
        }
        undoManager.record(new SimpleAction(
                () -> setValues(startShadows, startMidtones, startHighlights),
                () -> setValues(endShadows, endMidtones, endHighlights)));
    }

    private void resetCurve() {
        if (curve == null) {
            return;
        }
        int oldShadows = curve.shadowsProperty().get();
        int oldMidtones = curve.midtonesProperty().get();
        int oldHighlights = curve.highlightsProperty().get();
        undoManager.run(new SimpleAction(
                () -> setValues(oldShadows, oldMidtones, oldHighlights),
                () -> setValues(50, 50, 50)));
    }

    private void setValues(int shadows, int midtones, int highlights) {
        curve.shadowsProperty().set(shadows);
        curve.midtonesProperty().set(midtones);
        curve.highlightsProperty().set(highlights);
    }

    private int nearestPoint(double x) {
        double third = canvas.getWidth() / 3.0;
        if (x < third) {
            return 0;
        }
        if (x < third * 2.0) {
            return 1;
        }
        return 2;
    }

    private int yToValue(double y) {
        double margin = 12;
        double usable = canvas.getHeight() - margin * 2.0;
        double normalized = 1.0 - ((y - margin) / usable);
        return Math.max(0, Math.min(100, (int) Math.round(normalized * 100.0)));
    }

    private double valueToY(int value) {
        double margin = 12;
        double usable = canvas.getHeight() - margin * 2.0;
        return margin + (1.0 - value / 100.0) * usable;
    }

    private void draw() {
        if (curve == null) {
            drawEmpty();
            return;
        }
        GraphicsContext graphics = canvas.getGraphicsContext2D();
        graphics.setFill(Color.rgb(14, 14, 16));
        graphics.fillRoundRect(0, 0, canvas.getWidth(), canvas.getHeight(), 4, 4);
        graphics.setStroke(Color.rgb(55, 56, 61));
        graphics.setLineWidth(1);
        for (int i = 1; i < 4; i++) {
            double x = canvas.getWidth() * i / 4.0;
            double y = canvas.getHeight() * i / 4.0;
            graphics.strokeLine(x, 0, x, canvas.getHeight());
            graphics.strokeLine(0, y, canvas.getWidth(), y);
        }
        double x0 = 16;
        double x1 = canvas.getWidth() / 2.0;
        double x2 = canvas.getWidth() - 16;
        double y0 = valueToY(curve.shadowsProperty().get());
        double y1 = valueToY(curve.midtonesProperty().get());
        double y2 = valueToY(curve.highlightsProperty().get());
        graphics.setStroke(Theme.ACCENT);
        graphics.setLineWidth(2.2);
        graphics.beginPath();
        graphics.moveTo(x0, y0);
        graphics.bezierCurveTo(canvas.getWidth() * 0.25, y0, canvas.getWidth() * 0.32, y1, x1, y1);
        graphics.bezierCurveTo(canvas.getWidth() * 0.68, y1, canvas.getWidth() * 0.76, y2, x2, y2);
        graphics.stroke();
        drawPoint(graphics, x0, y0);
        drawPoint(graphics, x1, y1);
        drawPoint(graphics, x2, y2);
    }

    private void drawPoint(GraphicsContext graphics, double x, double y) {
        graphics.setFill(Color.rgb(225, 228, 232));
        graphics.fillOval(x - 4, y - 4, 8, 8);
        graphics.setStroke(Color.rgb(8, 8, 9));
        graphics.strokeOval(x - 4, y - 4, 8, 8);
    }

    private void drawEmpty() {
        GraphicsContext graphics = canvas.getGraphicsContext2D();
        graphics.setFill(Color.rgb(14, 14, 16));
        graphics.fillRoundRect(0, 0, canvas.getWidth(), canvas.getHeight(), 4, 4);
    }
}
