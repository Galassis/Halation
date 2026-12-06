package it.galassio.engine;

import java.util.Arrays;

/**
 * Immutable-by-convention snapshot of every edit made to a photo. This is the only thing the
 * {@link Pipeline} reads, so it is safe to hand to background render threads.
 */
public final class Settings {
    public static final int CH_MASTER = 0;
    public static final int CH_RED = 1;
    public static final int CH_GREEN = 2;
    public static final int CH_BLUE = 3;

    public final double[] v;
    /** Four curves (master, R, G, B) as flat x0,y0,x1,y1... in 0..1; identity if null/two points. */
    public final double[][] curves;
    public final CubeLut lut;

    public Settings(double[] v, double[][] curves, CubeLut lut) {
        this.v = v;
        this.curves = curves;
        this.lut = lut;
    }

    public static Settings defaults() {
        double[] v = new double[Params.count()];
        for (int i = 0; i < v.length; i++) {
            v[i] = Params.all().get(i).def();
        }
        return new Settings(v, new double[4][], null);
    }

    public double get(String id) {
        return v[Params.index(id)];
    }

    public double get(int index) {
        return v[index];
    }

    public Settings with(String id, double value) {
        double[] nv = v.clone();
        nv[Params.index(id)] = value;
        return new Settings(nv, curves, lut);
    }

    public Settings withLut(CubeLut newLut) {
        return new Settings(v, curves, newLut);
    }

    public Settings withCurve(int channel, double[] pts) {
        double[][] nc = curves.clone();
        nc[channel] = pts;
        return new Settings(v, nc, lut);
    }

    public static boolean isIdentityCurve(double[] pts) {
        if (pts == null || pts.length < 4) {
            return true;
        }
        if (pts.length == 4) {
            return pts[0] == 0 && pts[1] == 0 && pts[2] == 1 && pts[3] == 1;
        }
        for (int i = 0; i < pts.length; i += 2) {
            if (Math.abs(pts[i] - pts[i + 1]) > 1e-6) {
                return false;
            }
        }
        return true;
    }

    public boolean isDefault() {
        Settings d = defaults();
        if (!Arrays.equals(v, d.v) || lut != null) {
            return false;
        }
        for (double[] c : curves) {
            if (!isIdentityCurve(c)) {
                return false;
            }
        }
        return true;
    }

    /** Copy with the geometry (crop/rotate/flip/straighten) reset to defaults. */
    public Settings geometryStripped() {
        double[] nv = v.clone();
        for (Param p : Params.group(Params.G_GEOMETRY)) {
            nv[Params.index(p.id())] = p.def();
        }
        return new Settings(nv, curves, lut);
    }

    /** Same settings but with geometry (crop/rotate/flip) kept from this and everything else default. */
    public Settings geometryOnly() {
        Settings d = defaults();
        double[] nv = d.v.clone();
        for (Param p : Params.group(Params.G_GEOMETRY)) {
            nv[Params.index(p.id())] = get(p.id());
        }
        return new Settings(nv, d.curves, null);
    }
}
