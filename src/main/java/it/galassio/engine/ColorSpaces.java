package it.galassio.engine;

/** sRGB transfer functions (linear light &lt;-&gt; display encoded). */
public final class ColorSpaces {
    private static final int N = 16384;
    private static final float[] ENC = new float[N + 2];
    public static final float[] DEC8 = new float[256];
    private static final float[] DEC16 = new float[65536];

    static {
        for (int i = 0; i <= N + 1; i++) {
            double x = i / (double) N;
            ENC[i] = (float) (x <= 0.0031308 ? 12.92 * x : 1.055 * Math.pow(x, 1 / 2.4) - 0.055);
        }
        for (int i = 0; i < 256; i++) {
            DEC8[i] = decode(i / 255f);
        }
        for (int i = 0; i < 65536; i++) {
            DEC16[i] = decode(i / 65535f);
        }
    }

    private ColorSpaces() {
    }

    public static float encode(float x) {
        if (x <= 0f) {
            return 0f;
        }
        if (x >= 1f) {
            return (float) (1.055 * Math.pow(x, 1 / 2.4) - 0.055);
        }
        float f = x * N;
        int i = (int) f;
        float t = f - i;
        return ENC[i] + (ENC[i + 1] - ENC[i]) * t;
    }

    public static float decode(float v) {
        if (v <= 0f) {
            return 0f;
        }
        if (v <= 0.04045f) {
            return v / 12.92f;
        }
        return (float) Math.pow((v + 0.055) / 1.055, 2.4);
    }

    public static float decode16(int v) {
        return DEC16[v & 0xFFFF];
    }

    public static float luma(float r, float g, float b) {
        return 0.2126f * r + 0.7152f * g + 0.0722f * b;
    }
}
