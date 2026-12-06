package it.galassio.ui.develop;

import it.galassio.Theme;
import it.galassio.engine.Settings;
import it.galassio.engine.ToneCurves;
import it.galassio.model.EditModel;
import it.galassio.undo.SimpleAction;
import it.galassio.undo.UndoManager;
import javafx.beans.property.ObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/** Point curve editor with RGB / R / G / B channels (click to add, drag to move, double-click or right-click to remove). */
public final class ToneCurvePanel extends VBox {
    private static final int SIZE = 266;
    private static final double HIT = 9;
    private final Canvas canvas = new Canvas(SIZE, SIZE);
    private final EditModel edit;
    private final UndoManager undo;
    private int channel;
    private int dragIndex = -1;
    private double[] before;
    private final javafx.beans.value.ChangeListener<double[]> redraw = (o, a, b) -> draw();

    public ToneCurvePanel(EditModel edit, UndoManager undo) {
        this.edit = edit;
        this.undo = undo;
        setSpacing(8);
        ToggleGroup g = new ToggleGroup();
        HBox tabs = new HBox(4);
        tabs.setAlignment(Pos.CENTER_LEFT);
        String[] names = {"RGB", "R", "G", "B"};
        for (int i = 0; i < 4; i++) {
            final int ch = i;
            ToggleButton b = new ToggleButton(names[i]);
            b.setToggleGroup(g);
            b.setSelected(i == 0);
            b.setFocusTraversable(false);
            b.setStyle("-fx-font-size: 10px; -fx-padding: 3 9 3 9;");
            b.setOnAction(e -> {
                if (!b.isSelected()) {
                    b.setSelected(true);
                }
                channel = ch;
                draw();
            });
            tabs.getChildren().add(b);
        }
        Label reset = new Label("Reset curve");
        reset.setStyle("-fx-font-size: 10px; -fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + "; -fx-cursor: hand;");
        reset.setOnMouseClicked(e -> set(channel, null));
        javafx.scene.layout.Region sp = new javafx.scene.layout.Region();
        HBox.setHgrow(sp, javafx.scene.layout.Priority.ALWAYS);
        tabs.getChildren().addAll(sp, reset);
        getChildren().addAll(tabs, canvas);
        for (int i = 0; i < 4; i++) {
            edit.curve(i).addListener(redraw);
        }
        canvas.setOnMousePressed(this::pressed);
        canvas.setOnMouseDragged(this::dragged);
        canvas.setOnMouseReleased(this::released);
        draw();
    }

    private ObjectProperty<double[]> prop() {
        return edit.curve(channel);
    }

    private double[] points() {
        double[] p = prop().get();
        return p == null || p.length < 4 ? new double[] {0, 0, 1, 1} : p.clone();
    }

    private void set(int ch, double[] pts) {
        double[] old = edit.curve(ch).get();
        undo.run(new SimpleAction(() -> edit.curve(ch).set(old), () -> edit.curve(ch).set(pts)));
    }

    private double px(double x) {
        return 6 + x * (SIZE - 12);
    }

    private double py(double y) {
        return SIZE - 6 - y * (SIZE - 12);
    }

    private double fx(double px) {
        return Math.max(0, Math.min(1, (px - 6) / (SIZE - 12)));
    }

    private double fy(double py) {
        return Math.max(0, Math.min(1, (SIZE - 6 - py) / (SIZE - 12)));
    }

    private int hit(double[] pts, MouseEvent e) {
        for (int i = 0; i < pts.length / 2; i++) {
            if (Math.hypot(px(pts[i * 2]) - e.getX(), py(pts[i * 2 + 1]) - e.getY()) <= HIT) {
                return i;
            }
        }
        return -1;
    }

    private void pressed(MouseEvent e) {
        double[] pts = points();
        before = prop().get();
        int i = hit(pts, e);
        if (e.getButton() == MouseButton.SECONDARY || e.getClickCount() == 2) {
            if (i > 0 && i < pts.length / 2 - 1) {
                double[] np = new double[pts.length - 2];
                System.arraycopy(pts, 0, np, 0, i * 2);
                System.arraycopy(pts, i * 2 + 2, np, i * 2, pts.length - i * 2 - 2);
                set(channel, Settings.isIdentityCurve(np) && np.length == 4 ? null : np);
            }
            dragIndex = -1;
            return;
        }
        if (i < 0) {
            double x = fx(e.getX());
            double y = fy(e.getY());
            int n = pts.length / 2;
            int at = 0;
            while (at < n && pts[at * 2] < x) {
                at++;
            }
            double[] np = new double[pts.length + 2];
            System.arraycopy(pts, 0, np, 0, at * 2);
            np[at * 2] = x;
            np[at * 2 + 1] = y;
            System.arraycopy(pts, at * 2, np, at * 2 + 2, pts.length - at * 2);
            prop().set(np);
            dragIndex = at;
        } else {
            dragIndex = i;
        }
    }

    private void dragged(MouseEvent e) {
        if (dragIndex < 0) {
            return;
        }
        double[] pts = points();
        int n = pts.length / 2;
        double x = fx(e.getX());
        double y = fy(e.getY());
        if (dragIndex == 0 || dragIndex == n - 1) {
            x = pts[dragIndex * 2];
        } else {
            double lo = pts[(dragIndex - 1) * 2] + 0.005;
            double hi = pts[(dragIndex + 1) * 2] - 0.005;
            x = Math.max(lo, Math.min(hi, x));
        }
        pts[dragIndex * 2] = x;
        pts[dragIndex * 2 + 1] = y;
        prop().set(pts);
    }

    private void released(MouseEvent e) {
        if (dragIndex < 0) {
            return;
        }
        dragIndex = -1;
        double[] after = prop().get();
        double[] b = before;
        if (java.util.Arrays.equals(b, after)) {
            return;
        }
        final int ch = channel;
        undo.record(new SimpleAction(() -> edit.curve(ch).set(b), () -> edit.curve(ch).set(after)));
    }

    private void draw() {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setFill(Color.web("#101012"));
        gc.fillRect(0, 0, SIZE, SIZE);
        gc.setStroke(Color.web("#26262a"));
        gc.setLineWidth(1);
        for (int i = 0; i <= 4; i++) {
            double t = 6 + i * (SIZE - 12) / 4.0;
            gc.strokeLine(t, 6, t, SIZE - 6);
            gc.strokeLine(6, t, SIZE - 6, t);
        }
        gc.setStroke(Color.web("#3a3a40"));
        gc.strokeLine(px(0), py(0), px(1), py(1));
        // faint lines for the other channels that carry a curve
        Color[] cols = {Color.web("#e8e8ea"), Color.web("#ff5a5a"), Color.web("#5aff6e"), Color.web("#5aa8ff")};
        for (int c = 0; c < 4; c++) {
            if (c != channel && edit.curve(c).get() != null) {
                drawCurve(gc, edit.curve(c).get(), cols[c], 0.35, false);
            }
        }
        drawCurve(gc, points(), cols[channel], 1.0, true);
    }

    private void drawCurve(GraphicsContext gc, double[] pts, Color color, double alpha, boolean handles) {
        float[] lut = ToneCurves.build(pts);
        gc.setGlobalAlpha(alpha);
        gc.setStroke(color);
        gc.setLineWidth(1.8);
        gc.beginPath();
        for (int i = 0; i <= 128; i++) {
            double x = i / 128.0;
            double y = lut[(int) Math.round(x * ToneCurves.SIZE)];
            if (i == 0) {
                gc.moveTo(px(x), py(y));
            } else {
                gc.lineTo(px(x), py(y));
            }
        }
        gc.stroke();
        if (handles) {
            for (int i = 0; i < pts.length / 2; i++) {
                gc.setFill(Color.web("#f2f2f4"));
                gc.fillOval(px(pts[i * 2]) - 4, py(pts[i * 2 + 1]) - 4, 8, 8);
                gc.setStroke(Color.BLACK);
                gc.setLineWidth(1);
                gc.strokeOval(px(pts[i * 2]) - 4, py(pts[i * 2 + 1]) - 4, 8, 8);
            }
        }
        gc.setGlobalAlpha(1);
    }
}
