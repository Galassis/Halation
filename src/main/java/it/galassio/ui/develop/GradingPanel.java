package it.galassio.ui.develop;

import it.galassio.Theme;
import it.galassio.engine.Params;
import it.galassio.model.EditModel;
import it.galassio.undo.SimpleAction;
import it.galassio.undo.UndoManager;
import javafx.beans.property.DoubleProperty;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.image.PixelWriter;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/** Colour grading: Shadows / Midtones / Highlights / Global wheels (hue + saturation) with luminance, blending and balance. */
public final class GradingPanel extends VBox {
    public GradingPanel(EditModel edit, UndoManager undo) {
        setSpacing(10);
        FlowPane wheels = new FlowPane(10, 12);
        wheels.setAlignment(Pos.TOP_CENTER);
        String[] titles = {"Shadows", "Midtones", "Highlights", "Global"};
        for (int i = 0; i < 4; i++) {
            String r = Params.RANGES[i];
            wheels.getChildren().add(new WheelBox(titles[i], edit, undo, r));
        }
        getChildren().addAll(wheels,
                new ParamSlider(Params.get("cg_blending"), edit.prop("cg_blending"), undo),
                new ParamSlider(Params.get("cg_balance"), edit.prop("cg_balance"), undo));
    }

    private static final class WheelBox extends VBox {
        WheelBox(String title, EditModel edit, UndoManager undo, String range) {
            setSpacing(4);
            setAlignment(Pos.TOP_CENTER);
            setPrefWidth(128);
            Label l = new Label(title);
            l.setStyle("-fx-font-size: 11px; -fx-font-weight: 700; -fx-text-fill: " + Theme.rgb(Theme.TEXT_PRIMARY) + ";");
            Wheel wheel = new Wheel(edit.prop(Params.cg(range, "hue")), edit.prop(Params.cg(range, "sat")), undo);
            ParamSlider lum = new ParamSlider(Params.get(Params.cg(range, "lum")), "Luminance", edit.prop(Params.cg(range, "lum")), undo, null);
            lum.setPrefWidth(120);
            getChildren().addAll(l, wheel, lum);
        }
    }

    /** Circular hue/sat picker; double-click resets. */
    static final class Wheel extends Canvas {
        private static final int S = 112;
        private static final double R = 50;
        private final DoubleProperty hue;
        private final DoubleProperty sat;
        private final UndoManager undo;
        private double h0;
        private double s0;
        private static javafx.scene.image.WritableImage bg;

        Wheel(DoubleProperty hue, DoubleProperty sat, UndoManager undo) {
            super(S, S);
            this.hue = hue;
            this.sat = sat;
            this.undo = undo;
            hue.addListener((o, a, b) -> draw());
            sat.addListener((o, a, b) -> draw());
            setOnMousePressed(e -> {
                h0 = hue.get();
                s0 = sat.get();
                if (e.getClickCount() == 2) {
                    apply(0, 0);
                    record(h0, s0, 0, 0);
                    return;
                }
                move(e);
            });
            setOnMouseDragged(this::move);
            setOnMouseReleased(e -> {
                if (e.getClickCount() < 2) {
                    record(h0, s0, hue.get(), sat.get());
                }
            });
            draw();
        }

        private void apply(double h, double s) {
            hue.set(h);
            sat.set(s);
        }

        private void record(double ha, double sa, double hb, double sb) {
            if (ha == hb && sa == sb) {
                return;
            }
            undo.record(new SimpleAction(() -> apply(ha, sa), () -> apply(hb, sb)));
        }

        private void move(MouseEvent e) {
            double dx = e.getX() - S / 2.0;
            double dy = e.getY() - S / 2.0;
            double r = Math.min(1.0, Math.hypot(dx, dy) / R);
            double h = Math.toDegrees(Math.atan2(-dy, dx));
            if (h < 0) {
                h += 360;
            }
            apply(Math.round(h), Math.round(r * 100));
        }

        private static synchronized javafx.scene.image.WritableImage background() {
            if (bg == null) {
                bg = new javafx.scene.image.WritableImage(S, S);
                PixelWriter pw = bg.getPixelWriter();
                for (int y = 0; y < S; y++) {
                    for (int x = 0; x < S; x++) {
                        double dx = x + 0.5 - S / 2.0;
                        double dy = y + 0.5 - S / 2.0;
                        double d = Math.hypot(dx, dy);
                        if (d <= R + 4) {
                            double h = Math.toDegrees(Math.atan2(-dy, dx));
                            if (h < 0) {
                                h += 360;
                            }
                            double s = Math.min(1.0, d / R);
                            pw.setColor(x, y, Color.hsb(h, s, 0.22 + 0.55 * s * 0.6));
                        }
                    }
                }
            }
            return bg;
        }

        private void draw() {
            GraphicsContext gc = getGraphicsContext2D();
            gc.clearRect(0, 0, S, S);
            gc.drawImage(background(), 0, 0);
            gc.setStroke(Color.web("#0e0e10"));
            gc.setLineWidth(2);
            gc.strokeOval(S / 2.0 - R - 4, S / 2.0 - R - 4, (R + 4) * 2, (R + 4) * 2);
            gc.setStroke(Color.web("#ffffff33"));
            gc.setLineWidth(0.8);
            gc.strokeLine(S / 2.0, S / 2.0 - R, S / 2.0, S / 2.0 + R);
            gc.strokeLine(S / 2.0 - R, S / 2.0, S / 2.0 + R, S / 2.0);
            double a = Math.toRadians(hue.get());
            double r = sat.get() / 100.0 * R;
            double hx = S / 2.0 + Math.cos(a) * r;
            double hy = S / 2.0 - Math.sin(a) * r;
            gc.setFill(Color.WHITE);
            gc.fillOval(hx - 5, hy - 5, 10, 10);
            gc.setStroke(Color.BLACK);
            gc.setLineWidth(1.5);
            gc.strokeOval(hx - 5, hy - 5, 10, 10);
        }
    }
}
