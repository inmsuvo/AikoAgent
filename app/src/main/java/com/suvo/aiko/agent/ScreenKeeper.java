package com.suvo.aiko.agent;

public final class ScreenKeeper {

    public static final String HELPER_DESC = "aiko_screen_keeper_pixel";

    private ScreenKeeper() {}

    public static boolean isHelper(CharSequence desc) {
        return desc != null && HELPER_DESC.contentEquals(desc);
    }
}
