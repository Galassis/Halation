package it.galassio.ui.develop;

import it.galassio.Theme;
import it.galassio.model.CatalogModel;
import it.galassio.model.PhotoModel;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Thumbnail cell used by the filmstrip and the library grid. */
public final class PhotoCell extends VBox {
    private static final String[] LABEL_COLORS = {"", "#e5484d", "#e5d12e", "#46c280", "#4a88dd", "#9b6bdd"};
    private static final java.util.Set<PhotoModel> TRACKED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    public PhotoCell(PhotoModel photo, CatalogModel catalog, int size, boolean showName) {
        synchronized (TRACKED) {
            if (TRACKED.add(photo)) {
                Thumbnailer.track(photo);
            }
        }
        setSpacing(3);
        setAlignment(Pos.TOP_CENTER);
        ImageView iv = new ImageView();
        iv.setPreserveRatio(true);
        iv.setFitWidth(size);
        iv.setFitHeight(size * 0.72);
        iv.imageProperty().bind(photo.thumbnailProperty());
        StackPane frame = new StackPane(iv);
        frame.setMinSize(size, size * 0.72);
        frame.setPrefSize(size, size * 0.72);
        frame.setMaxSize(size, size * 0.72);
        frame.setStyle("-fx-background-color: rgb(20,20,22);");
        Label flag = new Label();
        flag.setStyle("-fx-font-size: 13px; -fx-text-fill: white; -fx-effect: dropshadow(gaussian, black, 3, 0.6, 0, 0);");
        flag.textProperty().bind(Bindings.createStringBinding(() -> switch (photo.flagProperty().get()) {
            case 1 -> "⚑";
            case -1 -> "✖";
            default -> "";
        }, photo.flagProperty()));
        StackPane.setAlignment(flag, Pos.TOP_LEFT);
        StackPane.setMargin(flag, new javafx.geometry.Insets(3, 0, 0, 5));
        Label loading = new Label("...");
        loading.setStyle("-fx-text-fill: #777;");
        loading.visibleProperty().bind(photo.thumbnailProperty().isNull());
        frame.getChildren().addAll(loading, flag);

        Label stars = new Label();
        stars.setStyle("-fx-font-size: 10px; -fx-text-fill: #f2c94c;");
        stars.textProperty().bind(Bindings.createStringBinding(() -> {
            int r = photo.ratingProperty().get();
            return "★".repeat(r) + "☆".repeat(5 - r);
        }, photo.ratingProperty()));
        Region bar = new Region();
        bar.setPrefHeight(3);
        bar.setMinHeight(3);
        bar.setMaxWidth(size);
        bar.styleProperty().bind(Bindings.createStringBinding(() -> {
            int idx = java.util.Arrays.asList("", "red", "yellow", "green", "blue", "purple").indexOf(photo.labelProperty().get());
            return "-fx-background-color: " + (idx <= 0 ? "transparent" : LABEL_COLORS[Math.min(idx, 5)]) + ";";
        }, photo.labelProperty()));
        HBox meta = new HBox(6, stars);
        meta.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(frame, bar, meta);
        if (showName) {
            Label n = new Label();
            n.textProperty().bind(photo.nameProperty());
            n.setMaxWidth(size);
            n.setStyle("-fx-font-size: 10px; -fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";");
            getChildren().add(n);
        }
        opacityProperty().bind(Bindings.createDoubleBinding(() -> photo.flagProperty().get() < 0 ? 0.45 : 1.0, photo.flagProperty()));
        setPrefWidth(size + 8);
        updateSelection(catalog.activeProperty().get() == photo);
        catalog.activeProperty().addListener((o, a, b) -> updateSelection(b == photo));
    }

    private void updateSelection(boolean sel) {
        setStyle("-fx-padding: 4; -fx-border-width: 2; -fx-border-color: " + (sel ? Theme.rgb(Theme.ACCENT) : "transparent")
                + "; -fx-background-color: " + (sel ? "rgba(74,136,221,0.14)" : "transparent") + "; -fx-cursor: hand;");
    }
}
