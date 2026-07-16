package it.galassio.model;

import it.galassio.adjustments.Adjustment;
import it.galassio.adjustments.AdjustmentRegistry;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.image.Image;

public final class LayerModel {
    private final StringProperty name = new SimpleStringProperty();
    private final ObjectProperty<Path> sourcePath = new SimpleObjectProperty<>();
    private final ObjectProperty<Image> image = new SimpleObjectProperty<>();
    private final IntegerProperty opacityPercent = new SimpleIntegerProperty(100);
    private final Map<String, IntegerProperty> adjustments = new LinkedHashMap<>();
    private CurveModel curve = new CurveModel();

    public LayerModel(String name, Path sourcePath, Image image) {
        this.name.set(name);
        this.sourcePath.set(sourcePath);
        this.image.set(image);
        for (Adjustment adjustment : AdjustmentRegistry.all()) {
            adjustments.put(adjustment.id(), new SimpleIntegerProperty(adjustment.defaultValue()));
        }
    }

    public static LayerModel fromPath(Path path) {
        Image image = new Image(path.toUri().toString());
        return new LayerModel(path.getFileName().toString(), path, image);
    }

    public LayerModel duplicate() {
        LayerModel copy = new LayerModel(name.get() + " copy", sourcePath.get(), image.get());
        copy.opacityPercent.set(opacityPercent.get());
        for (Map.Entry<String, IntegerProperty> entry : adjustments.entrySet()) {
            copy.adjustment(entry.getKey()).set(entry.getValue().get());
        }
        copy.curve = curve.copy();
        return copy;
    }

    public StringProperty nameProperty() {
        return name;
    }

    public ObjectProperty<Path> sourcePathProperty() {
        return sourcePath;
    }

    public ObjectProperty<Image> imageProperty() {
        return image;
    }

    public IntegerProperty opacityPercentProperty() {
        return opacityPercent;
    }

    public IntegerProperty adjustment(String id) {
        IntegerProperty property = adjustments.get(id);
        if (property == null) {
            throw new IllegalArgumentException("Unknown adjustment: " + id);
        }
        return property;
    }

    public int adjustmentValue(String id) {
        return adjustment(id).get();
    }

    public Map<String, IntegerProperty> adjustments() {
        return adjustments;
    }

    public CurveModel curve() {
        return curve;
    }
}
