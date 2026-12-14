package com.suvo.aiko.core;

public final class AikoNativeCore {
    private static volatile boolean loaded = false;

    static {
        try {
            System.loadLibrary("aiko_core");
            loaded = true;
        } catch (Throwable ignored) {
            loaded = false;
        }
    }

    private AikoNativeCore() {}

    public static boolean isNativeLoaded() {
        return loaded;
    }

    public static String pruneAccessibilityTree(String rawTree, int maxNodes) {
        if (rawTree == null || rawTree.isEmpty()) return "";
        if (loaded) {
            try {
                return nativePruneAccessibilityTree(rawTree, maxNodes);
            } catch (Throwable ignored) {}
        }
        String[] lines = rawTree.split("\n");
        StringBuilder sb = new StringBuilder();
        int kept = 0;
        for (String line : lines) {
            if (kept >= maxNodes) break;
            if (line.contains("click=1") || line.contains("edit=1") || line.contains("text=") || line.contains("desc=")) {
                sb.append(line.length() > 180 ? line.substring(0, 180) : line).append('\n');
                kept++;
            }
        }
        return sb.toString();
    }

    public static int[] rankMemoriesBm25(String query, String[] docs, int topK) {
        if (docs == null || docs.length == 0 || topK <= 0) return new int[0];
        if (loaded) {
            try {
                return nativeRankMemoriesBm25(query == null ? "" : query, docs, topK);
            } catch (Throwable ignored) {}
        }
        int limit = Math.min(docs.length, topK);
        int[] fallback = new int[limit];
        for (int i = 0; i < limit; i++) fallback[i] = i;
        return fallback;
    }

    public static int computeCompactionCutoff(int[] tokenCounts, int maxBudget) {
        if (tokenCounts == null || tokenCounts.length == 0) return 0;
        if (loaded) {
            try {
                return nativeComputeCompactionCutoff(tokenCounts, maxBudget);
            } catch (Throwable ignored) {}
        }
        int sum = 0;
        int keepFrom = tokenCounts.length;
        for (int i = tokenCounts.length - 1; i >= 0; i--) {
            int c = Math.max(1, tokenCounts[i]);
            if (sum + c > maxBudget && keepFrom < tokenCounts.length) break;
            sum += c;
            keepFrom = i;
        }
        return keepFrom;
    }

    public static float computeRgbaFrameDiff(byte[] frameA, byte[] frameB) {
        if (frameA == null || frameB == null) return 0f;
        if (loaded) {
            try {
                return nativeComputeRgbaFrameDiff(frameA, frameB);
            } catch (Throwable ignored) {}
        }
        return 0f;
    }

    private static native String nativePruneAccessibilityTree(String rawTree, int maxNodes);
    private static native int[] nativeRankMemoriesBm25(String query, String[] docs, int topK);
    private static native int nativeComputeCompactionCutoff(int[] tokenCounts, int maxBudget);
    private static native float nativeComputeRgbaFrameDiff(byte[] frameA, byte[] frameB);
}
