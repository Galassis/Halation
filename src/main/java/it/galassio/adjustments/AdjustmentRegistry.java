package it.galassio.adjustments;

import java.util.List;

public final class AdjustmentRegistry {
    private static final List<Adjustment> ALL = List.of(
            new HueAdjustment(),
            new GainAdjustment(),
            new BrightnessAdjustment(),
            new ContrastAdjustment(),
            new SaturationAdjustment(),
            new VibranceAdjustment(),
            new ShadowsAdjustment());

    private AdjustmentRegistry() {
    }

    public static List<Adjustment> all() {
        return ALL;
    }

    public static Adjustment byId(String id) {
        return ALL.stream()
                .filter(adjustment -> adjustment.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown adjustment: " + id));
    }
}
