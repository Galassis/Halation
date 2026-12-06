package it.galassio.engine;

/** Descriptor of one numeric editing parameter (range, default, UI grouping). */
public record Param(String id, String label, String group, double min, double max, double def, double step, int decimals) {
    public double clamp(double v) {
        return Math.max(min, Math.min(max, v));
    }
}
