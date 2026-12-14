package com.suvo.aiko.phoneuse;

import android.view.Display;
import java.util.concurrent.TimeUnit;

public final class ShellPointerDriver {

    public boolean tap(int displayId, int x, int y) {
        String cmd = displayId <= Display.DEFAULT_DISPLAY
            ? ("input tap " + x + " " + y)
            : ("input -d " + displayId + " tap " + x + " " + y);
        return execPrivileged(cmd);
    }

    public boolean swipe(int displayId, int x1, int y1, int x2, int y2, long durationMs) {
        String cmd = displayId <= Display.DEFAULT_DISPLAY
            ? ("input swipe " + x1 + " " + y1 + " " + x2 + " " + y2 + " " + durationMs)
            : ("input -d " + displayId + " swipe " + x1 + " " + y1 + " " + x2 + " " + y2 + " " + durationMs);
        return execPrivileged(cmd);
    }

    public boolean keyEvent(int displayId, int keyCode) {
        String cmd = displayId <= Display.DEFAULT_DISPLAY
            ? ("input keyevent " + keyCode)
            : ("input -d " + displayId + " keyevent " + keyCode);
        return execPrivileged(cmd);
    }

    public boolean inputText(int displayId, String text) {
        if (text == null || text.isEmpty()) return false;
        String safe = text.replace(" ", "%s").replace("\"", "\\\"");
        String cmd = displayId <= Display.DEFAULT_DISPLAY
            ? ("input text \"" + safe + "\"")
            : ("input -d " + displayId + " text \"" + safe + "\"");
        return execPrivileged(cmd);
    }

    private boolean execPrivileged(String cmd) {
        if (runWithBinary("su", "-c", cmd)) {
            return true;
        }
        return runWithBinary("sh", "-c", cmd);
    }

    private boolean runWithBinary(String... args) {
        try {
            Process p = new ProcessBuilder(args).redirectErrorStream(true).start();
            boolean finished = p.waitFor(5, TimeUnit.SECONDS);
            if (!finished) {
                p.destroy();
                return false;
            }
            return p.exitValue() == 0;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
