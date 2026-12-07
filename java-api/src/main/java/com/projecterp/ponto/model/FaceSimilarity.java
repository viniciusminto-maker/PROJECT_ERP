package com.projecterp.ponto.model;

import java.util.List;

/**
 * Semelhança de rosto (descritor de 128 números), com a mesma conta do app: vetores normalizados, distância euclidiana
 * e, com 3+ amostras, a MÉDIA das 2 mais próximas (o rosto tem que bater com pelo menos duas amostras do cadastro).
 */
public final class FaceSimilarity {
    private FaceSimilarity() {}

    /** size of a face descriptor (also Constants.FACE_DESCRIPTOR_SIZE) */
    public static final int DESCRIPTOR_SIZE = 128;

    public static double[] normalizeStr(double[] d) {
        if (d == null || d.length != DESCRIPTOR_SIZE) return null;
        double s = 0;
        for (double x : d) {
            if (Double.isNaN(x) || Double.isInfinite(x)) return null;
            s += x * x;
        }
        double m = Math.sqrt(s);
        if (m == 0) return null;
        double[] o = new double[128];
        java.util.Arrays.setAll(o, i -> d[i] / m);
        return o;
    }

    public static double distance(double[] a, double[] b) {
        double s = 0;
        for (int i = 0; i < a.length; i++) {
            double d = a[i] - b[i];
            s += d * d;
        }
        return Math.sqrt(s);
    }

    /** nota do rosto contra as amostras da pessoa (menor = mais parecido); infinito sem amostras válidas */
    public static double note(double[] face, List<double[]> samples) {
        double[] a = normalizeStr(face);
        if (a == null) return Double.POSITIVE_INFINITY;
        double d1 = Double.POSITIVE_INFINITY, d2 = Double.POSITIVE_INFINITY;
        int n = 0;
        for (double[] x : samples) {
            double[] b = normalizeStr(x);
            if (b == null) continue;
            n++;
            double d = distance(a, b);
            if (d < d1) {
                d2 = d1;
                d1 = d;
            } else if (d < d2) d2 = d;
        }
        return n >= 3 && !Double.isInfinite(d2) ? (d1 + d2) / 2 : d1;
    }
}
