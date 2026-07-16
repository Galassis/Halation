package it.galassio.ui;

import it.galassio.Theme;
import it.galassio.model.LayerModel;
import it.galassio.model.ProjectModel;
import it.galassio.undo.SimpleAction;
import it.galassio.undo.UndoManager;
import java.util.function.Consumer;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public final class LayerPanel extends VBox {
    private final ProjectModel project;
    private final UndoManager undoManager;
    private final ListView<LayerModel> list;
    private final VBox opacityBox = new VBox();
    private Consumer<LayerModel> renameHandler = layer -> {
    };

    public LayerPanel(ProjectModel project, UndoManager undoManager, Runnable importHandler) {
        this.project = project;
        this.undoManager = undoManager;
        setPrefWidth(276);
        setMinWidth(276);
        setPadding(new Insets(12));
        setSpacing(10);
        setStyle("-fx-background-color: " + Theme.rgb(Theme.PANEL) + ";"
                + "-fx-border-color: transparent " + Theme.rgb(Theme.BORDER) + " transparent transparent;");

        Label title = new Label("Layers");
        title.setStyle(labelStyle(12, Theme.TEXT_PRIMARY, true));
        Button importButton = actionButton("Import Image", importHandler);
        importButton.setMaxWidth(Double.MAX_VALUE);

        list = new ListView<>(project.layers());
        list.setStyle("-fx-control-inner-background: " + Theme.rgb(Theme.PANEL) + ";"
                + "-fx-background-color: " + Theme.rgb(Theme.PANEL) + ";"
                + "-fx-border-color: " + Theme.rgb(Theme.BORDER) + ";");
        list.setCellFactory(view -> new LayerCell());
        list.getSelectionModel().selectedItemProperty().addListener((obs, oldLayer, newLayer) -> {
            if (newLayer != null) {
                project.activeLayerProperty().set(newLayer);
            }
        });
        project.activeLayerProperty().addListener((obs, oldLayer, newLayer) -> {
            if (newLayer != null) {
                list.getSelectionModel().select(newLayer);
            }
            rebuildOpacityControl(newLayer);
        });
        VBox.setVgrow(list, Priority.ALWAYS);

        HBox actions = new HBox(6,
                actionButton("Rename", () -> withLayer(renameHandler)),
                actionButton("Duplicate", this::duplicateActive),
                actionButton("Remove", this::removeActive));
        actions.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(title, importButton, list, opacityBox, actions);
        rebuildOpacityControl(project.activeLayerProperty().get());
    }

    public void setRenameHandler(Consumer<LayerModel> renameHandler) {
        this.renameHandler = renameHandler == null ? layer -> {
        } : renameHandler;
    }

    private void rebuildOpacityControl(LayerModel layer) {
        opacityBox.getChildren().clear();
        if (layer == null) {
            return;
        }
        opacityBox.getChildren().add(new NumberSliderControl("Opacity", layer.opacityPercentProperty(), 100, undoManager));
    }

    private void duplicateActive() {
        LayerModel active = project.activeLayerProperty().get();
        if (active == null) {
            return;
        }
        LayerModel duplicate = active.duplicate();
        int index = project.layers().indexOf(active) + 1;
        undoManager.run(new SimpleAction(
                () -> project.removeLayer(duplicate),
                () -> project.addLayer(index, duplicate)));
    }

    private void removeActive() {
        LayerModel active = project.activeLayerProperty().get();
        if (active == null) {
            return;
        }
        int index = project.layers().indexOf(active);
        undoManager.run(new SimpleAction(
                () -> project.addLayer(Math.max(0, Math.min(index, project.layers().size())), active),
                () -> project.removeLayer(active)));
    }

    private void withLayer(Consumer<LayerModel> handler) {
        LayerModel active = project.activeLayerProperty().get();
        if (active != null) {
            handler.accept(active);
        }
    }

    private Button actionButton(String text, Runnable action) {
        Button button = new Button(text);
        button.setFocusTraversable(false);
        button.setStyle("-fx-background-color: " + Theme.rgb(Theme.PANEL_RAISED) + ";"
                + "-fx-text-fill: " + Theme.rgb(Theme.TEXT_PRIMARY) + ";"
                + "-fx-border-color: " + Theme.rgb(Theme.BORDER) + ";"
                + "-fx-font-family: '" + Theme.FONT + "';"
                + "-fx-font-size: 11px;"
                + "-fx-padding: 6 9 6 9;");
        button.setOnAction(event -> action.run());
        return button;
    }

    private String labelStyle(int size, javafx.scene.paint.Color color, boolean bold) {
        return "-fx-font-family: '" + Theme.FONT + "';"
                + "-fx-font-size: " + size + "px;"
                + "-fx-font-weight: " + (bold ? "700" : "400") + ";"
                + "-fx-text-fill: " + Theme.rgb(color) + ";";
    }

    private final class LayerCell extends ListCell<LayerModel> {
        private final ChangeListener<String> nameListener = (obs, oldValue, newValue) -> updateTextOnly();

        @Override
        protected void updateItem(LayerModel layer, boolean empty) {
            super.updateItem(layer, empty);
            if (empty || layer == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            layer.nameProperty().removeListener(nameListener);
            layer.nameProperty().addListener(nameListener);
            ImageView thumb = new ImageView(layer.imageProperty().get());
            thumb.setFitWidth(46);
            thumb.setFitHeight(32);
            thumb.setPreserveRatio(true);
            Label name = new Label(layer.nameProperty().get());
            name.setStyle(labelStyle(11, Theme.TEXT_PRIMARY, false));
            HBox row = new HBox(9, thumb, name);
            row.setAlignment(Pos.CENTER_LEFT);
            setGraphic(row);
            setText(null);
            setStyle("-fx-background-color: " + (isSelected() ? Theme.rgb(Theme.PANEL_RAISED) : "transparent") + ";");
        }

        private void updateTextOnly() {
            updateItem(getItem(), isEmpty());
        }
    }
}
