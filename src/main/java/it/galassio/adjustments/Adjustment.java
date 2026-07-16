package it.galassio.adjustments;

public abstract class Adjustment {
    private final String id;
    private final String label;
    private final int defaultValue;

    protected Adjustment(String id, String label, int defaultValue) {
        this.id = id;
        this.label = label;
        this.defaultValue = defaultValue;
    }

    public final String id() {
        return id;
    }

    public final String label() {
        return label;
    }

    public final int defaultValue() {
        return defaultValue;
    }

    public final double signed(int value) {
        return (value - 50.0) / 50.0;
    }
}
