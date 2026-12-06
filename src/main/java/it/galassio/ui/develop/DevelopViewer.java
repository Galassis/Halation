package it.galassio.ui.develop;

import it.galassio.Theme;
import it.galassio.engine.Analysis;
import it.galassio.engine.ColorSpaces;
import it.galassio.engine.Pipeline;
import it.galassio.engine.Settings;
import it.galassio.engine.SourceImage;
import it.galassio.model.PhotoModel;
import it.galassio.undo.SimpleAction;
import it.galassio.undo.UndoManager;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.value.ChangeListener;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.util.Duration;

/** Canvas viewer: fit/zoom/pan, before/after, clipping overlay, white-balance picker and crop tool. */
public final class DevelopViewer extends StackPane {
    public enum Compare { OFF, BEFORE, SPLIT }

    public enum Tool { NONE, WHITE_BALANCE, CROP }

    private static final int PREVIEW_DIM = 2048;

    private final Canvas canvas = new Canvas();
    private final Pane host = new Pane(canvas);
    private final Label readout = new Label();
    private final Label message = new Label();
    private final RenderService service = new RenderService();
    private final RenderService beforeService = new RenderService();
    private final UndoManager undo;
    private final PauseTransition fullDelay = new PauseTransition(Duration.millis(260));

    private PhotoModel photo;
    private RenderService.Output current;
    private RenderService.Output before;
    private WritableImage clipImage;
    private Consumer<Analysis.Result> analysisSink = a -> { };
    private Runnable onCropChanged = () -> { };

    private boolean fit = true;
    private double zoom = 1;
    private double cx;
    private double cy;
    private double lastX;
    private double lastY;
    private boolean panning;
    private Compare compare = Compare.OFF;
    private double split = 0.5;
    private boolean draggingSplit;
    private boolean clipping;
    private Tool tool = Tool.NONE;

    // crop tool state (normalised to the uncropped, straightened frame)
    private double cropX;
    private double cropY;
    private double cropW = 1;
    private double cropH = 1;
    private double cropAspect;
    private int cropDrag = -1;
    private final BooleanProperty cropActive = new SimpleBooleanProperty();

    private final ChangeListener<Number> revisionListener = (o, a, b) -> render();
    private final ChangeListener<SourceImage> sourceListener = (o, a, b) -> {
        fit = true;
        before = null;
        render();
    };

