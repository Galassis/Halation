package it.galassio.engine;

/** Builds lookup tables from user curve control points using monotone cubic (Fritsch-Carlson) interpolation. */
public final class ToneCurves {
    public static final int SIZE = 4096;

    private ToneCurves() {
    }

    /** Evaluates the curve at SIZE+1 evenly spaced inputs in [0,1]. */
    public static float[] build(double[] pts) {
        float[] lut = new float[SIZE + 1];
        if (Settings.isIdentityCurve(pts)) {
            for (int i = 0; i <= SIZE; i++) {
                lut[i] = i / (float) SIZE;
            }
            return lut;
        }
        int n = pts.length / 2;
        double[] x = new double[n];
        double[] y = new double[n];
        // sort points by x
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        java.util.Arrays.sort(order, (a, b) -> Double.compare(pts[a * 2], pts[b * 2]));
        for (int i = 0; i < n; i++) {
            x[i] = pts[order[i] * 2];
            y[i] = pts[order[i] * 2 + 1];
        }
        double[] m = new double[n];
        double[] d = new double[n - 1];
        for (int i = 0; i < n - 1; i++) {
            double dx = Math.max(1e-6, x[i + 1] - x[i]);
            d[i] = (y[i + 1] - y[i]) / dx;
        }
        m[0] = d[0];
        m[n - 1] = d[n - 2];
        for (int i = 1; i < n - 1; i++) {
            m[i] = d[i - 1] * d[i] <= 0 ? 0 : (d[i - 1] + d[i]) / 2;
        }
        for (int i = 0; i < n - 1; i++) {
            if (Math.abs(d[i]) < 1e-12) {
                m[i] = 0;
                m[i + 1] = 0;
            } else {
                double a = m[i] / d[i];
                double b = m[i + 1] / d[i];
                double s = a * a + b * b;
                if (s > 9) {
                    double t = 3 / Math.sqrt(s);
                    m[i] = t * a * d[i];
                    m[i + 1] = t * b * d[i];
                }
            }
        }
        int seg = 0;
        for (int i = 0; i <= SIZE; i++) {
            double xi = i / (double) SIZE;
            double yi;
            if (xi <= x[0]) {
                yi = y[0];
            } else if (xi >= x[n - 1]) {
                yi = y[n - 1];
            } else {
                while (seg < n - 2 && xi > x[seg + 1]) {
                    seg++;
                }
                double h = Math.max(1e-6, x[seg + 1] - x[seg]);
                double t = (xi - x[seg]) / h;
                double t2 = t * t;
                double t3 = t2 * t;
                yi = (2 * t3 - 3 * t2 + 1) * y[seg] + (t3 - 2 * t2 + t) * h * m[seg]
                        + (-2 * t3 + 3 * t2) * y[seg + 1] + (t3 - t2) * h * m[seg + 1];
            }
            lut[i] = (float) Math.max(0, Math.min(1, yi));
        }
        return lut;
    }
}
