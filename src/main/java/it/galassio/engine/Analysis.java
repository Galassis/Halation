package it.galassio.engine;

/** Measurements of a rendered (display-encoded) image: histogram, waveform and vectorscope. */
public final class Analysis {
    public static final int WF_W = 256;
    public static final int WF_H = 256;

    public static final class Result {
        public final int[] r = new int[256];
        public final int[] g = new int[256];
        public final int[] b = new int[256];
        public final int[] luma = new int[256];
        /** Waveform: [channel 0=luma,1=r,2=g,3=b][row * WF_W + col], row 0 = top (value 255). */
        public final int[][] waveform = new int[4][WF_W * WF_H];
        /** Vectorscope density, 256x256, centred on neutral; x = Cb, y = Cr (top = +Cr). */
        public final int[] vector = new int[256 * 256];
        public long pixels;
        public double shadowClipPct;
        public double highlightClipPct;
    }

    private Analysis() {
    }

    public static Result analyze(FloatImage img) {
        Result res = new Result();
        int w = img.w;
        int h = img.h;
        // subsample large images for speed (analysis of ~1MP is plenty)
        int step = Math.max(1, (int) Math.sqrt((double) w * h / 1_000_000.0));
        long shadow = 0;
        long high = 0;
        for (int y = 0; y < h; y += step) {
            for (int x = 0; x < w; x += step) {
                int i = (y * w + x) * 3;
                float r = img.d[i];
                float g = img.d[i + 1];
                float b = img.d[i + 2];
                int ri = bin(r);
                int gi = bin(g);
                int bi = bin(b);
                float l = ColorSpaces.luma(r, g, b);
                int li = bin(l);
                res.r[ri]++;
                res.g[gi]++;
                res.b[bi]++;
                res.luma[li]++;
                res.pixels++;
                if (ri == 0 || gi == 0 || bi == 0) {
                    shadow++;
                }
                if (ri == 255 || gi == 255 || bi == 255) {
                    high++;
                }
                int col = Math.min(WF_W - 1, x * WF_W / w);
                res.waveform[0][(255 - li) * WF_W + col]++;
                res.waveform[1][(255 - ri) * WF_W + col]++;
                res.waveform[2][(255 - gi) * WF_W + col]++;
                res.waveform[3][(255 - bi) * WF_W + col]++;
                float cb = -0.168736f * r - 0.331264f * g + 0.5f * b;
                float cr = 0.5f * r - 0.418688f * g - 0.081312f * b;
                int vx = Math.max(0, Math.min(255, Math.round(128 + cb * 255f)));
                int vy = Math.max(0, Math.min(255, Math.round(128 - cr * 255f)));
                res.vector[vy * 256 + vx]++;
            }
        }
        if (res.pixels > 0) {
            res.shadowClipPct = 100.0 * shadow / res.pixels;
            res.highlightClipPct = 100.0 * high / res.pixels;
        }
        return res;
    }

    private static int bin(float v) {
        int i = Math.round(v * 255f);
        return i < 0 ? 0 : Math.min(i, 255);
    }
}
