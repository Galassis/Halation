package it.galassio.ui;

import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;

public final class WindowResizer {
    private static final int BORDER = 5;

    private final Stage stage;
    private final Scene scene;

    private double startX, startY, startW, startH, startScreenX, startScreenY;
    private boolean resizing;
    private Cursor resizeCursor = Cursor.DEFAULT;

    public static void install(Stage stage, Scene scene) {
        new WindowResizer(stage, scene);
    }

    private WindowResizer(Stage stage, Scene scene) {
        this.stage = stage;
        this.scene = scene;

        scene.addEventFilter(MouseEvent.MOUSE_MOVED, this::updateCursor);
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, this::onPressed);
        scene.addEventFilter(MouseEvent.MOUSE_DRAGGED, this::onDragged);
        scene.addEventFilter(MouseEvent.MOUSE_RELEASED, this::onReleased);
    }

    private Cursor computeCursor(double x, double y) {
        if (stage.isMaximized()) return Cursor.DEFAULT;
        double w = scene.getWidth();
        double h = scene.getHeight();
        boolean n = y < BORDER;
        boolean s = y > h - BORDER;
        boolean west = x < BORDER;
        boolean e = x > w - BORDER;

        if (n && west) return Cursor.NW_RESIZE;
        if (n && e) return Cursor.NE_RESIZE;
        if (s && west) return Cursor.SW_RESIZE;
        if (s && e) return Cursor.SE_RESIZE;
        if (n) return Cursor.N_RESIZE;
        if (s) return Cursor.S_RESIZE;
        if (e) return Cursor.E_RESIZE;
        if (west) return Cursor.W_RESIZE;
        return Cursor.DEFAULT;
    }

    private void updateCursor(MouseEvent event) {
        if (resizing) return;
        resizeCursor = computeCursor(event.getSceneX(), event.getSceneY());
        scene.setCursor(resizeCursor);
    }

    private void onPressed(MouseEvent event) {
        resizeCursor = computeCursor(event.getSceneX(), event.getSceneY());
        if (resizeCursor == Cursor.DEFAULT) return;
        resizing = true;
        startX = stage.getX();
        startY = stage.getY();
        startW = stage.getWidth();
        startH = stage.getHeight();
        startScreenX = event.getScreenX();
        startScreenY = event.getScreenY();
        event.consume();
    }

    private void onDragged(MouseEvent event) {
        if (!resizing) return;
        double dx = event.getScreenX() - startScreenX;
        double dy = event.getScreenY() - startScreenY;
        double minW = Math.max(stage.getMinWidth(), 400);
        double minH = Math.max(stage.getMinHeight(), 300);

        if (resizeCursor == Cursor.E_RESIZE || resizeCursor == Cursor.NE_RESIZE || resizeCursor == Cursor.SE_RESIZE) {
            stage.setWidth(Math.max(minW, startW + dx));
        }
        if (resizeCursor == Cursor.S_RESIZE || resizeCursor == Cursor.SE_RESIZE || resizeCursor == Cursor.SW_RESIZE) {
            stage.setHeight(Math.max(minH, startH + dy));
        }
        if (resizeCursor == Cursor.W_RESIZE || resizeCursor == Cursor.NW_RESIZE || resizeCursor == Cursor.SW_RESIZE) {
            double newW = startW - dx;
            if (newW >= minW) {
                stage.setX(startX + dx);
                stage.setWidth(newW);
            }
        }
        if (resizeCursor == Cursor.N_RESIZE || resizeCursor == Cursor.NW_RESIZE || resizeCursor == Cursor.NE_RESIZE) {
            double newH = startH - dy;
            if (newH >= minH) {
                stage.setY(startY + dy);
                stage.setHeight(newH);
            }
        }
        event.consume();
    }

    private void onReleased(MouseEvent event) {
        if (resizing) {
            resizing = false;
            updateCursor(event);
            event.consume();
        }
    }
}
