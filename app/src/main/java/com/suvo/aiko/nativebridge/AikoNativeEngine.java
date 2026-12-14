package com.suvo.aiko.nativebridge;

public final class AikoNativeEngine {

    private static volatile boolean loaded = false;

    static {
        try {
            System.loadLibrary("aiko_native");
            loaded = true;
        } catch (UnsatisfiedLinkError ignored) {
            loaded = false;
        }
    }

    private AikoNativeEngine() {}

    public static boolean isLoaded() {
        return loaded;
    }

    public static String pruneA11yTree(String rawNodes, int screenWidth, int screenHeight, int maxNodes) {
        if (!loaded) {
            return rawNodes == null ? "" : rawNodes;
        }
        return nativePruneA11yTree(rawNodes == null ? "" : rawNodes, screenWidth, screenHeight, maxNodes);
    }

    public static String[] rankMemories(
        String query,
        String[] ids,
        String[] tiers,
        String[] contents,
        long[] timestamps,
        float[] weights,
        long nowMs,
        int topK
    ) {
        if (!loaded || ids == null || ids.length == 0) {
            return ids == null ? new String[0] : ids;
        }
        return nativeRankMemories(
            query == null ? "" : query,
            ids,
            tiers,
            contents,
            timestamps,
            weights,
            nowMs,
            topK
        );
    }

    public static int estimateTokens(String text) {
        if (text == null || text.isEmpty()) return 0;
        if (!loaded) return Math.max(1, text.length() / 4);
        return nativeEstimateTokens(text);
    }

    public static int computeCompactionCutoff(
        int[] tokenCounts,
        int[] roleCodes,
        int maxContextTokens,
        int protectLastN
    ) {
        if (!loaded || tokenCounts == null || tokenCounts.length <= protectLastN + 1) {
            return 0;
        }
        return nativeComputeCompactionCutoff(tokenCounts, roleCodes, maxContextTokens, protectLastN);
    }

    public static float computeFrameDiff(
        byte[] prevRgba,
        byte[] currRgba,
        int width,
        int height,
        int stridePixels
    ) {
        if (!loaded || prevRgba == null || currRgba == null) {
            return 100.0f;
        }
        return nativeComputeFrameDiff(prevRgba, currRgba, width, height, stridePixels);
    }

    private static native String nativePruneA11yTree(
        String rawNodes,
        int screenWidth,
        int screenHeight,
        int maxNodes
    );

    private static native String[] nativeRankMemories(
        String query,
        String[] ids,
        String[] tiers,
        String[] contents,
        long[] timestamps,
        float[] weights,
        long nowMs,
        int topK
    );

    private static native int nativeEstimateTokens(String text);

    private static native int nativeComputeCompactionCutoff(
        int[] tokenCounts,
        int[] roleCodes,
        int maxContextTokens,
        int protectLastN
    );

    private static native float nativeComputeFrameDiff(
        byte[] prevRgba,
        byte[] currRgba,
        int width,
        int height,
        int stridePixels
    );
}
