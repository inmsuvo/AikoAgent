package com.suvo.aiko.connectors;

import android.content.Context;

public final class BrowserService {

    private static volatile boolean running;

    private BrowserService() {}

    public static void start(Context ctx) {
        running = true;
    }

    public static void stop(Context ctx) {
        running = false;
    }

    public static boolean isRunning() {
        return running;
    }
}
