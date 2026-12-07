package com.projecterp.ponto.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/*
 * Face descriptor math shared by the app sync, the document signature and the PPE delivery (the same numbers the app
 * uses). A descriptor is a list of 128 numbers (face-api); "normalized" = divided by its length. The stored column
 * (faces.face_descriptor) is JSON: one descriptor or a list of them (the registration samples first, then the learned
 * ones).
 */
public final class FaceUtils {
    private FaceUtils() {}

    /* recognition safety (against false positives): same numbers as the app */
    public static final double LIMIT = 0.32;
    public static final double MARGIN = 0.06;
    public static final double AUTO = 0.28;
    public static final double LEARN_ORIGIN = 0.30;
    public static final double OTHER_MIN = 0.40;
    public static final double DUPLICATE = 0.30;

    /** a learned sample closer than this to a stored one is a repetition */
    public static final double REPEATED_SAMPLE = 0.05;

    /** at most this many learned samples are kept after the registration ones */
    public static final int MAX_LEARNED = 20;

    /** decimal places of a learned sample */
    public static final int SAMPLE_DECIMALS = 6;

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** another person's normalized descriptors */
    public record Candidate(Integer personId, String name, List<double[]> descriptors) {}

    /** the closest other person (distance = +infinity when there is none) */
    public record Match(double distance, String name, Integer personId) {}

    /** the stored JSON: [[128 numbers], ...] (or a single [128 numbers]); null when there is no valid descriptor */
    public static List<double[]> parseDescriptors(String json) {
        if (json == null || json.isBlank()) return null;
        JsonNode root;
        try {
            root = JSON.readTree(json);
        } catch (RuntimeException e) {
            return null;
        }
        if (root == null || !root.isArray() || root.isEmpty()) return null;
        if (root.get(0).isNumber()) {
            double[] one = toDescriptor(root);
            return one == null ? null : new ArrayList<>(List.of(one));
        }
        List<double[]> out = new ArrayList<>();
        for (JsonNode d : root) {
            double[] x = toDescriptor(d);
            if (x != null) out.add(x);
        }
        return out.isEmpty() ? null : out;
    }

    private static double[] toDescriptor(JsonNode node) {
        if (node == null || !node.isArray() || node.size() != Constants.FACE_DESCRIPTOR_SIZE) return null;
        double[] d = new double[node.size()];
        for (int i = 0; i < d.length; i++) {
            JsonNode v = node.get(i);
            d[i] = v.isNumber() ? v.asDouble() : v.isString() ? parseOrNaN(v.asString()) : Double.NaN;
        }
        return d;
    }

    private static double parseOrNaN(String s) {
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /** a descriptor received in a request: exactly 128 finite numbers, else null */
    public static double[] fromList(List<? extends Number> values) {
        if (values == null || values.size() != Constants.FACE_DESCRIPTOR_SIZE) return null;
        double[] d = new double[values.size()];
        for (int i = 0; i < d.length; i++) {
            Number n = values.get(i);
            if (n == null || !Double.isFinite(n.doubleValue())) return null;
            d[i] = n.doubleValue();
        }
        return d;
    }

    /**
     * The descriptors as the stored JSON (faces.face_descriptor): numbers with the shortest digits
     * (TextUtils.shortestNumber: "0.000123", "0", "-0.5", "1e-7"), a non-finite one as null, no spaces. FROZEN text
     * (review item 13): the column is shared with the rows already stored and the apps that read it, and Jackson would
     * write "0.0" / "1.0E-7" and NaN instead of null; FaceServiceTest pins it.
     */
    public static String toJson(List<double[]> descriptors) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < descriptors.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('[');
            double[] d = descriptors.get(i);
            for (int j = 0; j < d.length; j++) {
                if (j > 0) sb.append(',');
                sb.append(Double.isFinite(d[j]) ? TextUtils.shortestNumber(d[j]) : "null");
            }
            sb.append(']');
        }
        return sb.append(']').toString();
    }

    /**
     * A stored sample value with 6 decimals: BigDecimal.setScale half up over the exact binary value of the double
     * (0.1234565 is 0.12345649999... and becomes 0.123456), the sign kept; a non-finite value stays as it is (toJson
     * writes it as null)
     */
    public static double round6(double x) {
        if (!Double.isFinite(x)) return x;
        BigDecimal r = new BigDecimal(Math.abs(x)).setScale(SAMPLE_DECIMALS, RoundingMode.HALF_UP);
        return x < 0 ? -r.doubleValue() : r.doubleValue();
    }

    /** divided by its length (null when it does not have 128 positions; a zero vector is returned as is) */
    public static double[] normalize(double[] d) {
        if (d == null || d.length != Constants.FACE_DESCRIPTOR_SIZE) return null;
        double s = 0;
        for (double x : d) s += x * x;
        double m = Math.sqrt(s);
        if (m == 0 || Double.isNaN(m)) return d.clone();
        double[] o = new double[d.length];
        Arrays.setAll(o, i -> d[i] / m);
        return o;
    }

    public static double euclid(double[] a, double[] b) {
        if (a == null || b == null || a.length != b.length) return Double.POSITIVE_INFINITY;
        double s = 0;
        for (int i = 0; i < a.length; i++) {
            double d = a[i] - b[i];
            s += d * d;
        }
        return Math.sqrt(s);
    }

    /** score of a face against a person's samples: with 3+ samples, the mean of the 2 closest */
    public static double personScore(double[] a, List<double[]> samples) {
        double d1 = Double.POSITIVE_INFINITY;
        double d2 = Double.POSITIVE_INFINITY;
        for (double[] d : samples) {
            double x = euclid(a, d);
            if (x < d1) {
                d2 = d1;
                d1 = x;
            } else if (x < d2) d2 = x;
        }
        return samples.size() >= 3 && Double.isFinite(d2) ? (d1 + d2) / 2 : d1;
    }

    /** the closest of the other persons to a normalized descriptor */
    public static Match mostSimilar(double[] normalized, List<Candidate> others) {
        Match m = new Match(Double.POSITIVE_INFINITY, null, null);
        for (Candidate o : others)
            for (double[] d : o.descriptors()) {
                double x = euclid(normalized, d);
                if (x < m.distance()) m = new Match(x, o.name(), o.personId());
            }
        return m;
    }

    /** the parsed and normalized descriptors of a stored JSON (empty when none) */
    public static List<double[]> normalizedDescriptors(String json) {
        List<double[]> out = new ArrayList<>();
        List<double[]> p = parseDescriptors(json);
        if (p != null)
            for (double[] d : p) {
                double[] n = normalize(d);
                if (n != null) out.add(n);
            }
        return out;
    }
}
