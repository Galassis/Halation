package it.galassio.engine;

import java.util.stream.IntStream;

/** Output resizing and output sharpening for export (operates on display-encoded images). */
public final class Resample {
    private Resample() {
    }

    public static FloatImage resize(FloatImage src, int nw, int nh) {
        if (nw == src.w && nh == src.h) {
            return src;
        }
        if (nw < src.w || nh < src.h) {
            return area(src, nw, nh);
        }
        return bilinear(src, nw, nh);
    }

    private static FloatImage area(FloatImage src, int nw, int nh) {
        FloatImage out = new FloatImage(nw, nh);
        final double fx = src.w / (double) nw;
        final double fy = src.h / (double) nh;
        IntStream.range(0, nh).parallel().forEach(y -> {
            double sy0 = y * fy;
            double sy1 = (y + 1) * fy;
            for (int x = 0; x < nw; x++) {
                double sx0 = x * fx;
                double sx1 = (x + 1) * fx;
                double r = 0;
                double g = 0;
                double b = 0;
                double wsum = 0;
                for (int yy = (int) Math.floor(sy0); yy < Math.min(src.h, Math.ceil(sy1)); yy++) {
                    double wy = Math.min(yy + 1, sy1) - Math.max(yy, sy0);
                    for (int xx = (int) Math.floor(sx0); xx < Math.min(src.w, Math.ceil(sx1)); xx++) {
                        double wx = Math.min(xx + 1, sx1) - Math.max(xx, sx0);
                        double w = wx * wy;
                        int i = (yy * src.w + xx) * 3;
                        r += src.d[i] * w;
                        g += src.d[i + 1] * w;
                        b += src.d[i + 2] * w;
                        wsum += w;
                    }
                }
                int o = (y * nw + x) * 3;
                out.d[o] = (float) (r / wsum);
                out.d[o + 1] = (float) (g / wsum);
                out.d[o + 2] = (float) (b / wsum);
            }
        });
        return out;
    }

    private static FloatImage bilinear(FloatImage src, int nw, int nh) {
        FloatImage out = new FloatImage(nw, nh);
        IntStream.range(0, nh).parallel().forEach(y -> {
            double sy = (y + 0.5) * src.h / nh - 0.5;
            int y0 = (int) Math.floor(sy);
            float fy = (float) (sy - y0);
            int ya = Math.max(0, Math.min(src.h - 1, y0));
            int yb = Math.max(0, Math.min(src.h - 1, y0 + 1));
            for (int x = 0; x < nw; x++) {
                double sx = (x + 0.5) * src.w / nw - 0.5;
                int x0 = (int) Math.floor(sx);
                float fx = (float) (sx - x0);
                int xa = Math.max(0, Math.min(src.w - 1, x0));
                int xb = Math.max(0, Math.min(src.w - 1, x0 + 1));
                for (int c = 0; c < 3; c++) {
                    float a = src.d[(ya * src.w + xa) * 3 + c];
                    float b = src.d[(ya * src.w + xb) * 3 + c];
                    float cc = src.d[(yb * src.w + xa) * 3 + c];
                    float d = src.d[(yb * src.w + xb) * 3 + c];
                    float top = a + (b - a) * fx;
                    float bot = cc + (d - cc) * fx;
                    out.d[(y * nw + x) * 3 + c] = top + (bot - top) * fy;
                }
            }
        });
        return out;
    }

    /** Unsharp mask on luma. level: 0 none, 1 low, 2 standard, 3 high. */
    public static void outputSharpen(FloatImage img, int level) {
        if (level <= 0) {
            return;
        }
        float[] luma = new float[img.w * img.h];
        for (int i = 0; i < luma.length; i++) {
            luma[i] = ColorSpaces.luma(img.d[i * 3], img.d[i * 3 + 1], img.d[i * 3 + 2]);
        }
        float[] blur = Blur.gaussian(luma, img.w, img.h, 1, 0.8);
        float amount = new float[] {0, 0.35f, 0.65f, 1.0f}[Math.min(3, level)];
        IntStream.range(0, img.h).parallel().forEach(y -> {
            for (int x = 0; x < img.w; x++) {
                int i = y * img.w + x;
                float add = amount * (luma[i] - blur[i]);
                for (int c = 0; c < 3; c++) {
                    float v = img.d[i * 3 + c] + add;
                    img.d[i * 3 + c] = v < 0 ? 0 : Math.min(v, 1);
                }
            }
        });
    }
}
