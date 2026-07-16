package it.galassio.ui;

import it.galassio.adjustments.AdjustmentRegistry;
import it.galassio.adjustments.GainAdjustment;
import it.galassio.effects.EffectFactory;
import it.galassio.effects.NoiseTexture;
import it.galassio.model.LayerModel;
import javafx.beans.value.ChangeListener;
import javafx.scene.effect.BlendMode;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

public final class LayerNode extends StackPane {
    private final LayerModel layer;
    private final ImageView image = new ImageView();
    private final ImageView noise = new ImageView(NoiseTexture.image());
    private final ChangeListener<Number> refreshListener = (obs, oldValue, newValue) -> refresh();

    public LayerNode(LayerModel layer) {
        this.layer = layer;
        setMinSize(0, 0);
        image.setPreserveRatio(true);
        image.imageProperty().bind(layer.imageProperty());
        image.fitWidthProperty().bind(widthProperty());
        image.fitHeightProperty().bind(heightProperty());
        noise.fitWidthProperty().bind(widthProperty());
        noise.fitHeightProperty().bind(heightProperty());
        noise.setBlendMode(BlendMode.SOFT_LIGHT);
        getChildren().addAll(image, noise);
        opacityProperty().bind(layer.opacityPercentProperty().divide(100.0));
        AdjustmentRegistry.all().forEach(adjustment -> layer.adjustment(adjustment.id()).addListener(refreshListener));
        layer.curve().shadowsProperty().addListener(refreshListener);
        layer.curve().midtonesProperty().addListener(refreshListener);
        layer.curve().highlightsProperty().addListener(refreshListener);
        refresh();
    }

    private void refresh() {
        image.setEffect(EffectFactory.colorAdjust(layer));
        noise.setOpacity(layer.adjustmentValue(GainAdjustment.ID) / 100.0 * 0.34);
    }
}
