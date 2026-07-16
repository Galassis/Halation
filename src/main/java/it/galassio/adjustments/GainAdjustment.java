package it.galassio.adjustments;

public final class GainAdjustment extends Adjustment {
    public static final String ID = "gain";

    public GainAdjustment() {
        super(ID, "Gain / Noise", 0);
    }
}
