package it.galassio.engine;

import java.util.stream.IntStream;

/** Separable, parallel approximate Gaussian blur (3 box passes) for 1 or 3 channel float buffers. */
public final class Blur {
    private Blur() {
    }

    public static float[] gaussian(float[] src, int w, int h, int ch, double sigma) {
        if (sigma < 0.35) {
            return src.clone();
        }
        int[] radii = boxRadii(sigma, 3);
        float[] a = src.clone();
        float[] b = new float[src.length];
        for (int r : radii) {
            if (r < 1) {
                continue;
            }
            boxH(a, b, w, h, ch, r);
            boxV(b, a, w, h, ch, r);
        }
        return a;
    }

    private static int[] boxRadii(double sigma, int n) {
        double wIdeal = Math.sqrt(12.0 * sigma * sigma / n + 1);
        int wl = (int) Math.floor(wIdeal);
        if (wl % 2 == 0) {
            wl--;
        }
        int wu = wl + 2;
        double mIdeal = (12.0 * sigma * sigma - n * wl * wl - 4.0 * n * wl - 3.0 * n) / (-4.0 * wl - 4.0);
        int m = (int) Math.round(mIdeal);
        int[] r = new int[n];
        for (int i = 0; i < n; i++) {
            r[i] = ((i < m ? wl : wu) - 1) / 2;
        }
        return r;
    }

    private static void boxH(float[] in, float[] out, int w, int h, int ch, int r) {
        final float inv = 1f / (2 * r + 1);
        IntStream.range(0, h).parallel().forEach(y -> {
            for (int c = 0; c < ch; c++) {
                int base = y * w * ch + c;
                double acc = 0;
                for (int i = -r; i <= r; i++) {
                    acc += in[base + clamp(i, w - 1) * ch];
                }
                for (int x = 0; x < w; x++) {
                    out[base + x * ch] = (float) (acc * inv);
                    acc += in[base + clamp(x + r + 1, w - 1) * ch] - in[base + clamp(x - r, w - 1) * ch];
                }
            }
        });
    }

    private static void boxV(float[] in, float[] out, int w, int h, int ch, int r) {
        final float inv = 1f / (2 * r + 1);
        final int stride = w * ch;
        IntStream.range(0, w).parallel().forEach(x -> {
            for (int c = 0; c < ch; c++) {
                int base = x * ch + c;
                double acc = 0;
                for (int i = -r; i <= r; i++) {
                    acc += in[base + clamp(i, h - 1) * stride];
                }
                for (int y = 0; y < h; y++) {
                    out[base + y * stride] = (float) (acc * inv);
                    acc += in[base + clamp(y + r + 1, h - 1) * stride] - in[base + clamp(y - r, h - 1) * stride];
                }
            }
        });
    }

    private static int clamp(int i, int max) {
        return i < 0 ? 0 : Math.min(i, max);
    }
}
