package it.galassio.ui;

import it.galassio.Theme;
import it.galassio.io.ImageExporter;
import it.galassio.model.CatalogModel;
import it.galassio.model.PhotoModel;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;

/** Export dialog: every option here is honoured by {@link ImageExporter}, which runs the full-resolution pipeline. */
public final class ExportDialog {
    private ExportDialog() {
    }

    public static void show(Stage owner, CatalogModel catalog) {
        Stage st = new Stage();
        st.initOwner(owner);
        st.initModality(Modality.APPLICATION_MODAL);
        st.setTitle("Export");

        VBox root = new VBox(14);
        root.setPadding(new Insets(22));
        root.setStyle("-fx-background-color: " + Theme.rgb(Theme.PANEL) + ";");
        Label header = new Label("Export photos");
        header.setStyle("-fx-font-size: 18px; -fx-font-weight: 700; -fx-text-fill: white;");

        ComboBox<String> scope = new ComboBox<>(FXCollections.observableArrayList("Current photo", "All photos (" + catalog.photos().size() + ")"));
        scope.getSelectionModel().selectFirst();
        ComboBox<ImageExporter.Format> format = new ComboBox<>(FXCollections.observableArrayList(ImageExporter.Format.values()));
        format.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(ImageExporter.Format f) {
                return f == null ? "" : f.label;
            }

            @Override
            public ImageExporter.Format fromString(String s) {
                return null;
            }
        });
        format.getSelectionModel().select(ImageExporter.Format.JPEG);
        Slider quality = new Slider(10, 100, 92);
        Label qLabel = new Label("92");
        qLabel.setStyle("-fx-text-fill: #ccc;");
        quality.valueProperty().addListener((o, a, b) -> qLabel.setText(Integer.toString(b.intValue())));
        quality.disableProperty().bind(format.valueProperty().isNotEqualTo(ImageExporter.Format.JPEG));
        ComboBox<String> resize = new ComboBox<>(FXCollections.observableArrayList("Original size", "Long edge (px)", "Percentage"));
        resize.getSelectionModel().selectFirst();
        TextField resizeValue = new TextField("2048");
        resizeValue.setPrefWidth(80);
        resizeValue.disableProperty().bind(resize.getSelectionModel().selectedIndexProperty().isEqualTo(0));
        ComboBox<String> sharpen = new ComboBox<>(FXCollections.observableArrayList("None", "Low", "Standard", "High"));
        sharpen.getSelectionModel().select(0);
        TextField folder = new TextField(Path.of(System.getProperty("user.home"), "Pictures", "Halation Export").toString());
        folder.setPrefWidth(280);
        Button browse = new Button("Browse...");
        browse.setOnAction(e -> {
            DirectoryChooser dc = new DirectoryChooser();
            File f = dc.showDialog(st);
            if (f != null) {
                folder.setText(f.getAbsolutePath());
            }
        });
        TextField suffix = new TextField("_halation");

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        int r = 0;
        grid.addRow(r++, label("Export"), scope);
        grid.addRow(r++, label("Format"), format);
        grid.addRow(r++, label("Quality"), new HBox(8, quality, qLabel));
        grid.addRow(r++, label("Resize"), new HBox(8, resize, resizeValue));
        grid.addRow(r++, label("Output sharpening"), sharpen);
        grid.addRow(r++, label("Folder"), new HBox(6, folder, browse));
        grid.addRow(r++, label("File suffix"), suffix);

        ProgressBar progress = new ProgressBar(0);
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setVisible(false);
        Label status = new Label("Colour space: sRGB. Edits are rendered at full resolution.");
        status.setWrapText(true);
        status.setStyle("-fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + "; -fx-font-size: 11px;");
        Button export = new Button("Export");
        export.setStyle("-fx-background-color: " + Theme.rgb(Theme.ACCENT) + "; -fx-text-fill: white; -fx-font-weight: 700; -fx-padding: 7 22 7 22;");
        Button close = new Button("Close");
        close.setOnAction(e -> st.close());
        HBox buttons = new HBox(10, close, export);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        HBox.setHgrow(progress, Priority.ALWAYS);

        final Task<?>[] running = new Task<?>[1];
        export.setOnAction(e -> {
            if (running[0] != null && running[0].isRunning()) {
                running[0].cancel();
                return;
            }
            List<PhotoModel> photos = new ArrayList<>();
            if (scope.getSelectionModel().getSelectedIndex() == 0) {
                if (catalog.activeProperty().get() != null) {
                    photos.add(catalog.activeProperty().get());
                }
            } else {
                photos.addAll(catalog.photos());
            }
            if (photos.isEmpty()) {
                status.setText("Nothing to export.");
                return;
            }
            int value;
            try {
                value = Integer.parseInt(resizeValue.getText().trim());
            } catch (NumberFormatException ex) {
                value = 2048;
            }
            ImageExporter.ResizeMode mode = switch (resize.getSelectionModel().getSelectedIndex()) {
                case 1 -> ImageExporter.ResizeMode.LONG_EDGE;
                case 2 -> ImageExporter.ResizeMode.PERCENT;
                default -> ImageExporter.ResizeMode.ORIGINAL;
            };
            if (mode == ImageExporter.ResizeMode.LONG_EDGE && (value < 16 || value > 30000)
                    || mode == ImageExporter.ResizeMode.PERCENT && (value < 1 || value > 400)) {
                status.setText("Resize value out of range.");
                return;
            }
            ImageExporter.Options opts = new ImageExporter.Options(format.getValue(), (int) quality.getValue(), mode, value,
                    sharpen.getSelectionModel().getSelectedIndex());
            Path dir = Path.of(folder.getText().trim());
            String suf = suffix.getText();
            List<PhotoModel> jobs = photos;
            Task<Integer> task = new Task<>() {
                @Override
                protected Integer call() throws Exception {
                    int done = 0;
                    java.util.Set<String> used = new java.util.HashSet<>();
                    for (int i = 0; i < jobs.size(); i++) {
                        if (isCancelled()) {
                            break;
                        }
                        PhotoModel p = jobs.get(i);
                        updateMessage("Rendering " + p.nameProperty().get() + " (" + (i + 1) + "/" + jobs.size() + ")");
                        updateProgress(i, jobs.size());
                        if (p.sourceProperty().get() == null) {
                            continue;
                        }
                        String base = p.nameProperty().get().replaceFirst("\\.[^.]+$", "").replaceAll("[\\\\/:*?\"<>|]", "_");
                        String name = base + suf;
                        int n = 2;
                        while (!used.add(name.toLowerCase()) || java.nio.file.Files.exists(dir.resolve(name + "." + opts.format().extension))) {
                            name = base + suf + "_" + n++;
                        }
                        // settings snapshot must be taken on the FX thread
                        var holder = new it.galassio.engine.Settings[1];
                        var latch = new java.util.concurrent.CountDownLatch(1);
                        Platform.runLater(() -> {
                            holder[0] = p.edit().snapshot();
                            latch.countDown();
                        });
                        latch.await();
                        ImageExporter.export(p.sourceProperty().get(), holder[0], opts, dir.resolve(name + "." + opts.format().extension),
                                this::isCancelled);
                        done++;
                    }
                    updateProgress(jobs.size(), jobs.size());
                    return done;
                }
            };
            running[0] = task;
            progress.setVisible(true);
            progress.progressProperty().bind(task.progressProperty());
            status.textProperty().bind(task.messageProperty());
            export.setText("Cancel");
            task.setOnSucceeded(ev -> {
                status.textProperty().unbind();
                status.setText("Exported " + task.getValue() + " file(s) to " + dir);
                export.setText("Export");
            });
            task.setOnFailed(ev -> {
                status.textProperty().unbind();
                Throwable t = task.getException();
                status.setText("Export failed: " + (t instanceof OutOfMemoryError ? "not enough memory for this image size" : t.getMessage()));
                export.setText("Export");
            });
            task.setOnCancelled(ev -> {
                status.textProperty().unbind();
                status.setText("Export cancelled.");
                export.setText("Export");
            });
            Thread t = new Thread(task, "halation-export");
            t.setDaemon(true);
            t.start();
        });

        root.getChildren().addAll(header, grid, progress, status, buttons);
        Scene scene = new Scene(root, 540, 460);
        Theme.applyGlobalCSS(scene);
        st.setScene(scene);
        st.show();
    }

    private static Label label(String t) {
        Label l = new Label(t);
        l.setStyle("-fx-text-fill: " + Theme.rgb(Theme.TEXT_PRIMARY) + "; -fx-font-size: 12px;");
        l.setMinWidth(120);
        return l;
    }
}
