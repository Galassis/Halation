package it.galassio.model;

import java.nio.file.Path;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/** The open project: an ordered collection of photos. */
public final class CatalogModel {
    private final StringProperty name = new SimpleStringProperty("Untitled Project");
    private final ObjectProperty<Path> projectPath = new SimpleObjectProperty<>();
    private final ObservableList<PhotoModel> photos = FXCollections.observableArrayList();
    private final ObjectProperty<PhotoModel> active = new SimpleObjectProperty<>();

    public StringProperty nameProperty() { return name; }
    public ObjectProperty<Path> projectPathProperty() { return projectPath; }
    public ObservableList<PhotoModel> photos() { return photos; }
    public ObjectProperty<PhotoModel> activeProperty() { return active; }

    public void add(PhotoModel p) {
        photos.add(p);
        p.load();
        active.set(p);
    }

    public void add(int index, PhotoModel p) {
        photos.add(Math.min(index, photos.size()), p);
        p.load();
        active.set(p);
    }

    public void remove(PhotoModel p) {
        int i = photos.indexOf(p);
        photos.remove(p);
        if (photos.isEmpty()) {
            active.set(null);
        } else if (active.get() == p || active.get() == null) {
            active.set(photos.get(Math.max(0, Math.min(i, photos.size() - 1))));
        }
    }

    public void clear() {
        photos.clear();
        active.set(null);
    }
}
