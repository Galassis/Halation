package it.galassio.engine;

/** Histogram-driven automatic tone: derives exposure, contrast, tone-range sliders and mild vibrance. */
public final class AutoTone {
    private AutoTone() {
    }

    /** @param linear a (proxy) linear-light image; @param base current settings (non tone parameters are kept). */
    public static Settings compute(FloatImage linear, Settings base) {
        Settings s = base.with("exposure", 0).with("contrast", 0).with("highlights", 0).with("shadows", 0)
                .with("whites", 0).with("blacks", 0);
        double[] p = percentiles(Pipeline.render(linear, s, 1.0, null));
        double ev = 0;
        if (p[2] > 0.001) {
            double target = ColorSpaces.decode(0.46f);
            double now = ColorSpaces.decode((float) p[2]);
            ev = Math.max(-2.5, Math.min(2.5, Math.log(target / Math.max(now, 1e-4)) / Math.log(2) * 0.85));
        }
        s = s.with("exposure", Math.round(ev * 100) / 100.0);
        p = percentiles(Pipeline.render(linear, s, 1.0, null));
        double blacks = p[0] > 0.04 ? -Math.min(100, (p[0] - 0.02) * 400) : 0;
        double whites = Math.max(-100, Math.min(100, (0.97 - p[4]) * 300));
        double shadows = p[1] < 0.14 ? Math.min(70, (0.14 - p[1]) * 450) : 0;
        double highlights = p[3] > 0.84 ? -Math.min(80, (p[3] - 0.84) * 520) : 0;
        double contrast = Math.max(-30, Math.min(30, (0.55 - (p[3] - p[1])) * 90));
        return s.with("blacks", Math.round(blacks)).with("whites", Math.round(whites))
                .with("shadows", Math.round(shadows)).with("highlights", Math.round(highlights))
                .with("contrast", Math.round(contrast)).with("vibrance", Math.max(base.get("vibrance"), 12));
    }

    /** Returns luma percentiles: 0.5%, 10%, 50%, 90%, 99.5% of the display-referred render. */
    private static double[] percentiles(FloatImage img) {
        int[] hist = new int[1024];
        long n = 0;
        int step = Math.max(1, (int) Math.sqrt((double) img.w * img.h / 500_000.0));
        for (int y = 0; y < img.h; y += step) {
            for (int x = 0; x < img.w; x += step) {
                int i = (y * img.w + x) * 3;
                float l = ColorSpaces.luma(img.d[i], img.d[i + 1], img.d[i + 2]);
                hist[Math.max(0, Math.min(1023, (int) (l * 1023)))]++;
                n++;
            }
        }
        double[] q = {0.005, 0.10, 0.50, 0.90, 0.995};
        double[] out = new double[5];
        long acc = 0;
        int k = 0;
        for (int b = 0; b < 1024 && k < 5; b++) {
            acc += hist[b];
            while (k < 5 && acc >= q[k] * n) {
                out[k++] = b / 1023.0;
            }
        }
        while (k < 5) {
            out[k++] = 1;
        }
        return out;
    }
}
