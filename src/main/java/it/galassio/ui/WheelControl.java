package it.galassio.ui;

import it.galassio.Theme;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.PixelWriter;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

public final class WheelControl extends VBox {
    private static final int SIZE = 148;
    private static final double INNER_RADIUS = 58.0;
    private static final double OUTER_RADIUS = 67.0;

    private final Canvas canvas = new Canvas(SIZE, SIZE);
    private final TextField masterField = createField("0.00");
    private final TextField redField = createField("0.00");
    private final TextField greenField = createField("0.00");
    private final TextField blueField = createField("0.00");
    private Runnable onStart = () -> {};
    private WheelHandler onChange = (x, y, radius) -> {};
    private Runnable onEnd = () -> {};
    private double handleX;
    private double handleY;

    public WheelControl(String title) {
        setAlignment(Pos.TOP_CENTER);
        setSpacing(6);
        setMinWidth(SIZE + 10);

        Label label = new Label(title);
        label.setStyle("-fx-font-family: '" + Theme.FONT + "';"
                + "-fx-font-size: 11px;"
                + "-fx-font-weight: 700;"
                + "-fx-text-fill: " + Theme.rgb(Theme.TEXT_PRIMARY) + ";");

        Label reset = new Label("\u21BA");
        reset.setStyle("-fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + "; -fx-cursor: hand; -fx-font-size: 13px;");
        reset.setOnMouseEntered(e -> reset.setStyle("-fx-text-fill: white; -fx-cursor: hand; -fx-font-size: 13px;"));
        reset.setOnMouseExited(e -> reset.setStyle("-fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + "; -fx-cursor: hand; -fx-font-size: 13px;"));
        reset.setOnMouseClicked(e -> {
            onStart.run();
            handleX = 0;
            handleY = 0;
            draw();
            updateReadouts();
            onChange.changed(handleX, handleY, 0);
            onEnd.run();
        });

        HBox header = new HBox(6, label, reset);
        header.setAlignment(Pos.CENTER);

        HBox readouts = new HBox(4,
                createReadoutBox(masterField, Color.web("#bbbbbb")),
                createReadoutBox(redField, Color.web("#e84a4a")),
                createReadoutBox(greenField, Color.web("#4ae85b")),
                createReadoutBox(blueField, Color.web("#4a98e8")));
        readouts.setAlignment(Pos.CENTER);

        canvas.addEventHandler(MouseEvent.MOUSE_PRESSED, event -> {
            onStart.run();
            move(event);
        });
        canvas.addEventHandler(MouseEvent.MOUSE_DRAGGED, this::move);
        canvas.addEventHandler(MouseEvent.MOUSE_RELEASED, event -> onEnd.run());
        draw();
        getChildren().addAll(header, canvas, readouts);
    }

    private TextField createField(String text) {
        TextField field = new TextField(text);
        field.setPrefWidth(38);
        field.setMaxWidth(38);
        field.setAlignment(Pos.CENTER);
        field.setStyle("-fx-background-color: #141416;"
                + "-fx-text-fill: #d0d0d5;"
                + "-fx-font-family: 'Consolas';"
                + "-fx-font-size: 10px;"
                + "-fx-padding: 2 2 2 2;"
                + "-fx-border-color: transparent;"
                + "-fx-background-radius: 2;"
                + "-fx-border-radius: 2;");
        field.focusedProperty().addListener((obs, was, focused) -> {
            if (focused) {
                field.setStyle("-fx-background-color: #1e1e22;"
                        + "-fx-text-fill: white;"
                        + "-fx-font-family: 'Consolas';"
                        + "-fx-font-size: 10px;"
                        + "-fx-padding: 2 2 2 2;"
                        + "-fx-border-color: " + Theme.rgb(Theme.ACCENT) + ";"
                        + "-fx-background-radius: 2;"
                        + "-fx-border-radius: 2;");
                field.selectAll();
            } else {
                field.setStyle("-fx-background-color: #141416;"
                        + "-fx-text-fill: #d0d0d5;"
                        + "-fx-font-family: 'Consolas';"
                        + "-fx-font-size: 10px;"
                        + "-fx-padding: 2 2 2 2;"
                        + "-fx-border-color: transparent;"
                        + "-fx-background-radius: 2;"
                        + "-fx-border-radius: 2;");
                commitFieldValue(field);
            }
        });
        field.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                commitFieldValue(field);
                canvas.requestFocus();
            } else if (e.getCode() == KeyCode.ESCAPE) {
                updateReadouts();
                canvas.requestFocus();
            }
        });
        return field;
    }

