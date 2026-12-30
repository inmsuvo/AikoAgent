package com.suvo.aiko.voice.stt;

import android.content.Context;
import android.media.AudioManager;

public final class CallAudio {

    private static volatile boolean forcedActive;

    private CallAudio() {}

    public static boolean active() {
        return forcedActive;
    }

    public static void setActive(boolean active) {
        forcedActive = active;
    }

    public static boolean refreshFromSystem(Context ctx) {
        if (ctx == null) return forcedActive;
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return forcedActive;
        int mode = am.getMode();
        boolean inCall = mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION;
        forcedActive = inCall;
        return inCall;
    }
}
