package com.tonywww.elder_bosses.client.vfx;

/** Shared corners of the 64-by-8 plasma envelope, independent of the render backend. */
public final class GreatRuneEnergyMesh {
    public static final int SEGMENTS = 64, SIDES = 8, STRIDE = 5;
    public static final int FLOATS = (SEGMENTS + 1) * (SIDES + 1) * STRIDE;
    private static final double[] ANGLE = new double[SEGMENTS + 1];
    private static final double[] COS = new double[SEGMENTS + 1], SIN = new double[SEGMENTS + 1];
    private static final double[] RADIAL = new double[SIDES + 1];
    private static final float[] DEPTH = new float[SIDES + 1], V = new float[SIDES + 1];

    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = i * Math.PI / 32;
            ANGLE[i] = angle; COS[i] = Math.cos(angle); SIN[i] = Math.sin(angle);
        }
        for (int side = 0; side <= SIDES; side++) {
            double tube = side * Math.PI / 4, cos = Math.cos(tube);
            RADIAL[side] = .13 * cos;
            DEPTH[side] = (float) (.075 * Math.sin(tube));
            V[side] = (float) ((cos + 1) * .5);
        }
    }

    private GreatRuneEnergyMesh() {}

    /** Writes xyz/uv once per shared corner; callers reuse their own render-thread scratch buffer. */
    public static void write(double radius, float age, float[] target) {
        for (int i = 0, at = 0; i <= SEGMENTS; i++) {
            double wave = .006 * Math.sin(ANGLE[i] * 5 - age * .04);
            float u = (float) ((ANGLE[i] - age * .018) / (Math.PI * 2));
            for (int side = 0; side <= SIDES; side++) {
                double r = radius + RADIAL[side] + wave;
                target[at++] = (float) (COS[i] * r);
                target[at++] = (float) (SIN[i] * r);
                target[at++] = DEPTH[side];
                target[at++] = u;
                target[at++] = V[side];
            }
        }
    }
}
