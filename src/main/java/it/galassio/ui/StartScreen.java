package it.galassio.ui;

import it.galassio.Theme;
import it.galassio.io.RecentProjects;
import java.io.File;
import java.nio.file.Path;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** Home hub: one place for new/open and every recent project, as a card grid. */
public final class StartScreen extends BorderPane {
    public interface StartScreenHandler {
        void onNewProject();

        void onOpenFile();

        void onImportPhotos();

        void onOpenRecent(Path path);
    }

    private final StartScreenHandler handler;
    private final FlowPane grid = new FlowPane(18, 18);
    private final TextField search = new TextField();
    private final Label heading = new Label("Recent projects");

    public StartScreen(Stage stage, StartScreenHandler handler) {
        this.handler = handler;
        setStyle("-fx-background-color: " + Theme.rgb(Theme.BACKGROUND) + ";");
        setLeft(sidebar());
        setCenter(content());
        refresh();
    }

    private VBox sidebar() {
        VBox side = new VBox(12);
        side.setPadding(new Insets(28, 20, 20, 20));
        side.setPrefWidth(260);
        side.setMinWidth(260);
        side.setStyle("-fx-background-color: " + Theme.rgb(Theme.CHROME) + "; -fx-border-color: transparent "
                + Theme.rgb(Theme.BORDER) + " transparent transparent;");
        HBox brand = new HBox(10);
        brand.setAlignment(Pos.CENTER_LEFT);
        Image logo = loadLogo();
        if (logo != null) {
            ImageView iv = new ImageView(logo);
            iv.setFitWidth(36);
            iv.setFitHeight(36);
            iv.setPreserveRatio(true);
            brand.getChildren().add(iv);
        }
        VBox names = new VBox(0);
        Label title = new Label("Halation");
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: 600; -fx-text-fill: " + Theme.rgb(Theme.TEXT_PRIMARY) + ";");
        Label sub = new Label("Color Grading Studio");
        sub.setStyle("-fx-font-size: 11px; -fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";");
        names.getChildren().addAll(title, sub);
        brand.getChildren().add(names);

        Button create = new Button("New project");
        create.getStyleClass().add("primary");
        create.setMaxWidth(Double.MAX_VALUE);
        create.setOnAction(e -> handler.onNewProject());
        Button open = new Button("Open project...");
        open.setMaxWidth(Double.MAX_VALUE);
        open.setOnAction(e -> handler.onOpenFile());
        Button imp = new Button("Import photos...");
        imp.setMaxWidth(Double.MAX_VALUE);
        imp.setOnAction(e -> handler.onImportPhotos());
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Label hint = new Label("Tip: drop photos or a .hproj file anywhere to start.");
        hint.setWrapText(true);
        hint.setStyle("-fx-font-size: 11px; -fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";");
        side.getChildren().addAll(brand, spacer(18), create, open, imp, spacer, hint);
        return side;
    }

    private Region spacer(double h) {
        Region r = new Region();
        r.setMinHeight(h);
        return r;
    }

    private VBox content() {
        VBox box = new VBox(16);
        box.setPadding(new Insets(28, 34, 20, 34));
        heading.setStyle("-fx-font-size: 18px; -fx-font-weight: 600; -fx-text-fill: " + Theme.rgb(Theme.TEXT_PRIMARY) + ";");
        search.setPromptText("Search projects");
        search.setPrefWidth(240);
        search.textProperty().addListener((o, a, b) -> refresh());
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox head = new HBox(heading, sp, search);
        head.setAlignment(Pos.CENTER_LEFT);
        grid.setPadding(new Insets(4, 0, 20, 0));
        ScrollPane sc = new ScrollPane(grid);
        sc.setFitToWidth(true);
        sc.setStyle("-fx-background: " + Theme.rgb(Theme.BACKGROUND) + "; -fx-background-color: transparent;");
        VBox.setVgrow(sc, Priority.ALWAYS);
        box.getChildren().addAll(head, sc);
        return box;
    }

    private void refresh() {
        grid.getChildren().clear();
        String q = search.getText() == null ? "" : search.getText().trim().toLowerCase();
        List<Path> projects = RecentProjects.list();
        int shown = 0;
        for (Path p : projects) {
            if (!q.isEmpty() && !p.getFileName().toString().toLowerCase().contains(q)) {
                continue;
            }
            grid.getChildren().add(card(p));
            shown++;
        }
        if (shown == 0) {
            Label empty = new Label(projects.isEmpty() ? "No projects yet. Create one or import photos to begin."
                    : "No project matches your search.");
            empty.setStyle("-fx-font-size: 13px; -fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";");
            grid.getChildren().add(empty);
        }
    }

    private VBox card(Path path) {
        VBox card = new VBox(8);
        card.setPrefWidth(236);
        card.setMinWidth(236);
        card.setPadding(new Insets(10));
        card.setCursor(Cursor.HAND);
        String base = "-fx-background-color: " + Theme.rgb(Theme.PANEL) + "; -fx-background-radius: 12; -fx-border-color: "
                + Theme.rgb(Theme.BORDER) + "; -fx-border-radius: 12; -fx-border-width: 1;";
        String hover = "-fx-background-color: " + Theme.rgb(Theme.PANEL) + "; -fx-background-radius: 12; -fx-border-color: "
                + Theme.rgb(Theme.ACCENT) + "; -fx-border-radius: 12; -fx-border-width: 2; -fx-effect: dropshadow(gaussian, "
                + Theme.rgba(Theme.ACCENT, 0.35) + ", 12, 0.3, 0, 3);";
        card.setStyle(base);
        ImageView iv = new ImageView();
        iv.setPreserveRatio(true);
        iv.setFitWidth(214);
        iv.setFitHeight(136);
        Label ph = new Label("▦");
        ph.setStyle("-fx-font-size: 34px; -fx-text-fill: " + Theme.rgb(Theme.BORDER) + ";");
        StackPane thumb = new StackPane(ph, iv);
        thumb.setPrefSize(214, 136);
        thumb.setMinSize(214, 136);
        thumb.setMaxSize(214, 136);
        thumb.setStyle("-fx-background-color: rgb(20,20,22); -fx-background-radius: 8;");
        Label name = new Label(path.getFileName().toString().replaceFirst("\\.[^.]+$", ""));
        name.setStyle("-fx-font-size: 13px; -fx-font-weight: 600; -fx-text-fill: " + Theme.rgb(Theme.TEXT_PRIMARY) + ";");
        Label meta = new Label(" ");
        meta.setStyle("-fx-font-size: 11px; -fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";");
        Label where = new Label(path.getParent() == null ? "" : path.getParent().toString());
        where.setMaxWidth(214);
        where.setStyle("-fx-font-size: 10px; -fx-text-fill: rgb(100,100,104);");
        card.getChildren().addAll(thumb, name, meta, where);

        Thread t = new Thread(() -> {
            RecentProjects.Summary s = RecentProjects.summarize(path);
            Image img = s.cover() == null ? null : new Image(s.cover().toUri().toString(), 428, 272, true, true, false);
            Platform.runLater(() -> {
                name.setText(s.name());
                meta.setText(s.photos() + (s.photos() == 1 ? " photo" : " photos") + "  ·  "
                        + DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(s.modified())));
                if (img != null && !img.isError()) {
                    iv.setImage(img);
                    ph.setVisible(false);
                }
            });
        }, "halation-home-thumb");
        t.setDaemon(true);
        t.start();

        card.setOnMouseEntered(e -> card.setStyle(hover));
        card.setOnMouseExited(e -> card.setStyle(base));
        card.setOnMouseClicked(e -> {
            if (e.getButton() == javafx.scene.input.MouseButton.PRIMARY) {
                handler.onOpenRecent(path);
            }
        });
        ContextMenu menu = new ContextMenu();
        MenuItem open = new MenuItem("Open");
        open.setOnAction(e -> handler.onOpenRecent(path));
        MenuItem forget = new MenuItem("Remove from recent");
        forget.setOnAction(e -> {
            RecentProjects.remove(path);
            refresh();
        });
        MenuItem reveal = new MenuItem("Show in folder");
        reveal.setOnAction(e -> {
            try {
                new ProcessBuilder("explorer.exe", "/select,", path.toAbsolutePath().toString()).start();
            } catch (Exception ignored) {
                // ignore
            }
        });
        menu.getItems().addAll(open, reveal, forget);
        card.setOnContextMenuRequested(e -> menu.show(card, e.getScreenX(), e.getScreenY()));
        return card;
    }

    private Image loadLogo() {
        try {
            var s = getClass().getResourceAsStream("/Halation Logo.png");
            if (s != null) {
                return new Image(s);
            }
        } catch (Exception ignored) {
            // fall through
        }
        File f = new File("Logo/Halation Logo.png");
        return f.exists() ? new Image(f.toURI().toString()) : null;
    }
}
