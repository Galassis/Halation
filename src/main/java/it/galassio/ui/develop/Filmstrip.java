package it.galassio.ui.develop;

import it.galassio.Theme;
import it.galassio.model.CatalogModel;
import it.galassio.model.PhotoModel;
import it.galassio.undo.SimpleAction;
import it.galassio.undo.UndoManager;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;

/** Horizontal strip of all photos in the project. */
public final class Filmstrip extends ScrollPane {
    private final HBox row = new HBox(6);
    private final CatalogModel catalog;
    private final UndoManager undo;

    public Filmstrip(CatalogModel catalog, UndoManager undo) {
        this.catalog = catalog;
        this.undo = undo;
        row.setPadding(new Insets(6, 10, 6, 10));
        setContent(row);
        setFitToHeight(true);
        setVbarPolicy(ScrollBarPolicy.NEVER);
        setHbarPolicy(ScrollBarPolicy.AS_NEEDED);
        setPrefHeight(112);
        setMinHeight(112);
        setStyle("-fx-background: " + Theme.rgb(Theme.CHROME) + "; -fx-background-color: " + Theme.rgb(Theme.CHROME)
                + "; -fx-border-color: " + Theme.rgb(Theme.BORDER) + " transparent transparent transparent;");
        row.setStyle("-fx-background-color: " + Theme.rgb(Theme.CHROME) + ";");
        catalog.photos().addListener((ListChangeListener<PhotoModel>) c -> rebuild());
        rebuild();
        // keep the active photo visible
        catalog.activeProperty().addListener((o, a, b) -> scrollToActive());
    }

    private void rebuild() {
        row.getChildren().clear();
        for (PhotoModel p : catalog.photos()) {
            PhotoCell cell = new PhotoCell(p, catalog, 104, false);
            cell.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY) {
                    catalog.activeProperty().set(p);
                }
            });
            ContextMenu menu = new ContextMenu();
            MenuItem copy = new MenuItem("Create virtual copy");
            copy.setOnAction(e -> {
                PhotoModel c = p.virtualCopy();
                int idx = catalog.photos().indexOf(p) + 1;
                undo.run(new SimpleAction(() -> catalog.remove(c), () -> catalog.add(idx, c)));
            });
            MenuItem remove = new MenuItem("Remove from project");
            remove.setOnAction(e -> {
                int idx = catalog.photos().indexOf(p);
                undo.run(new SimpleAction(() -> catalog.add(idx, p), () -> catalog.remove(p)));
            });
            menu.getItems().addAll(copy, remove);
            cell.setOnContextMenuRequested(e -> {
                catalog.activeProperty().set(p);
                menu.show(cell, e.getScreenX(), e.getScreenY());
            });
            row.getChildren().add(cell);
        }
        scrollToActive();
    }

    private void scrollToActive() {
        PhotoModel a = catalog.activeProperty().get();
        int idx = catalog.photos().indexOf(a);
        int n = catalog.photos().size();
        if (idx >= 0 && n > 1) {
            javafx.application.Platform.runLater(() -> setHvalue((double) idx / (n - 1)));
        }
    }
}
