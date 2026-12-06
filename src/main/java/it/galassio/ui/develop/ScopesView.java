package it.galassio.ui.develop;

import it.galassio.Theme;
import it.galassio.engine.Analysis;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/** Live histogram / waveform / RGB parade / vectorscope computed from the rendered image. */
public final class ScopesView extends VBox {
    private enum Mode { HISTOGRAM, WAVEFORM, PARADE, VECTOR }

    private static final int W = 290;
    private static final int H = 150;
    private final Canvas canvas = new Canvas(W, H);
    private final Label info = new Label(" ");
    private Mode mode = Mode.HISTOGRAM;
    private Analysis.Result last;

    public ScopesView() {
        setSpacing(6);
        setPadding(new Insets(10, 12, 10, 12));
        ToggleGroup g = new ToggleGroup();
        HBox tabs = new HBox(4);
        tabs.setAlignment(Pos.CENTER_LEFT);
        for (Mode m : Mode.values()) {
            ToggleButton b = new ToggleButton(switch (m) {
                case HISTOGRAM -> "Histogram";
                case WAVEFORM -> "Waveform";
                case PARADE -> "Parade";
                case VECTOR -> "Vector";
            });
            b.setToggleGroup(g);
            b.setSelected(m == mode);
            b.setFocusTraversable(false);
            b.setStyle("-fx-font-size: 10px; -fx-padding: 3 7 3 7;");
            b.setOnAction(e -> {
                if (!b.isSelected()) {
                    b.setSelected(true);
                }
                mode = m;
                draw();
            });
            tabs.getChildren().add(b);
        }
        info.setStyle("-fx-font-size: 10px; -fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";");
        getChildren().addAll(tabs, canvas, info);
        draw();
    }

    public void update(Analysis.Result r) {
        last = r;
        draw();
    }

    private void draw() {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setGlobalAlpha(1);
        gc.setFill(Color.web("#101012"));
        gc.fillRect(0, 0, W, H);
        if (last == null) {
            info.setText("No image");
            return;
        }
        switch (mode) {
            case HISTOGRAM -> histogram(gc);
            case WAVEFORM -> waveform(gc, new int[] {0}, new Color[] {Color.web("#e8e8ea")});
            case PARADE -> waveform(gc, new int[] {1, 2, 3}, new Color[] {Color.web("#ff5a5a"), Color.web("#5aff6e"), Color.web("#5aa8ff")});
            case VECTOR -> vector(gc);
        }
        info.setText(String.format("Shadow clip %.2f%%   Highlight clip %.2f%%", last.shadowClipPct, last.highlightClipPct));
    }

    private void histogram(GraphicsContext gc) {
        gc.setStroke(Color.web("#26262a"));
        for (int i = 1; i < 4; i++) {
            gc.strokeLine(W * i / 4.0, 0, W * i / 4.0, H);
        }
        int max = 1;
        for (int i = 1; i < 255; i++) {
            max = Math.max(max, Math.max(last.r[i], Math.max(last.g[i], last.b[i])));
        }
        double bw = W / 256.0;
        gc.setGlobalAlpha(0.55);
        fillBins(gc, last.r, max, bw, Color.web("#ff4a4a"));
        fillBins(gc, last.g, max, bw, Color.web("#4aff5b"));
        fillBins(gc, last.b, max, bw, Color.web("#4a98ff"));
        gc.setGlobalAlpha(0.8);
        int lmax = 1;
        for (int i = 1; i < 255; i++) {
            lmax = Math.max(lmax, last.luma[i]);
        }
        gc.setStroke(Color.web("#f0f0f0"));
        gc.setLineWidth(1);
        gc.beginPath();
        for (int i = 0; i < 256; i++) {
            double y = H - 2 - Math.min(1.0, last.luma[i] / (double) lmax) * (H - 8);
            if (i == 0) {
                gc.moveTo(0, y);
            } else {
                gc.lineTo(i * bw, y);
            }
        }
        gc.stroke();
        gc.setGlobalAlpha(1);
    }

    private void fillBins(GraphicsContext gc, int[] bins, int max, double bw, Color c) {
        gc.setFill(c);
        for (int i = 0; i < 256; i++) {
            double h = Math.min(1.0, bins[i] / (double) max) * (H - 6);
            gc.fillRect(i * bw, H - h, Math.max(bw, 1), h);
        }
    }

    private void waveform(GraphicsContext gc, int[] channels, Color[] colors) {
        int n = channels.length;
        int cw = Analysis.WF_W / n;
        int[] px = new int[Analysis.WF_W * Analysis.WF_H];
        for (int k = 0; k < n; k++) {
            int[] wf = last.waveform[channels[k]];
            int max = 1;
            for (int v : wf) {
                max = Math.max(max, v);
            }
            double norm = Math.log1p(max);
            int cr = (int) (colors[k].getRed() * 255);
            int cg = (int) (colors[k].getGreen() * 255);
            int cb = (int) (colors[k].getBlue() * 255);
            for (int row = 0; row < Analysis.WF_H; row++) {
                for (int col = 0; col < cw; col++) {
                    int srcCol = col * n; // decimate columns when drawing parade
                    int v = 0;
                    for (int d = 0; d < n; d++) {
                        v = Math.max(v, wf[row * Analysis.WF_W + Math.min(Analysis.WF_W - 1, srcCol + d)]);
                    }
                    if (v > 0) {
                        double a = Math.min(1.0, Math.log1p(v) / norm * 1.4);
                        px[row * Analysis.WF_W + k * cw + col] = ((int) (a * 255) << 24) | (cr << 16) | (cg << 8) | cb;
                    }
                }
            }
        }
        WritableImage img = new WritableImage(Analysis.WF_W, Analysis.WF_H);
        img.getPixelWriter().setPixels(0, 0, Analysis.WF_W, Analysis.WF_H, PixelFormat.getIntArgbInstance(), px, 0, Analysis.WF_W);
        gc.setStroke(Color.web("#2a2a2e"));
        for (int i = 1; i < 4; i++) {
            gc.strokeLine(0, H * i / 4.0, W, H * i / 4.0);
        }
        gc.drawImage(img, 0, 0, Analysis.WF_W, Analysis.WF_H, 0, 0, W, H);
    }

    private void vector(GraphicsContext gc) {
        int[] px = new int[256 * 256];
        int max = 1;
        for (int v : last.vector) {
            max = Math.max(max, v);
        }
        double norm = Math.log1p(max);
        for (int i = 0; i < px.length; i++) {
            int v = last.vector[i];
            if (v > 0) {
                int a = (int) (Math.min(1.0, Math.log1p(v) / norm * 1.5) * 255);
                px[i] = (a << 24) | 0x66E0A0;
            }
        }
        WritableImage img = new WritableImage(256, 256);
        img.getPixelWriter().setPixels(0, 0, 256, 256, PixelFormat.getIntArgbInstance(), px, 0, 256);
        double size = H;
        double ox = (W - size) / 2.0;
        gc.setStroke(Color.web("#33333a"));
        gc.strokeOval(ox + 4, 4, size - 8, size - 8);
        gc.strokeOval(ox + size * 0.25, size * 0.25, size * 0.5, size * 0.5);
        gc.strokeLine(ox, size / 2, ox + size, size / 2);
        gc.strokeLine(ox + size / 2, 0, ox + size / 2, size);
        // skin-tone reference line (~123 degrees from +Cb toward +Cr)
        double ang = Math.toRadians(123);
        gc.setStroke(Color.web("#d9a066"));
        gc.strokeLine(ox + size / 2, size / 2, ox + size / 2 + Math.cos(ang) * size * 0.45, size / 2 - Math.sin(ang) * size * 0.45);
        gc.drawImage(img, 0, 0, 256, 256, ox, 0, size, size);
    }
}
