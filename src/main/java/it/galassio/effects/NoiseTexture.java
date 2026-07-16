package it.galassio.effects;

import java.util.Random;
import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

public final class NoiseTexture {
    private static Image texture;

    private NoiseTexture() {
    }

    public static Image image() {
        if (texture != null) {
            return texture;
        }
        int size = 512;
        WritableImage image = new WritableImage(size, size);
        PixelWriter writer = image.getPixelWriter();
        Random random = new Random(1607);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double value = 0.36 + random.nextDouble() * 0.42;
                writer.setColor(x, y, new Color(value, value, value, 1.0));
            }
        }
        texture = image;
        return texture;
    }
}
