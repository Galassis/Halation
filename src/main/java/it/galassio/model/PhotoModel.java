package it.galassio.model;

import it.galassio.engine.Settings;
import it.galassio.engine.SourceImage;
import java.nio.file.Path;
import javafx.application.Platform;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.image.Image;

/** One photo in the catalog: source pixels, non-destructive edits, rating/flag/label and snapshots. */
public final class PhotoModel {
    public record Snapshot(String name, Settings settings) {
        @Override
        public String toString() {
            return name;
        }
    }

    private static final java.util.concurrent.ExecutorService LOADER =
            java.util.concurrent.Executors.newFixedThreadPool(2, r -> {
                Thread t = new Thread(r, "halation-loader");
                t.setDaemon(true);
                return t;
            });

    private final StringProperty name = new SimpleStringProperty();
    private final Path path;
    private final ObjectProperty<SourceImage> source = new SimpleObjectProperty<>();
    private final StringProperty error = new SimpleStringProperty();
    private final EditModel edit = new EditModel();
    private final IntegerProperty rating = new SimpleIntegerProperty();
    /** -1 rejected, 0 none, 1 picked. */
    private final IntegerProperty flag = new SimpleIntegerProperty();
    private final StringProperty label = new SimpleStringProperty("");
    private final ObjectProperty<Image> thumbnail = new SimpleObjectProperty<>();
    private final ObservableList<Snapshot> snapshots = FXCollections.observableArrayList();
    private boolean loading;

    public PhotoModel(Path path) {
        this.path = path;
        this.name.set(path.getFileName().toString());
    }

    /** Starts decoding on a background thread. */
    public void load() {
        if (source.get() != null || loading) {
            return;
        }
        loading = true;
        LOADER.submit(() -> {
            try {
                SourceImage img = SourceImage.load(path);
                Platform.runLater(() -> source.set(img));
            } catch (Throwable t) {
                Platform.runLater(() -> error.set(t.getMessage() == null ? t.toString() : t.getMessage()));
            }
        });
    }

    public PhotoModel virtualCopy() {
        PhotoModel c = new PhotoModel(path);
        c.name.set(name.get() + " (copy)");
        c.source.set(source.get());
        if (source.get() == null) {
            c.load();
        }
        c.edit.apply(edit.snapshot());
        c.rating.set(rating.get());
        c.flag.set(flag.get());
        c.label.set(label.get());
        return c;
    }

    public StringProperty nameProperty() { return name; }
    public Path path() { return path; }
    public ObjectProperty<SourceImage> sourceProperty() { return source; }
    public StringProperty errorProperty() { return error; }
    public EditModel edit() { return edit; }
    public IntegerProperty ratingProperty() { return rating; }
    public IntegerProperty flagProperty() { return flag; }
    public StringProperty labelProperty() { return label; }
    public ObjectProperty<Image> thumbnailProperty() { return thumbnail; }
    public ObservableList<Snapshot> snapshots() { return snapshots; }

    @Override
    public String toString() {
        return name.get();
    }
}
