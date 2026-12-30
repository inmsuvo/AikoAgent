package com.suvo.aiko.character;

import com.suvo.aiko.remote.AikoRemoteViewController;
import com.suvo.aiko.remote.FloatingBallMode;

public final class FloatingCompanionService {

    private static volatile int lastLookX;
    private static volatile int lastLookY;
    private static volatile long lastScreenChangeMs;

    private FloatingCompanionService() {}

    public static boolean isRunning() {
        return AikoRemoteViewController.INSTANCE.getState().getValue().getMode() != FloatingBallMode.HIDDEN;
    }

    public static void screenChanged() {
        lastScreenChangeMs = System.currentTimeMillis();
    }

    public static void watchTyping(int x, int y) {
        lastLookX = x;
        lastLookY = y;
    }

    public static void lookAtScreen(int x, int y) {
        lastLookX = x;
        lastLookY = y;
    }

    public static int lastLookX() { return lastLookX; }
    public static int lastLookY() { return lastLookY; }
    public static long lastScreenChangeMs() { return lastScreenChangeMs; }
}
