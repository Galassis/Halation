package it.galassio.ui;

import it.galassio.Theme;
import it.galassio.model.LayerModel;
import it.galassio.model.ProjectModel;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

public final class ViewerPane extends StackPane {
    private final ProjectModel project;
    private final Label empty = new Label("Drop images here or Import an image");

    public ViewerPane(ProjectModel project) {
        this.project = project;
        setMinSize(0, 0);
        setPadding(new Insets(30));
        setStyle("-fx-background-color: rgb(8,8,9);");
        empty.setStyle("-fx-font-family: '" + Theme.FONT + "';"
                + "-fx-font-size: 16px;"
                + "-fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";"
                + "-fx-border-color: " + Theme.rgba(Theme.TEXT_MUTED, 0.35) + ";"
                + "-fx-border-style: segments(10, 8);"
                + "-fx-border-radius: 8;"
                + "-fx-padding: 56 86 56 86;");
        StackPane.setAlignment(empty, Pos.CENTER);
        project.layers().addListener((ListChangeListener<LayerModel>) change -> rebuild());
        rebuild();
    }

    private void rebuild() {
        getChildren().clear();
        for (LayerModel layer : project.layers()) {
            LayerNode node = new LayerNode(layer);
            node.prefWidthProperty().bind(widthProperty().subtract(60));
            node.prefHeightProperty().bind(heightProperty().subtract(60));
            node.setOnMouseClicked(event -> project.activeLayerProperty().set(layer));
            getChildren().add(node);
        }
        if (project.layers().isEmpty()) {
            getChildren().add(empty);
        }
    }
}
