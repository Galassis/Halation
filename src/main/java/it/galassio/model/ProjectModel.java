package it.galassio.model;

import java.nio.file.Path;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public final class ProjectModel {
    private final StringProperty name = new SimpleStringProperty("Untitled Project");
    private final ObjectProperty<Path> projectPath = new SimpleObjectProperty<>();
    private final ObservableList<LayerModel> layers = FXCollections.observableArrayList();
    private final ObjectProperty<LayerModel> activeLayer = new SimpleObjectProperty<>();

    public StringProperty nameProperty() {
        return name;
    }

    public ObjectProperty<Path> projectPathProperty() {
        return projectPath;
    }

    public ObservableList<LayerModel> layers() {
        return layers;
    }

    public ObjectProperty<LayerModel> activeLayerProperty() {
        return activeLayer;
    }

    public void addLayer(LayerModel layer) {
        layers.add(layer);
        activeLayer.set(layer);
    }

    public void addLayer(int index, LayerModel layer) {
        layers.add(index, layer);
        activeLayer.set(layer);
    }

    public void removeLayer(LayerModel layer) {
        int index = layers.indexOf(layer);
        layers.remove(layer);
        if (layers.isEmpty()) {
            activeLayer.set(null);
            return;
        }
        activeLayer.set(layers.get(Math.max(0, Math.min(index, layers.size() - 1))));
    }

    public void clear() {
        layers.clear();
        activeLayer.set(null);
    }
}
