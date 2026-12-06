package it.galassio;

import it.galassio.io.CatalogIO;
import it.galassio.model.CatalogModel;
import it.galassio.model.PhotoModel;
import it.galassio.ui.ExportDialog;
import it.galassio.ui.StartScreen;
import it.galassio.ui.develop.DevelopView;
import it.galassio.ui.develop.LibraryView;
import it.galassio.ui.WindowResizer;
import it.galassio.undo.SimpleAction;
import it.galassio.undo.UndoManager;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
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
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

public final class HalationApp extends Application {
    private final CatalogModel catalog = new CatalogModel();
    private final UndoManager undoManager = new UndoManager();
    private final Label status = new Label("No project");
    private Stage stage;
    private double dragX;
    private double dragY;
    private boolean dragging;
    private HBox caption;
    private MenuBar menuBar;
    private StackPane contentStack;
    private BorderPane root;
    private DevelopView develop;
    private boolean inLibrary;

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

        // Build the caption bar (always visible)
        caption = createCaption();

        // Content stack switches between start screen and workspaces
        contentStack = new StackPane();
        contentStack.setStyle("-fx-background-color: " + Theme.rgb(Theme.BACKGROUND) + ";"
                + "-fx-border-color: " + Theme.rgb(Theme.BORDER) + ";"
                + "-fx-border-width: 1;");

        root = new BorderPane();
        root.setTop(caption);
        root.setCenter(contentStack);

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

        // Show start screen on launch
        showStartScreen();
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

        menuBar = new MenuBar();
        menuBar.setStyle("-fx-background-color: transparent; -fx-padding: 0 4 0 4;");

        Menu file = new Menu("File");
        file.getItems().setAll(createFileMenuItems());

        Menu edit = new Menu("Edit");
        edit.getItems().setAll(
            item("Undo", undoManager::undo),
            item("Redo", undoManager::redo),
            new SeparatorMenuItem(),
            item("Copy Settings", () -> { if (develop != null) develop.copySettings(); }),
            item("Paste Settings", () -> { if (develop != null) develop.pasteSettings(); }),
            item("Auto Tone", () -> { if (develop != null) develop.autoTone(); }),
            item("Reset All Settings", () -> { if (develop != null) develop.resetAll(); })
        );

        Menu view = new Menu("View");
        view.getItems().setAll(
            item("Library", this::showLibrary),
            item("Develop", this::showDevelop)
        );

        menuBar.getMenus().addAll(file, edit, view);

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

    // ============== Screen Navigation ==============

    private void showStartScreen() {
        contentStack.getChildren().clear();
        menuBar.setVisible(false);

        StartScreen startScreen = new StartScreen(stage, new StartScreen.StartScreenHandler() {
            @Override
            public void onNewProject() {
                showNewProjectDialog(true);
            }

            @Override
            public void onOpenFile() {
                openFile();
            }

            @Override
            public void onImportPhotos() {
                catalog.clear();
                undoManager.clear();
                catalog.nameProperty().set("Untitled Project");
                catalog.projectPathProperty().set(null);
                showLibrary();
                openImages();
            }

            @Override
            public void onOpenRecent(Path path) {
                openPath(path);
            }
        });
        installDropTarget(startScreen);
        contentStack.getChildren().add(startScreen);
    }

    private void showImageWorkspace() {
        if (catalog.photos().isEmpty()) {
            showLibrary();
            Platform.runLater(() -> {
                if (catalog.photos().isEmpty() && catalog.projectPathProperty().get() == null) {
                    showNewProjectDialog(false);
                }
            });
        } else if (inLibrary) {
            showLibrary();
        } else {
            showDevelop();
        }
    }

    private void installWorkspace(javafx.scene.Node view, boolean photosPage) {
        contentStack.getChildren().clear();
        menuBar.setVisible(true);
        BorderPane workspace = new BorderPane(view);
        workspace.setBottom(createStatusBar(photosPage));
        installDropTarget(workspace);
        catalog.nameProperty().addListener((obs, oldValue, newValue) -> updateTitle());
        contentStack.getChildren().add(workspace);
        updateStatus();
    }

    private void showLibrary() {
        inLibrary = true;
        develop = null;
        installWorkspace(new LibraryView(catalog, this::openImages, photo -> showDevelop()), true);
    }

    private void showDevelop() {
        inLibrary = false;
        develop = new DevelopView(stage, catalog, undoManager, this::openImages,
                () -> ExportDialog.show(stage, catalog), this::showLibrary);
        installWorkspace(develop, false);
    }

