package it.galassio;

import it.galassio.io.ProjectIO;
import it.galassio.model.LayerModel;
import it.galassio.model.ProjectModel;
import it.galassio.ui.AdjustmentPanel;
import it.galassio.ui.ColorWheelsPanel;
import it.galassio.ui.LayerPanel;
import it.galassio.ui.ViewerPane;
import it.galassio.ui.WindowResizer;
import it.galassio.undo.SimpleAction;
import it.galassio.undo.UndoManager;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.MouseButton;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

public final class HalationApp extends Application {
    private final ProjectModel project = new ProjectModel();
    private final UndoManager undoManager = new UndoManager();
    private final Label status = new Label("No project");
    private Stage stage;
    private double dragX;
    private double dragY;
    private boolean dragging;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        stage.initStyle(StageStyle.UNDECORATED);
        stage.setTitle("Halation");
        if (Branding.applicationIcon() != null) {
            stage.getIcons().add(Branding.applicationIcon());
        }

        BorderPane root = new BorderPane();
        HBox caption = createCaption();
        root.setTop(caption);
        LayerPanel layerPanel = new LayerPanel(project, undoManager, this::openImages);
        layerPanel.setRenameHandler(this::renameLayer);
        AdjustmentPanel adjustmentPanel = new AdjustmentPanel(project, undoManager);
        root.setLeft(layerPanel);
        BorderPane editor = new BorderPane(new ViewerPane(project));
        editor.setBottom(new ColorWheelsPanel(project, undoManager));
        root.setCenter(editor);
        root.setRight(adjustmentPanel);
        root.setBottom(createStatusBar());
        root.setStyle("-fx-background-color: " + Theme.rgb(Theme.BACKGROUND) + ";"
                + "-fx-border-color: " + Theme.rgb(Theme.BORDER) + ";"
                + "-fx-border-width: 1;");
        installDropTarget(root);

        project.nameProperty().addListener((obs, oldValue, newValue) -> updateTitle());
        project.projectPathProperty().addListener((obs, oldValue, newValue) -> updateStatus());
        project.activeLayerProperty().addListener((obs, oldValue, newValue) -> updateStatus());

        Scene scene = new Scene(root, 1420, 900);
        Theme.applyGlobalCSS(scene);
        installShortcuts(scene);
        stage.setMinWidth(1120);
        stage.setMinHeight(720);
        stage.setScene(scene);
        stage.show();
        boolean nativeCaption = CustomCaptionBridge.apply(stage, caption);
        if (!nativeCaption) {
            installWindowDrag(caption);
            WindowResizer.install(stage, scene);
        }

