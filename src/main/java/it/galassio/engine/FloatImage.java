package it.galassio.engine;

/** Interleaved RGB float image. Meaning of the values (linear or display-encoded) depends on the stage. */
public final class FloatImage {
    public final int w;
    public final int h;
    public final float[] d;

    public FloatImage(int w, int h) {
        this.w = w;
        this.h = h;
        this.d = new float[w * h * 3];
    }

    public FloatImage(int w, int h, float[] d) {
        this.w = w;
        this.h = h;
        this.d = d;
    }

    public FloatImage copy() {
        return new FloatImage(w, h, d.clone());
    }
}
