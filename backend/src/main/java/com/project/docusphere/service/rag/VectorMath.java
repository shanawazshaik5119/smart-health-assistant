package com.project.docusphere.service.rag;

public final class VectorMath {
    private VectorMath() {}

    public static double cosineSimilarity(float[] v1, float[] v2) {
        if (v1 == null || v2 == null || v1.length == 0 || v1.length != v2.length) return 0.0;
        double dot = 0.0, normA = 0.0, normB = 0.0;
        for (int i = 0; i < v1.length; i++) {
            dot += (double) v1[i] * v2[i];
            normA += (double) v1[i] * v1[i];
            normB += (double) v2[i] * v2[i];
        }
        double denom = Math.sqrt(normA) * Math.sqrt(normB);
        return denom > 1e-12 ? dot / denom : 0.0;
    }

    public static void l2Normalize(float[] vector) {
        double sumSquares = 0.0;
        for (float v : vector) sumSquares += (double) v * v;
        double mag = Math.sqrt(sumSquares);
        if (mag > 1e-12) {
            for (int i = 0; i < vector.length; i++) vector[i] = (float) (vector[i] / mag);
        }
    }

    public static String serialize(float[] vector) {
        StringBuilder sb = new StringBuilder(vector.length * 8);
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(vector[i]);
        }
        return sb.toString();
    }

    public static float[] deserialize(String vectorStr) {
        if (vectorStr == null || vectorStr.isBlank()) return new float[0];
        String[] parts = vectorStr.split(",");
        float[] vector = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try { vector[i] = Float.parseFloat(parts[i].trim()); }
            catch (NumberFormatException ignored) { vector[i] = 0.0f; }
        }
        return vector;
    }
}
