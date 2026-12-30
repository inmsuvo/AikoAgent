package com.suvo.aiko.device;

public final class TapIndicator {

    public interface Listener {
        void onTap(int x, int y, boolean longPress);
        void onSwipe(int x1, int y1, int x2, int y2);
    }

    private static volatile Listener listener;
    private static volatile int lastX;
    private static volatile int lastY;
    private static volatile long lastAtMs;

    private TapIndicator() {}

    public static void setListener(Listener l) {
        listener = l;
    }

    public static void tap(int x, int y, boolean longPress) {
        lastX = x;
        lastY = y;
        lastAtMs = System.currentTimeMillis();
        Listener l = listener;
        if (l != null) l.onTap(x, y, longPress);
    }

    public static void swipe(int x1, int y1, int x2, int y2) {
        lastX = x2;
        lastY = y2;
        lastAtMs = System.currentTimeMillis();
        Listener l = listener;
        if (l != null) l.onSwipe(x1, y1, x2, y2);
    }

    public static int lastX() { return lastX; }
    public static int lastY() { return lastY; }
    public static long lastAtMs() { return lastAtMs; }
}