    public DevelopViewer(UndoManager undo) {
        this.undo = undo;
        setMinSize(0, 0);
        setStyle("-fx-background-color: rgb(14,14,15);");
        host.setMinSize(0, 0);
        getChildren().add(host);
        readout.setMouseTransparent(true);
        readout.setStyle("-fx-font-family: 'Consolas'; -fx-font-size: 11px; -fx-text-fill: #e8e8ea; -fx-background-color: rgba(0,0,0,0.55); -fx-padding: 3 7 3 7; -fx-background-radius: 3;");
        readout.setVisible(false);
        message.setMouseTransparent(true);
        message.setStyle("-fx-font-size: 14px; -fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";");
        StackPane.setAlignment(readout, javafx.geometry.Pos.TOP_LEFT);
        StackPane.setMargin(readout, new javafx.geometry.Insets(10));
        getChildren().addAll(message, readout);
        host.widthProperty().addListener((o, a, b) -> resizeCanvas());
        host.heightProperty().addListener((o, a, b) -> resizeCanvas());
        canvas.setOnScroll(this::scrolled);
        canvas.setOnMousePressed(this::pressed);
        canvas.setOnMouseDragged(this::dragged);
        canvas.setOnMouseReleased(this::released);
        canvas.setOnMouseMoved(this::moved);
        canvas.setOnMouseExited(e -> readout.setVisible(false));
        fullDelay.setOnFinished(e -> renderFull());
        showMessage("Import photos to start");
    }

    private void resizeCanvas() {
        canvas.setWidth(Math.max(1, host.getWidth()));
        canvas.setHeight(Math.max(1, host.getHeight()));
        draw();
    }

    public void setAnalysisSink(Consumer<Analysis.Result> sink) {
        this.analysisSink = sink == null ? a -> { } : sink;
    }

    public void setOnCropChanged(Runnable r) {
        this.onCropChanged = r == null ? () -> { } : r;
    }

    public BooleanProperty cropActiveProperty() {
        return cropActive;
    }

    public Tool tool() {
        return tool;
    }

    public void setPhoto(PhotoModel p) {
        if (photo != null) {
            photo.edit().revisionProperty().removeListener(revisionListener);
            photo.sourceProperty().removeListener(sourceListener);
        }
        if (cropActive.get()) {
            cancelCrop();
        }
        photo = p;
        current = null;
        before = null;
        clipImage = null;
        fit = true;
        service.cancelFull();
        if (p == null) {
            showMessage("Import photos to start");
            draw();
            return;
        }
        p.edit().revisionProperty().addListener(revisionListener);
        p.sourceProperty().addListener(sourceListener);
        if (p.sourceProperty().get() == null) {
            showMessage(p.errorProperty().get() != null ? "Cannot open: " + p.errorProperty().get() : "Loading " + p.nameProperty().get() + "...");
            p.errorProperty().addListener((o, a, b) -> {
                if (photo == p && b != null) {
                    showMessage("Cannot open: " + b);
                }
            });
        } else {
            render();
        }
        draw();
    }

    private void showMessage(String m) {
        message.setText(m);
        message.setVisible(m != null && !m.isEmpty());
    }

    private Settings renderSettings() {
        Settings s = photo.edit().snapshot();
        if (cropActive.get()) {
            s = s.with("crop_x", 0).with("crop_y", 0).with("crop_w", 1).with("crop_h", 1);
        }
        return s;
    }

    public void render() {
        if (photo == null || photo.sourceProperty().get() == null) {
            return;
        }
        SourceImage src = photo.sourceProperty().get();
        service.cancelFull();
        fullDelay.stop();
        service.requestPreview(src, renderSettings(), PREVIEW_DIM, true, out -> {
            boolean first = current == null;
            current = out;
            showMessage("");
            if (first || fit) {
                fit = fit || first;
            }
            clipImage = null;
            if (out.analysis() != null) {
                analysisSink.accept(out.analysis());
            }
            draw();
            if (compare != Compare.OFF) {
                renderBefore();
            }
            if (needsFull()) {
                fullDelay.playFromStart();
            }
        });
    }

    private boolean needsFull() {
        if (current == null || current.full() || fit) {
            return false;
        }
        return zoom > current.w() / (double) current.fullW() * 1.0001;
    }

    private void renderFull() {
        if (photo == null || photo.sourceProperty().get() == null || !needsFull()) {
            return;
        }
        showMessage("Rendering full resolution...");
        service.requestFull(photo.sourceProperty().get(), renderSettings(), out -> {
            current = out;
            showMessage("");
            clipImage = null;
            draw();
        }, t -> showMessage("Full-resolution render failed: " + (t instanceof OutOfMemoryError ? "not enough memory" : t.getMessage())));
    }

    private void renderBefore() {
        if (photo == null || photo.sourceProperty().get() == null) {
            return;
        }
        Settings s = photo.edit().snapshot().geometryOnly();
        if (cropActive.get()) {
            s = s.with("crop_x", 0).with("crop_y", 0).with("crop_w", 1).with("crop_h", 1);
        }
        beforeService.requestPreview(photo.sourceProperty().get(), s, PREVIEW_DIM, false, out -> {
            before = out;
            draw();
        });
    }

    // ---------------------------------------------------------------- view state

    public void setCompare(Compare c) {
        compare = c;
        if (c != Compare.OFF) {
            renderBefore();
        }
        draw();
    }

    public Compare compare() {
        return compare;
    }

    public void toggleClipping() {
        clipping = !clipping;
        clipImage = null;
        draw();
    }

    public boolean clipping() {
        return clipping;
    }

    public void setFit() {
        fit = true;
        draw();
    }

    public void zoomTo100() {
        zoomAt(1.0, canvas.getWidth() / 2, canvas.getHeight() / 2);
    }

    public void setTool(Tool t) {
        if (tool == Tool.CROP && t != Tool.CROP && cropActive.get()) {
            cancelCrop();
        }
        tool = t;
        canvas.setCursor(t == Tool.WHITE_BALANCE ? javafx.scene.Cursor.CROSSHAIR : javafx.scene.Cursor.DEFAULT);
        if (t == Tool.CROP) {
            startCrop();
        }
    }

    private double fitZoom() {
        if (current == null) {
            return 1;
        }
        double pad = 24;
        return Math.max(0.01, Math.min((canvas.getWidth() - pad) / current.fullW(), (canvas.getHeight() - pad) / current.fullH()));
    }

    private double effZoom() {
        return fit ? fitZoom() : zoom;
    }

    private double toScreenX(double fx) {
        return canvas.getWidth() / 2 + (fx - centerX()) * effZoom();
    }

    private double toScreenY(double fy) {
        return canvas.getHeight() / 2 + (fy - centerY()) * effZoom();
    }

    private double centerX() {
        return fit ? current.fullW() / 2.0 : cx;
    }

    private double centerY() {
        return fit ? current.fullH() / 2.0 : cy;
    }

    private void zoomAt(double newZoom, double sx, double sy) {
        if (current == null) {
            return;
        }
        double z0 = effZoom();
        double fx = centerX() + (sx - canvas.getWidth() / 2) / z0;
        double fy = centerY() + (sy - canvas.getHeight() / 2) / z0;
        double minZ = fitZoom();
        newZoom = Math.max(minZ, Math.min(8, newZoom));
        fit = Math.abs(newZoom - minZ) < 1e-6;
        zoom = newZoom;
        cx = fx - (sx - canvas.getWidth() / 2) / newZoom;
        cy = fy - (sy - canvas.getHeight() / 2) / newZoom;
        clampCenter();
        draw();
        if (needsFull()) {
            fullDelay.playFromStart();
        }
    }

    private void clampCenter() {
        if (current == null) {
            return;
        }
        cx = Math.max(0, Math.min(current.fullW(), cx));
        cy = Math.max(0, Math.min(current.fullH(), cy));
    }

    // ---------------------------------------------------------------- input

    private void scrolled(javafx.scene.input.ScrollEvent e) {
        if (current == null) {
            return;
        }
        double factor = Math.pow(1.0015, e.getDeltaY());
        zoomAt(effZoom() * factor, e.getX(), e.getY());
        e.consume();
    }

    private void pressed(MouseEvent e) {
        lastX = e.getX();
        lastY = e.getY();
        if (current == null) {
            return;
        }
        if (e.getClickCount() == 2 && tool != Tool.CROP && e.getButton() == MouseButton.PRIMARY) {
            if (fit) {
                zoomAt(1.0, e.getX(), e.getY());
            } else {
                fit = true;
                draw();
            }
            return;
        }
        if (compare == Compare.SPLIT && Math.abs(e.getX() - splitX()) < 10) {
            draggingSplit = true;
            return;
        }
        if (tool == Tool.WHITE_BALANCE && e.getButton() == MouseButton.PRIMARY) {
            pickWhiteBalance(e);
            return;
        }
        if (tool == Tool.CROP && cropActive.get()) {
            cropDrag = cropHit(e.getX(), e.getY());
            if (cropDrag >= 0) {
                return;
            }
        }
        panning = true;
    }

    private void dragged(MouseEvent e) {
        double dx = e.getX() - lastX;
        double dy = e.getY() - lastY;
        lastX = e.getX();
        lastY = e.getY();
        if (current == null) {
            return;
        }
        if (draggingSplit) {
            split = Math.max(0.02, Math.min(0.98, e.getX() / canvas.getWidth()));
            draw();
        } else if (cropDrag >= 0) {
            dragCrop(e, dx, dy);
        } else if (panning && !fit) {
            cx -= dx / zoom;
            cy -= dy / zoom;
            clampCenter();
            draw();
        } else if (panning && fit) {
            // start panning from fit only after zooming; ignore
        }
    }

    private void released(MouseEvent e) {
        panning = false;
        draggingSplit = false;
        cropDrag = -1;
    }

    private void moved(MouseEvent e) {
        if (current == null) {
            return;
        }
        double z = effZoom();
        double fx = centerX() + (e.getX() - canvas.getWidth() / 2) / z;
        double fy = centerY() + (e.getY() - canvas.getHeight() / 2) / z;
        if (fx < 0 || fy < 0 || fx >= current.fullW() || fy >= current.fullH()) {
            readout.setVisible(false);
            return;
        }
        int px = (int) Math.min(current.w() - 1, fx / current.fullW() * current.w());
        int py = (int) Math.min(current.h() - 1, fy / current.fullH() * current.h());
        int argb = current.argb()[py * current.w() + px];
        readout.setText(String.format("R %d  G %d  B %d    %.1f%%  %.0f,%.0f", (argb >> 16) & 255, (argb >> 8) & 255, argb & 255,
                z * 100, fx, fy));
        readout.setVisible(true);
        if (tool == Tool.CROP && cropActive.get()) {
            canvas.setCursor(cursorFor(cropHit(e.getX(), e.getY())));
        }
    }

    private void pickWhiteBalance(MouseEvent e) {
        double z = effZoom();
        double fx = centerX() + (e.getX() - canvas.getWidth() / 2) / z;
        double fy = centerY() + (e.getY() - canvas.getHeight() / 2) / z;
        if (fx < 0 || fy < 0 || fx >= current.fullW() || fy >= current.fullH()) {
            return;
        }
        int px = (int) (fx / current.fullW() * current.w());
        int py = (int) (fy / current.fullH() * current.h());
        double r = 0;
        double g = 0;
        double b = 0;
        int n = 0;
        for (int y = Math.max(0, py - 2); y <= Math.min(current.h() - 1, py + 2); y++) {
            for (int x = Math.max(0, px - 2); x <= Math.min(current.w() - 1, px + 2); x++) {
                int p = current.argb()[y * current.w() + x];
                r += ColorSpaces.decode(((p >> 16) & 255) / 255f);
                g += ColorSpaces.decode(((p >> 8) & 255) / 255f);
                b += ColorSpaces.decode((p & 255) / 255f);
                n++;
            }
        }
        double[] delta = Pipeline.whiteBalanceFromNeutral(r / n, g / n, b / n);
        var temp = photo.edit().prop("temp");
        var tint = photo.edit().prop("tint");
        double t0 = temp.get();
        double i0 = tint.get();
        double t1 = Math.max(-100, Math.min(100, t0 + delta[0]));
        double i1 = Math.max(-100, Math.min(100, i0 + delta[1]));
        undo.run(new SimpleAction(() -> {
            temp.set(t0);
            tint.set(i0);
        }, () -> {
            temp.set(t1);
            tint.set(i1);
        }));
        setTool(Tool.NONE);
        onCropChanged.run();
    }

    // ---------------------------------------------------------------- crop tool

    private void startCrop() {
        if (photo == null || current == null) {
            return;
        }
        var ed = photo.edit();
        // express the existing crop in the uncropped frame (the same normalisation the pipeline uses)
        cropX = ed.get("crop_x");
        cropY = ed.get("crop_y");
        cropW = Math.min(ed.get("crop_w"), 1 - cropX);
        cropH = Math.min(ed.get("crop_h"), 1 - cropY);
        cropActive.set(true);
        fit = true;
        render();
    }

    public void commitCrop() {
        if (!cropActive.get() || photo == null) {
            return;
        }
        var ed = photo.edit();
        double[] before = {ed.get("crop_x"), ed.get("crop_y"), ed.get("crop_w"), ed.get("crop_h")};
        double[] after = {clamp01(cropX), clamp01(cropY), Math.min(cropW, 1 - cropX), Math.min(cropH, 1 - cropY)};
        cropActive.set(false);
        tool = Tool.NONE;
        Runnable apply = () -> { };
        undo.run(new SimpleAction(() -> setCrop(before), () -> setCrop(after)));
        fit = true;
        render();
        onCropChanged.run();
    }

    public void cancelCrop() {
        cropActive.set(false);
        tool = Tool.NONE;
        fit = true;
        render();
        onCropChanged.run();
    }

    public void resetCrop() {
        cropX = 0;
        cropY = 0;
        cropW = 1;
        cropH = 1;
        draw();
    }

    private void setCrop(double[] c) {
        var ed = photo.edit();
        ed.prop("crop_x").set(c[0]);
        ed.prop("crop_y").set(c[1]);
        ed.prop("crop_w").set(c[2]);
        ed.prop("crop_h").set(c[3]);
    }

    private static double clamp01(double v) {
        return Math.max(0, Math.min(1, v));
    }

    /** @param ratio width/height in pixels, 0 = free, negative = "original" */
    public void setCropAspect(double ratio) {
        if (current == null) {
            cropAspect = ratio;
            return;
        }
        cropAspect = ratio < 0 ? current.fullW() / (double) current.fullH() : ratio;
        if (cropAspect > 0) {
            applyAspect();
        }
        draw();
    }

    private void applyAspect() {
        double imgAspect = current.fullW() / (double) current.fullH();
        // pixel aspect = (cropW*W)/(cropH*H) = cropAspect
        double w = cropW;
        double h = w * imgAspect / cropAspect;
        if (h > 1 - cropY || h > 1) {
            h = Math.min(1 - cropY, 1);
            w = h * cropAspect / imgAspect;
        }
        if (cropX + w > 1) {
            cropX = 1 - w;
        }
        cropW = w;
        cropH = h;
    }

    private double[] cropScreenRect() {
        double x0 = toScreenX(cropX * current.fullW());
        double y0 = toScreenY(cropY * current.fullH());
        double x1 = toScreenX((cropX + cropW) * current.fullW());
        double y1 = toScreenY((cropY + cropH) * current.fullH());
        return new double[] {x0, y0, x1, y1};
    }

    /** 0..7 handles (TL,T,TR,R,BR,B,BL,L), 8 = move, -1 = none. */
    private int cropHit(double mx, double my) {
        double[] r = cropScreenRect();
        double[][] pts = {{r[0], r[1]}, {(r[0] + r[2]) / 2, r[1]}, {r[2], r[1]}, {r[2], (r[1] + r[3]) / 2},
            {r[2], r[3]}, {(r[0] + r[2]) / 2, r[3]}, {r[0], r[3]}, {r[0], (r[1] + r[3]) / 2}};
        for (int i = 0; i < 8; i++) {
            if (cropAspect > 0 && i % 2 == 1) {
                continue;
            }
            if (Math.hypot(pts[i][0] - mx, pts[i][1] - my) < 11) {
                return i;
            }
        }
        if (mx > r[0] && mx < r[2] && my > r[1] && my < r[3]) {
            return 8;
        }
        return -1;
    }

    private javafx.scene.Cursor cursorFor(int h) {
        return switch (h) {
            case 0, 4 -> javafx.scene.Cursor.NW_RESIZE;
            case 2, 6 -> javafx.scene.Cursor.NE_RESIZE;
            case 1, 5 -> javafx.scene.Cursor.N_RESIZE;
            case 3, 7 -> javafx.scene.Cursor.E_RESIZE;
            case 8 -> javafx.scene.Cursor.MOVE;
            default -> javafx.scene.Cursor.DEFAULT;
        };
    }

    private void dragCrop(MouseEvent e, double dxs, double dys) {
        double z = effZoom();
        double dx = dxs / z / current.fullW();
        double dy = dys / z / current.fullH();
        double l = cropX;
        double t = cropY;
        double r = cropX + cropW;
        double b = cropY + cropH;
        double min = 0.02;
        switch (cropDrag) {
            case 8 -> {
                double nx = Math.max(0, Math.min(1 - cropW, cropX + dx));
                double ny = Math.max(0, Math.min(1 - cropH, cropY + dy));
                cropX = nx;
                cropY = ny;
                draw();
                return;
            }
            case 0 -> { l += dx; t += dy; }
            case 1 -> t += dy;
            case 2 -> { r += dx; t += dy; }
            case 3 -> r += dx;
            case 4 -> { r += dx; b += dy; }
            case 5 -> b += dy;
            case 6 -> { l += dx; b += dy; }
            case 7 -> l += dx;
            default -> { }
        }
        l = Math.max(0, Math.min(r - min, l));
        t = Math.max(0, Math.min(b - min, t));
        r = Math.min(1, Math.max(l + min, r));
        b = Math.min(1, Math.max(t + min, b));
        if (cropAspect > 0 && cropDrag % 2 == 0) {
            double imgAspect = current.fullW() / (double) current.fullH();
            double w = r - l;
            double h = w * imgAspect / cropAspect;
            boolean anchorLeft = cropDrag == 2 || cropDrag == 4;
            boolean anchorTop = cropDrag == 6 || cropDrag == 4;
            if (anchorTop) {
                b = t + h;
            } else {
                t = b - h;
            }
            if (t < 0 || b > 1) {
                h = anchorTop ? Math.min(1 - t, h) : Math.min(b, h);
                w = h * cropAspect / imgAspect;
                if (anchorTop) {
                    b = t + h;
                } else {
                    t = b - h;
                }
                if (anchorLeft) {
                    r = l + w;
                } else {
                    l = r - w;
                }
            }
        }
        cropX = l;
        cropY = t;
        cropW = r - l;
        cropH = b - t;
        draw();
    }

    // ---------------------------------------------------------------- drawing

    private double splitX() {
        return canvas.getWidth() * split;
    }

    private void draw() {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setFill(Color.web("#0e0e0f"));
        gc.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
        if (current == null) {
            return;
        }
        double z = effZoom();
        double dx = toScreenX(0);
        double dy = toScreenY(0);
        double dw = current.fullW() * z;
        double dh = current.fullH() * z;
        // transparent-ish shadow border
        gc.setFill(Color.web("#000000"));
        gc.fillRect(dx - 1, dy - 1, dw + 2, dh + 2);
        boolean smooth = !(current.full() && z >= 1.0);
        gc.setImageSmoothing(smooth);
        if (compare == Compare.BEFORE && before != null) {
            gc.drawImage(before.image(), 0, 0, before.w(), before.h(), dx, dy, dw, dh);
        } else if (compare == Compare.SPLIT && before != null) {
            double sx = splitX();
            gc.save();
            gc.beginPath();
            gc.rect(0, 0, sx, canvas.getHeight());
            gc.clip();
            gc.drawImage(before.image(), 0, 0, before.w(), before.h(), dx, dy, dw, dh);
            gc.restore();
            gc.save();
            gc.beginPath();
            gc.rect(sx, 0, canvas.getWidth() - sx, canvas.getHeight());
            gc.clip();
            gc.drawImage(current.image(), 0, 0, current.w(), current.h(), dx, dy, dw, dh);
            gc.restore();
            gc.setStroke(Color.WHITE);
            gc.setLineWidth(1.5);
            gc.strokeLine(sx, 0, sx, canvas.getHeight());
            gc.setFill(Color.WHITE);
            gc.fillOval(sx - 7, canvas.getHeight() / 2 - 7, 14, 14);
            gc.setFill(Color.web("#00000099"));
            gc.fillText("BEFORE", 14, canvas.getHeight() - 14);
            gc.fillText("AFTER", canvas.getWidth() - 56, canvas.getHeight() - 14);
        } else {
            gc.drawImage(current.image(), 0, 0, current.w(), current.h(), dx, dy, dw, dh);
        }
        if (clipping) {
            if (clipImage == null) {
                clipImage = buildClipImage();
            }
            gc.drawImage(clipImage, 0, 0, current.w(), current.h(), dx, dy, dw, dh);
        }
        if (cropActive.get()) {
            drawCrop(gc);
        }
    }

    private WritableImage buildClipImage() {
        int w = current.w();
        int h = current.h();
        int[] px = new int[w * h];
        int[] src = current.argb();
        for (int i = 0; i < px.length; i++) {
            int p = src[i];
            int r = (p >> 16) & 255;
            int g = (p >> 8) & 255;
            int b = p & 255;
            if (r >= 254 || g >= 254 || b >= 254) {
                px[i] = 0xCCFF2020;
            } else if (r <= 1 || g <= 1 || b <= 1) {
                px[i] = 0xCC2060FF;
            }
        }
        WritableImage img = new WritableImage(w, h);
        img.getPixelWriter().setPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), px, 0, w);
        return img;
    }

    private void drawCrop(GraphicsContext gc) {
        double[] r = cropScreenRect();
        double ix0 = toScreenX(0);
        double iy0 = toScreenY(0);
        double ix1 = toScreenX(current.fullW());
        double iy1 = toScreenY(current.fullH());
        gc.setFill(Color.web("#000000a0"));
        gc.fillRect(ix0, iy0, ix1 - ix0, r[1] - iy0);
        gc.fillRect(ix0, r[3], ix1 - ix0, iy1 - r[3]);
        gc.fillRect(ix0, r[1], r[0] - ix0, r[3] - r[1]);
        gc.fillRect(r[2], r[1], ix1 - r[2], r[3] - r[1]);
        gc.setStroke(Color.WHITE);
        gc.setLineWidth(1.4);
        gc.strokeRect(r[0], r[1], r[2] - r[0], r[3] - r[1]);
        gc.setStroke(Color.web("#ffffff66"));
        gc.setLineWidth(0.8);
        for (int i = 1; i <= 2; i++) {
            double gx = r[0] + (r[2] - r[0]) * i / 3.0;
            double gy = r[1] + (r[3] - r[1]) * i / 3.0;
            gc.strokeLine(gx, r[1], gx, r[3]);
            gc.strokeLine(r[0], gy, r[2], gy);
        }
        double[][] hp = {{r[0], r[1]}, {(r[0] + r[2]) / 2, r[1]}, {r[2], r[1]}, {r[2], (r[1] + r[3]) / 2},
            {r[2], r[3]}, {(r[0] + r[2]) / 2, r[3]}, {r[0], r[3]}, {r[0], (r[1] + r[3]) / 2}};
        gc.setFill(Color.WHITE);
        for (int i = 0; i < 8; i++) {
            if (cropAspect > 0 && i % 2 == 1) {
                continue;
            }
            gc.fillRect(hp[i][0] - 4, hp[i][1] - 4, 8, 8);
        }
        gc.setFill(Color.web("#ffffffcc"));
        gc.fillText(String.format("%d x %d px", Math.round(cropW * current.fullW()), Math.round(cropH * current.fullH())),
                r[0] + 6, r[3] - 8);
    }
}