    private void commitFieldValue(TextField field) {
        try {
            double value = Double.parseDouble(field.getText().trim());
            value = Math.max(-1.0, Math.min(1.0, value));
            onStart.run();
            if (field == redField) {
                handleX = value;
            } else if (field == greenField) {
                handleY = -value;
            } else if (field == blueField) {
            }
            draw();
            updateReadouts();
            double radius = Math.sqrt(handleX * handleX + handleY * handleY);
            onChange.changed(handleX, handleY, Math.min(1.0, radius));
            onEnd.run();
        } catch (NumberFormatException ignored) {
            updateReadouts();
        }
    }

    private VBox createReadoutBox(TextField field, Color lineColor) {
        javafx.scene.shape.Rectangle line = new javafx.scene.shape.Rectangle(38, 2, lineColor);
        line.setArcWidth(2);
        line.setArcHeight(2);
        VBox box = new VBox(1, field, line);
        box.setAlignment(Pos.TOP_CENTER);
        return box;
    }

    public void setOnStart(Runnable onStart) {
        this.onStart = onStart == null ? () -> {} : onStart;
    }

    public void setOnChange(WheelHandler onChange) {
        this.onChange = onChange == null ? (x, y, radius) -> {} : onChange;
    }

    public void setOnEnd(Runnable onEnd) {
        this.onEnd = onEnd == null ? () -> {} : onEnd;
    }

    public void resetVisual() {
        handleX = 0.0;
        handleY = 0.0;
        draw();
        updateReadouts();
    }

    private void move(MouseEvent event) {
        double x = (event.getX() - SIZE / 2.0) / INNER_RADIUS;
        double y = (event.getY() - SIZE / 2.0) / INNER_RADIUS;
        double radius = Math.sqrt(x * x + y * y);
        if (radius > 1.0) {
            x /= radius;
            y /= radius;
            radius = 1.0;
        }
        handleX = x;
        handleY = y;
        draw();
        updateReadouts();
        onChange.changed(handleX, handleY, radius);
    }

    private void draw() {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, SIZE, SIZE);
        PixelWriter writer = gc.getPixelWriter();
        double center = SIZE / 2.0;

        // Color wheel
        for (int py = 0; py < SIZE; py++) {
            for (int px = 0; px < SIZE; px++) {
                double dx = px + 0.5 - center;
                double dy = py + 0.5 - center;
                double distance = Math.sqrt(dx * dx + dy * dy);
                if (distance <= INNER_RADIUS) {
                    double hue = Math.toDegrees(Math.atan2(-dy, dx));
                    if (hue < 0) hue += 360.0;
                    double sat = Math.min(1.0, distance / INNER_RADIUS);
                    Color c = Color.hsb(hue, sat * 0.65, 0.15 + sat * 0.15);
                    writer.setColor(px, py, c);
                } else if (distance >= INNER_RADIUS + 2 && distance <= OUTER_RADIUS) {
                    double hue = Math.toDegrees(Math.atan2(-dy, dx));
                    if (hue < 0) hue += 360.0;
                    writer.setColor(px, py, Color.hsb(hue, 0.92, 0.88));
                }
            }
        }

        gc.setStroke(Color.web("#0e0e10"));
        gc.setLineWidth(2.5);
        gc.strokeOval(center - OUTER_RADIUS - 1, center - OUTER_RADIUS - 1,
                (OUTER_RADIUS + 1) * 2, (OUTER_RADIUS + 1) * 2);

        gc.setStroke(Color.web("#3a3a3e"));
        gc.setLineWidth(0.8);
        gc.strokeLine(center, center - INNER_RADIUS + 8, center, center + INNER_RADIUS - 8);
        gc.strokeLine(center - INNER_RADIUS + 8, center, center + INNER_RADIUS - 8, center);

        double hx = center + handleX * INNER_RADIUS;
        double hy = center + handleY * INNER_RADIUS;
        gc.setFill(Color.WHITE);
        gc.fillOval(hx - 4, hy - 4, 8, 8);
        gc.setStroke(Color.web("#0a0a0a"));
        gc.setLineWidth(1.5);
        gc.strokeOval(hx - 4, hy - 4, 8, 8);
    }

    private void updateReadouts() {
        redField.setText(String.format("%.2f", handleX));
        greenField.setText(String.format("%.2f", -handleY));
        blueField.setText(String.format("%.2f", Math.sqrt(handleX * handleX + handleY * handleY)));
        masterField.setText(String.format("%.2f", 1.00));
    }

    @FunctionalInterface
    public interface WheelHandler {
        void changed(double x, double y, double radius);
    }
}