    private List<MenuItem> createFileMenuItems() {
        MenuItem home = item("Main Menu / Home", this::showStartScreen);
        MenuItem fresh = item("New Project...", () -> showNewProjectDialog(true));
        MenuItem open = item("Open...", this::openFile);
        MenuItem save = item("Save", this::saveProject);
        MenuItem saveAs = item("Save As...", this::saveProjectAs);
        MenuItem imp = item("Import Photos...", this::openImages);
        MenuItem export = item("Export...", () -> ExportDialog.show(stage, catalog));
        MenuItem quit = item("Quit", Platform::exit);
        return List.of(home, new SeparatorMenuItem(), fresh, open, save, saveAs, new SeparatorMenuItem(), imp, export,
                new SeparatorMenuItem(), quit);
    }

    private MenuItem item(String label, Runnable action) {
        MenuItem item = new MenuItem(label);
        item.setOnAction(event -> action.run());
        return item;
    }

    private HBox createStatusBar(boolean photosPage) {
        HBox bar = new HBox(12);
        bar.setAlignment(Pos.CENTER);
        bar.setPadding(new Insets(6, 12, 6, 12));
        bar.setStyle("-fx-background-color: " + Theme.rgb(Theme.CHROME) + ";"
                + "-fx-border-color: " + Theme.rgb(Theme.BORDER) + " transparent transparent transparent;");
        status.setStyle(labelStyle(11, Theme.TEXT_MUTED, false));
        status.setMaxWidth(420);

        Region left = new Region();
        HBox.setHgrow(left, Priority.ALWAYS);
        Region right = new Region();
        HBox.setHgrow(right, Priority.ALWAYS);

        Button homePage = pageButton("Home", false, this::showStartScreen);
        Button photos = pageButton("Photos", photosPage, this::showLibrary);
        Button dev = pageButton("Develop", !photosPage, this::showDevelop);
        Button deliver = pageButton("Export", false, () -> ExportDialog.show(stage, catalog));
        HBox pageNav = new HBox(6, photos, dev, deliver);
        pageNav.setAlignment(Pos.CENTER);

        bar.getChildren().addAll(homePage, status, left, pageNav, right);
        return bar;
    }

    private Button pageButton(String label, boolean selected, Runnable action) {
        Button b = new Button(label);
        b.setFocusTraversable(false);
        if (selected) {
            b.setStyle("-fx-background-color: " + Theme.rgb(Theme.ACCENT) + "; -fx-text-fill: white; -fx-padding: 5 18 5 18;");
        } else {
            b.setStyle("-fx-padding: 5 18 5 18;");
        }
        b.setOnAction(e -> action.run());
        return b;
    }