        List<String> args = getParameters().getRaw();
        if (!args.isEmpty()) {
            Platform.runLater(() -> openPath(Path.of(args.get(0))));
        } else {
            Platform.runLater(() -> showNewProjectDialog(false));
        }
    }

    private HBox createCaption() {
        HBox caption = new HBox(6);
        caption.setAlignment(Pos.CENTER_LEFT);
        caption.setMinHeight(32);
        caption.setPrefHeight(32);
        caption.setPadding(new Insets(0, 0, 0, 8));
        caption.setStyle("-fx-background-color: " + Theme.rgb(Theme.CHROME) + ";"
                + "-fx-border-color: transparent transparent " + Theme.rgb(Theme.BORDER) + " transparent;");

        if (Branding.applicationIcon() != null) {
            javafx.scene.image.ImageView logo = new javafx.scene.image.ImageView(Branding.applicationIcon());
            logo.setFitWidth(14);
            logo.setFitHeight(14);
            logo.setPreserveRatio(true);
            caption.getChildren().add(logo);
        }

        MenuBar menuBar = new MenuBar();
        menuBar.setStyle("-fx-background-color: transparent; -fx-padding: 0 4 0 4;");

        Menu file = new Menu("File");
        file.getItems().setAll(createFileMenuItems());

        Menu edit = new Menu("Edit");
        edit.getItems().setAll(
            item("Undo", undoManager::undo),
            item("Redo", undoManager::redo)
        );

        menuBar.getMenus().addAll(file, edit);

        Region leftSpacer = new Region();
        HBox.setHgrow(leftSpacer, Priority.ALWAYS);

        Label title = new Label("Halation");
        title.setStyle(labelStyle(12, Theme.TEXT_MUTED, true));
        title.setAlignment(Pos.CENTER);
        title.setMouseTransparent(true);

        Region rightSpacer = new Region();
        HBox.setHgrow(rightSpacer, Priority.ALWAYS);

        Button minBtn = createWindowButton("M 0,5 H 10", false);
        minBtn.setOnAction(e -> stage.setIconified(true));

        Button maxBtn = createWindowButton("M 1.5,1.5 H 8.5 V 8.5 H 1.5 Z", false);
        maxBtn.setOnAction(e -> stage.setMaximized(!stage.isMaximized()));

        Button closeBtn = createWindowButton("M 1,1 L 9,9 M 9,1 L 1,9", true);
        closeBtn.setOnAction(e -> Platform.exit());

        HBox windowControls = new HBox(0, minBtn, maxBtn, closeBtn);
        caption.getChildren().addAll(menuBar, leftSpacer, title, rightSpacer, windowControls);
        return caption;
    }

    private Button createWindowButton(String svgData, boolean isClose) {
        javafx.scene.shape.SVGPath path = new javafx.scene.shape.SVGPath();
        path.setContent(svgData);
        path.setStroke(Theme.TEXT_PRIMARY);
        path.setStrokeWidth(1.2);
        if (svgData.contains("Z")) {
            path.setFill(Color.TRANSPARENT);
        } else {
            path.setFill(Color.TRANSPARENT);
        }

        Button btn = new Button();
        btn.setGraphic(path);
        btn.setMinSize(46, 32);
        btn.setPrefSize(46, 32);
        btn.setFocusTraversable(false);
        String baseStyle = "-fx-background-color: transparent; -fx-background-radius: 0; -fx-border-width: 0;";
        String hoverStyle = "-fx-background-color: " + (isClose ? "#E81123" : Theme.rgb(Theme.PANEL_RAISED)) + ";"
                + "-fx-background-radius: 0; -fx-border-width: 0;";
        btn.setStyle(baseStyle);
        btn.setOnMouseEntered(e -> {
            btn.setStyle(hoverStyle);
            if (isClose) path.setStroke(Color.WHITE);
        });
        btn.setOnMouseExited(e -> {
            btn.setStyle(baseStyle);
            path.setStroke(Theme.TEXT_PRIMARY);
        });
        return btn;
    }

    private List<MenuItem> createFileMenuItems() {
        MenuItem fresh = item("New...", () -> showNewProjectDialog(true));
        MenuItem open = item("Open...", this::openFile);
        Menu recent = new Menu("Open Recent");
        recent.setDisable(true);
        MenuItem close = item("Close", this::closeProject);
        MenuItem save = item("Save", this::saveProject);
        MenuItem rename = item("Rename", this::renameProject);
        MenuItem quit = item("Quit", Platform::exit);
        MenuItem saveAs = item("Save As...", this::saveProjectAs);
        return List.of(fresh, open, recent, close, save, rename, quit, new SeparatorMenuItem(), saveAs);
    }

    private MenuItem item(String label, Runnable action) {
        MenuItem item = new MenuItem(label);
        item.setOnAction(event -> action.run());
        return item;
    }

    private HBox createStatusBar() {
        HBox bar = new HBox(status);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(4, 10, 4, 10));
        bar.setStyle("-fx-background-color: " + Theme.rgb(Theme.CHROME) + ";"
                + "-fx-border-color: " + Theme.rgb(Theme.BORDER) + " transparent transparent transparent;");
        status.setStyle(labelStyle(11, Theme.TEXT_MUTED, false));
        return bar;
    }

    private void installShortcuts(Scene scene) {
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.Z, KeyCombination.CONTROL_DOWN), undoManager::undo);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.Y, KeyCombination.CONTROL_DOWN), undoManager::redo);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.Z, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN), undoManager::redo);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.S, KeyCombination.CONTROL_DOWN), this::saveProject);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.O, KeyCombination.CONTROL_DOWN), this::openFile);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.N, KeyCombination.CONTROL_DOWN), () -> showNewProjectDialog(true));
    }

    private void showNewProjectDialog(boolean clearAfterCreate) {
        Dialog<ProjectSpec> dialog = new Dialog<>();
        Theme.styleDialog(dialog);
        dialog.initOwner(stage);
        dialog.setTitle("New Project");
        dialog.setHeaderText("Create a Halation project");
        ButtonType create = new ButtonType("Create Project", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(create, ButtonType.CANCEL);
        TextField name = new TextField(project.nameProperty().get());
        TextField location = new TextField(defaultProjectFolder().toString());
        ComboBox<String> color = new ComboBox<>(FXCollections.observableArrayList("Rec.709 Gamma 2.4", "sRGB", "Display P3"));
        color.getSelectionModel().selectFirst();
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.add(dialogLabel("Name"), 0, 0);
        grid.add(name, 1, 0);
        grid.add(dialogLabel("Location"), 0, 1);
        grid.add(location, 1, 1);
        grid.add(dialogLabel("Color"), 0, 2);
        grid.add(color, 1, 2);
        dialog.getDialogPane().setContent(grid);
        dialog.setResultConverter(type -> type == create
                ? new ProjectSpec(name.getText().trim().isBlank() ? "Untitled Project" : name.getText().trim(),
                        Path.of(location.getText().trim()))
                : null);
        Optional<ProjectSpec> result = dialog.showAndWait();
        result.ifPresent(spec -> {
            if (clearAfterCreate) {
                project.clear();
            }
            project.nameProperty().set(spec.name());
            project.projectPathProperty().set(spec.location().resolve(safeFileName(spec.name()) + "." + ProjectIO.EXTENSION));
            updateStatus();
        });
    }

    private void openFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Open");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Halation project or image", "*.hproj", "*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif"),
                new FileChooser.ExtensionFilter("Halation project", "*.hproj"),
                new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif"));
        File file = chooser.showOpenDialog(stage);
        if (file != null) {
            openPath(file.toPath());
        }
    }

    private void openImages() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Import images");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif"));
        List<File> files = chooser.showOpenMultipleDialog(stage);
        if (files != null) {
            importFiles(files);
        }
    }

    private void openPath(Path path) {
        if (path.toString().toLowerCase().endsWith("." + ProjectIO.EXTENSION)) {
            try {
                ProjectIO.load(project, path);
                updateTitle();
                updateStatus();
            } catch (Exception exception) {
                showInfo("Open failed", "Halation could not open this project.");
            }
            return;
        }
        if (isImage(path.toFile())) {
            importFiles(List.of(path.toFile()));
        }
    }

    private void importFiles(List<File> files) {
        files.stream().filter(this::isImage).forEach(file -> {
            LayerModel layer = LayerModel.fromPath(file.toPath());
            undoManager.run(new SimpleAction(() -> project.removeLayer(layer), () -> project.addLayer(layer)));
        });
        updateStatus();
    }

    private void saveProject() {
        if (project.projectPathProperty().get() == null) {
            saveProjectAs();
            return;
        }
        writeProject(project.projectPathProperty().get());
    }

    private void saveProjectAs() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Halation project");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Halation project", "*.hproj"));
        chooser.setInitialFileName(safeFileName(project.nameProperty().get()) + "." + ProjectIO.EXTENSION);
        File file = chooser.showSaveDialog(stage);
        if (file != null) {
            writeProject(ensureExtension(file.toPath(), ProjectIO.EXTENSION));
        }
    }

    private void writeProject(Path path) {
        try {
            ProjectIO.save(project, path);
            updateStatus();
        } catch (Exception exception) {
            showInfo("Save failed", "Halation could not save this project.");
        }
    }

    private void closeProject() {
        project.clear();
        project.nameProperty().set("Untitled Project");
        project.projectPathProperty().set(null);
        updateStatus();
    }

    private void renameProject() {
        TextInputDialog dialog = new TextInputDialog(project.nameProperty().get());
        Theme.styleDialog(dialog);
        dialog.initOwner(stage);
        dialog.setTitle("Rename Project");
        dialog.setHeaderText("Rename project");
        dialog.setContentText("Name");
        dialog.showAndWait().ifPresent(name -> {
            String oldName = project.nameProperty().get();
            String newName = name.trim();
            if (!newName.isBlank() && !oldName.equals(newName)) {
                undoManager.run(new SimpleAction(() -> project.nameProperty().set(oldName), () -> project.nameProperty().set(newName)));
            }
        });
    }

    private void renameLayer(LayerModel layer) {
        TextInputDialog dialog = new TextInputDialog(layer.nameProperty().get());
        Theme.styleDialog(dialog);
        dialog.initOwner(stage);
        dialog.setTitle("Rename Layer");
        dialog.setHeaderText("Rename layer");
        dialog.setContentText("Name");
        dialog.showAndWait().ifPresent(name -> {
            String oldName = layer.nameProperty().get();
            String newName = name.trim();
            if (!newName.isBlank() && !oldName.equals(newName)) {
                undoManager.run(new SimpleAction(() -> layer.nameProperty().set(oldName), () -> layer.nameProperty().set(newName)));
            }
        });
    }

    private void installDropTarget(javafx.scene.Node node) {
        node.setOnDragOver(event -> {
            Dragboard board = event.getDragboard();
            if (board.hasFiles() && board.getFiles().stream().anyMatch(file -> isImage(file)
                    || file.getName().toLowerCase().endsWith("." + ProjectIO.EXTENSION))) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });
        node.setOnDragDropped(event -> {
            Dragboard board = event.getDragboard();
            if (board.hasFiles()) {
                Optional<File> projectFile = board.getFiles().stream()
                        .filter(file -> file.getName().toLowerCase().endsWith("." + ProjectIO.EXTENSION))
                        .findFirst();
                if (projectFile.isPresent()) {
                    openPath(projectFile.get().toPath());
                } else {
                    importFiles(board.getFiles());
                }
                event.setDropCompleted(true);
            }
            event.consume();
        });
    }

    private boolean isImage(File file) {
        String name = file.getName().toLowerCase();
        return file.isFile() && (name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg")
                || name.endsWith(".bmp") || name.endsWith(".gif"));
    }

    private void updateTitle() {
        stage.setTitle(project.nameProperty().get() + " - Halation");
    }

    private void updateStatus() {
        String path = project.projectPathProperty().get() == null ? "Unsaved" : project.projectPathProperty().get().getFileName().toString();
        String layer = project.activeLayerProperty().get() == null ? "No layer" : project.activeLayerProperty().get().nameProperty().get();
        status.setText(project.nameProperty().get() + "  \u00B7  " + path + "  \u00B7  " + layer);
        updateTitle();
    }

    private double restoredWidth = 1420;

    private void installWindowDrag(javafx.scene.Node caption) {
        stage.widthProperty().addListener((obs, oldV, newV) -> {
            if (!stage.isMaximized()) restoredWidth = newV.doubleValue();
        });

        caption.setOnMousePressed(event -> {
            if (event.getButton() != MouseButton.PRIMARY) return;
            if (isInteractiveTarget(event)) return;
            dragging = true;
            dragX = event.getScreenX() - stage.getX();
            dragY = event.getScreenY() - stage.getY();
        });
        caption.setOnMouseDragged(event -> {
            if (!dragging) return;
            if (stage.isMaximized()) {
                double relativeX = (event.getScreenX() - stage.getX()) / stage.getWidth();
                stage.setMaximized(false);
                dragX = restoredWidth * relativeX;
                dragY = event.getScreenY() - stage.getY();
            }
            stage.setX(event.getScreenX() - dragX);
            stage.setY(event.getScreenY() - dragY);
        });
        caption.setOnMouseReleased(event -> dragging = false);
        caption.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2 && !isInteractiveTarget(event)) {
                stage.setMaximized(!stage.isMaximized());
            }
        });
    }

    private boolean isInteractiveTarget(javafx.scene.input.MouseEvent event) {
        javafx.scene.Node target = event.getPickResult().getIntersectedNode();
        while (target != null) {
            if (target instanceof javafx.scene.control.ButtonBase ||
                target instanceof MenuBar ||
                target instanceof javafx.scene.control.MenuBar) {
                return true;
            }
            target = target.getParent();
        }
        return false;
    }

    private Label dialogLabel(String text) {
        Label label = new Label(text);
        label.setMinWidth(78);
        label.setStyle(labelStyle(12, Theme.TEXT_PRIMARY, false));
        return label;
    }

    private Path defaultProjectFolder() {
        return Path.of(System.getProperty("user.home"), "Documents", "Halation Projects");
    }

    private Path ensureExtension(Path path, String extension) {
        String name = path.getFileName().toString().toLowerCase();
        if (name.endsWith("." + extension)) {
            return path;
        }
        return path.resolveSibling(path.getFileName() + "." + extension);
    }

    private String safeFileName(String value) {
        return value.replaceAll("[^A-Za-z0-9._-]+", "_");
    }

    private String labelStyle(int size, Color color, boolean bold) {
        return "-fx-font-family: '" + Theme.FONT + "';"
                + "-fx-font-size: " + size + "px;"
                + "-fx-font-weight: " + (bold ? "700" : "400") + ";"
                + "-fx-text-fill: " + Theme.rgb(color) + ";";
    }

    private void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        Theme.styleDialog(alert);
        alert.initOwner(stage);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private record ProjectSpec(String name, Path location) {
    }
}
