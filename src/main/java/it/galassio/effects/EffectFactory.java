package it.galassio.effects;

import it.galassio.adjustments.BrightnessAdjustment;
import it.galassio.adjustments.ContrastAdjustment;
import it.galassio.adjustments.HueAdjustment;
import it.galassio.adjustments.SaturationAdjustment;
import it.galassio.adjustments.ShadowsAdjustment;
import it.galassio.adjustments.VibranceAdjustment;
import it.galassio.model.CurveModel;
import it.galassio.model.LayerModel;
import javafx.scene.effect.ColorAdjust;

public final class EffectFactory {
    private EffectFactory() {
    }

    public static ColorAdjust colorAdjust(LayerModel layer) {
        CurveModel curve = layer.curve();
        double hue = signed(layer, HueAdjustment.ID);
        double brightness = signed(layer, BrightnessAdjustment.ID) * 0.52
                + signed(layer, ShadowsAdjustment.ID) * 0.20
                + ((curve.midtonesProperty().get() - 50.0) / 50.0) * 0.10;
        double contrast = signed(layer, ContrastAdjustment.ID) * 0.88
                + ((curve.highlightsProperty().get() - curve.shadowsProperty().get()) / 100.0) * 0.24;
        double saturation = signed(layer, SaturationAdjustment.ID) * 0.90
                + signed(layer, VibranceAdjustment.ID) * 0.42;
        ColorAdjust effect = new ColorAdjust();
        effect.setHue(clamp(hue));
        effect.setBrightness(clamp(brightness));
        effect.setContrast(clamp(contrast));
        effect.setSaturation(clamp(saturation));
        return effect;
    }

    private static double signed(LayerModel layer, String id) {
        return (layer.adjustmentValue(id) - 50.0) / 50.0;
    }

    private static double clamp(double value) {
        return Math.max(-1.0, Math.min(1.0, value));
    }
}
