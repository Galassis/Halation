package it.galassio.engine;

/** Bakes the colour part of a develop recipe into a standard 3D .cube LUT usable in other grading tools. */
public final class LutExporter {
    private LutExporter() {
    }

    /** Spatial / geometric adjustments cannot be represented in a LUT and are zeroed before sampling. */
    public static CubeLut bake(Settings s, int size, String name) {
        Settings c = s;
        for (String id : new String[] {"texture", "clarity", "dehaze", "sharp_amount", "nr_luma", "nr_color",
            "halation_amount", "grain_amount", "vignette_amount"}) {
            c = c.with(id, 0);
        }
        c = c.with("crop_x", 0).with("crop_y", 0).with("crop_w", 1).with("crop_h", 1).with("straighten", 0)
                .with("rot90", 0).with("flip_h", 0).with("flip_v", 0);
        int n = size * size * size;
        FloatImage grid = new FloatImage(size * size, size);
        int i = 0;
        for (int b = 0; b < size; b++) {
            for (int g = 0; g < size; g++) {
                for (int r = 0; r < size; r++) {
                    // pixel (x = b*size + r, y = g) so the image stays a plain 2D grid; LUT order is r fastest, g, then b
                    grid.d[(g * size * size + b * size + r) * 3] = ColorSpaces.decode(r / (float) (size - 1));
                    grid.d[(g * size * size + b * size + r) * 3 + 1] = ColorSpaces.decode(g / (float) (size - 1));
                    grid.d[(g * size * size + b * size + r) * 3 + 2] = ColorSpaces.decode(b / (float) (size - 1));
                }
            }
        }
        FloatImage out = Pipeline.render(grid, c, 1.0, null);
        float[] data = new float[n * 3];
        for (int b = 0; b < size; b++) {
            for (int g = 0; g < size; g++) {
                for (int r = 0; r < size; r++) {
                    int src = (g * size * size + b * size + r) * 3;
                    int dst = ((b * size + g) * size + r) * 3;
                    data[dst] = out.d[src];
                    data[dst + 1] = out.d[src + 1];
                    data[dst + 2] = out.d[src + 2];
                }
            }
        }
        return new CubeLut(name, size, data, "baked");
    }
}
