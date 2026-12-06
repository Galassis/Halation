package it.galassio.model;

import it.galassio.engine.CubeLut;
import it.galassio.engine.Param;
import it.galassio.engine.Params;
import it.galassio.engine.Settings;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.LongProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleObjectProperty;

/** Observable edit state of one photo; {@link #snapshot()} produces the immutable data the renderer uses. */
public final class EditModel {
    private final DoubleProperty[] props = new DoubleProperty[Params.count()];
    private final java.util.List<ObjectProperty<double[]>> curves = new java.util.ArrayList<>();
    private final ObjectProperty<CubeLut> lut = new SimpleObjectProperty<>();
    private final LongProperty revision = new SimpleLongProperty();
    private boolean batching;

    public EditModel() {
        for (int i = 0; i < props.length; i++) {
            props[i] = new SimpleDoubleProperty(Params.all().get(i).def());
            props[i].addListener((o, a, b) -> bump());
        }
        for (int i = 0; i < 4; i++) {
            ObjectProperty<double[]> c = new SimpleObjectProperty<>();
            c.addListener((o, a, b) -> bump());
            curves.add(c);
        }
        lut.addListener((o, a, b) -> bump());
    }

    private void bump() {
        if (!batching) {
            revision.set(revision.get() + 1);
        }
    }

    public DoubleProperty prop(String id) {
        return props[Params.index(id)];
    }

    public double get(String id) {
        return prop(id).get();
    }

    public ObjectProperty<double[]> curve(int channel) {
        return curves.get(channel);
    }

    public ObjectProperty<CubeLut> lutProperty() {
        return lut;
    }

    public LongProperty revisionProperty() {
        return revision;
    }

    public Settings snapshot() {
        double[] v = new double[props.length];
        for (int i = 0; i < v.length; i++) {
            v[i] = props[i].get();
        }
        double[][] c = new double[4][];
        for (int i = 0; i < 4; i++) {
            c[i] = curves.get(i).get();
        }
        return new Settings(v, c, lut.get());
    }

    public void apply(Settings s) {
        batching = true;
        try {
            for (int i = 0; i < props.length; i++) {
                props[i].set(s.v[i]);
            }
            for (int i = 0; i < 4; i++) {
                curves.get(i).set(s.curves[i]);
            }
            lut.set(s.lut);
        } finally {
            batching = false;
        }
        bump();
    }

    /** Applies only the parameters of the given groups plus (optionally) curves/LUT, leaving the rest. */
    public void applyPartial(Settings s, java.util.Set<String> groups, boolean withCurves, boolean withLut) {
        batching = true;
        try {
            for (Param p : Params.all()) {
                if (groups.contains(p.group())) {
                    prop(p.id()).set(s.get(p.id()));
                }
            }
            if (withCurves) {
                for (int i = 0; i < 4; i++) {
                    curves.get(i).set(s.curves[i]);
                }
            }
            if (withLut) {
                lut.set(s.lut);
            }
        } finally {
            batching = false;
        }
        bump();
    }

    public void resetGroup(String group) {
        batching = true;
        try {
            for (Param p : Params.group(group)) {
                prop(p.id()).set(p.def());
            }
        } finally {
            batching = false;
        }
        bump();
    }

    public void resetAll() {
        apply(Settings.defaults());
    }
}
