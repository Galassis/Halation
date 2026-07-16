package it.galassio.model;

import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;

public final class CurveModel {
    private final IntegerProperty shadows = new SimpleIntegerProperty(50);
    private final IntegerProperty midtones = new SimpleIntegerProperty(50);
    private final IntegerProperty highlights = new SimpleIntegerProperty(50);

    public IntegerProperty shadowsProperty() {
        return shadows;
    }

    public IntegerProperty midtonesProperty() {
        return midtones;
    }

    public IntegerProperty highlightsProperty() {
        return highlights;
    }

    public void reset() {
        shadows.set(50);
        midtones.set(50);
        highlights.set(50);
    }

    public CurveModel copy() {
        CurveModel copy = new CurveModel();
        copy.shadows.set(shadows.get());
        copy.midtones.set(midtones.get());
        copy.highlights.set(highlights.get());
        return copy;
    }
}
