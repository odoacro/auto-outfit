package app.autooutfit;

/** Contraste entre colores medido en CIELAB, el espacio de color que aproxima la percepción humana. */
public final class Colors {
    private Colors() {}

    /** Devuelve {L, a, b}. L va de 0 (negro) a 100 (blanco). */
    public static double[] lab(int rgb) {
        double r = lin(((rgb >> 16) & 0xFF) / 255.0);
        double g = lin(((rgb >> 8) & 0xFF) / 255.0);
        double b = lin((rgb & 0xFF) / 255.0);
        double x = (0.4124 * r + 0.3576 * g + 0.1805 * b) / 0.95047;
        double y = 0.2126 * r + 0.7152 * g + 0.0722 * b;
        double z = (0.0193 * r + 0.1192 * g + 0.9505 * b) / 1.08883;
        double fx = f(x), fy = f(y), fz = f(z);
        return new double[] {116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)};
    }

    private static double lin(double c) {
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double f(double t) {
        return t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16.0 / 116;
    }

    public static double lightness(int rgb) { return lab(rgb)[0]; }

    public static double chroma(int rgb) {
        double[] l = lab(rgb);
        return Math.hypot(l[1], l[2]);
    }

    /** Distancia perceptual (ΔE76). Por debajo de unos 20, dos prendas superpuestas se confunden. */
    public static double distance(int c1, int c2) {
        double[] a = lab(c1), b = lab(c2);
        return Math.sqrt(sq(a[0] - b[0]) + sq(a[1] - b[1]) + sq(a[2] - b[2]));
    }

    private static double sq(double v) { return v * v; }

    /**
     * Dos capas superpuestas se distinguen si el color cambia lo bastante. Entre grises y negros,
     * que no tienen tono, solo cuenta la luminosidad.
     */
    public static boolean contrasts(int c1, int c2) {
        boolean neutral = chroma(c1) < 10 && chroma(c2) < 10;
        if (neutral) return Math.abs(lightness(c1) - lightness(c2)) >= 18;
        return distance(c1, c2) >= 20;
    }
}