    private void installShortcuts(Scene scene) {
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.Z, KeyCombination.CONTROL_DOWN), undoManager::undo);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.Y, KeyCombination.CONTROL_DOWN), undoManager::redo);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.Z, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN), undoManager::redo);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.S, KeyCombination.CONTROL_DOWN), this::saveProject);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.O, KeyCombination.CONTROL_DOWN), this::openFile);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.N, KeyCombination.CONTROL_DOWN), () -> showNewProjectDialog(true));
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.E, KeyCombination.CONTROL_DOWN), () -> ExportDialog.show(stage, catalog));
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.I, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN), this::openImages);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.C, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN), () -> { if (develop != null) develop.copySettings(); });
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.V, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN), () -> { if (develop != null) develop.pasteSettings(); });
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.U, KeyCombination.CONTROL_DOWN), () -> { if (develop != null) develop.autoTone(); });
    }

    private void showNewProjectDialog(boolean clearAfterCreate) {
        Dialog<ProjectSpec> dialog = new Dialog<>();
        Theme.styleDialog(dialog);
        dialog.initOwner(stage);
        dialog.setTitle("New Project");
        dialog.setHeaderText("Create a Halation project (working colour space: sRGB)");
        ButtonType create = new ButtonType("Create Project", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(create, ButtonType.CANCEL);
        TextField name = new TextField(catalog.nameProperty().get());
        TextField location = new TextField(defaultProjectFolder().toString());
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.add(dialogLabel("Name"), 0, 0);
        grid.add(name, 1, 0);
        grid.add(dialogLabel("Location"), 0, 1);
        grid.add(location, 1, 1);
        dialog.getDialogPane().setContent(grid);
        dialog.setResultConverter(type -> type == create
                ? new ProjectSpec(name.getText().trim().isBlank() ? "Untitled Project" : name.getText().trim(),
                        Path.of(location.getText().trim()))
                : null);
        Optional<ProjectSpec> result = dialog.showAndWait();
        result.ifPresent(spec -> {
            if (clearAfterCreate) {
                catalog.clear();
                undoManager.clear();
            }
            catalog.nameProperty().set(spec.name());
            catalog.projectPathProperty().set(spec.location().resolve(safeFileName(spec.name()) + "." + CatalogIO.EXTENSION));
            if (clearAfterCreate) {
                showLibrary();
            }
            updateStatus();
        });
    }

    private static final String[] IMAGE_EXT = {".png", ".jpg", ".jpeg", ".bmp", ".gif", ".tif", ".tiff"};

    private void openFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Open");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Halation project or image", "*.hproj", "*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif", "*.tif", "*.tiff"),
                new FileChooser.ExtensionFilter("Halation project", "*.hproj"),
                new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif", "*.tif", "*.tiff"));
        File file = chooser.showOpenDialog(stage);
        if (file != null) {
            openPath(file.toPath());
        }
    }

    private void openImages() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Import photos");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif", "*.tif", "*.tiff"));
        List<File> files = chooser.showOpenMultipleDialog(stage);
        if (files != null) {
            importFiles(files);
        }
    }

    private void openPath(Path path) {
        if (path.toString().toLowerCase().endsWith("." + CatalogIO.EXTENSION)) {
            try {
                CatalogIO.load(catalog, path);
                it.galassio.io.RecentProjects.add(path);
                undoManager.clear();
                inLibrary = false;
                if (catalog.photos().isEmpty()) {
                    showLibrary();
                } else {
                    showDevelop();
                }
                updateTitle();
                updateStatus();
            } catch (Exception exception) {
                showInfo("Open failed", "Halation could not open this project: " + exception.getMessage());
            }
            return;
        }
        if (isImage(path.toFile())) {
            importFiles(List.of(path.toFile()));
        }
    }

    private void importFiles(List<File> files) {
        List<File> images = files.stream().filter(this::isImage).toList();
        for (File file : images) {
            PhotoModel photo = new PhotoModel(file.toPath());
            int index = catalog.photos().size();
            undoManager.run(new SimpleAction(() -> catalog.remove(photo), () -> catalog.add(index, photo)));
        }
        if (!images.isEmpty() && develop == null && !inLibrary) {
            showDevelop();
        }
        updateStatus();
    }

    private void saveProject() {
        if (catalog.projectPathProperty().get() == null) {
            saveProjectAs();
            return;
        }
        writeProject(catalog.projectPathProperty().get());
    }

    private void saveProjectAs() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Halation project");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Halation project", "*.hproj"));
        chooser.setInitialFileName(safeFileName(catalog.nameProperty().get()) + "." + CatalogIO.EXTENSION);
        File file = chooser.showSaveDialog(stage);
        if (file != null) {
            writeProject(ensureExtension(file.toPath(), CatalogIO.EXTENSION));
        }
    }

    private void writeProject(Path path) {
        try {
            CatalogIO.save(catalog, path);
            it.galassio.io.RecentProjects.add(path);
            updateStatus();
        } catch (Exception exception) {
            showInfo("Save failed", "Halation could not save this project: " + exception.getMessage());
        }
    }

    private void installDropTarget(javafx.scene.Node node) {
        node.setOnDragOver(event -> {
            Dragboard board = event.getDragboard();
            if (board.hasFiles() && board.getFiles().stream().anyMatch(file -> isImage(file)
                    || file.getName().toLowerCase().endsWith("." + CatalogIO.EXTENSION))) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });
        node.setOnDragDropped(event -> {
            Dragboard board = event.getDragboard();
            if (board.hasFiles()) {
                Optional<File> projectFile = board.getFiles().stream()
                        .filter(file -> file.getName().toLowerCase().endsWith("." + CatalogIO.EXTENSION))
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
        if (!file.isFile()) {
            return false;
        }
        for (String ext : IMAGE_EXT) {
            if (name.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    private void updateTitle() {
        stage.setTitle(catalog.nameProperty().get() + " - Halation");
    }

    private void updateStatus() {
        String path = catalog.projectPathProperty().get() == null ? "Unsaved" : catalog.projectPathProperty().get().getFileName().toString();
        String photo = catalog.activeProperty().get() == null ? "No photo" : catalog.activeProperty().get().nameProperty().get();
        status.setText(catalog.nameProperty().get() + "  \u00B7  " + path + "  \u00B7  " + catalog.photos().size() + " photos  \u00B7  " + photo);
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
