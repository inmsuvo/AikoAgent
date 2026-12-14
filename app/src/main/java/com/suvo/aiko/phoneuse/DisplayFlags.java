package com.suvo.aiko.phoneuse;

import android.os.Build;

public final class DisplayFlags {

    private DisplayFlags() {}

    public static int compute(int sdk, boolean trusted) {
        int flagPublic = 1 << 0;
        int flagOwnContentOnly = 1 << 3;
        int flagSupportsTouch = 1 << 6;
        int flagRotatesWithContent = 1 << 7;
        int flagDestroyContentOnRemoval = 1 << 8;
        int flagTrusted = 1 << 10;
        int flagOwnDisplayGroup = 1 << 11;
        int flagAlwaysUnlocked = 1 << 12;
        int flagTouchFeedbackDisabled = 1 << 13;
        int flagOwnFocus = 1 << 14;
        int flagStealTopFocusDisabled = 1 << 16;

        int flags = flagPublic | flagOwnContentOnly | flagSupportsTouch
            | flagRotatesWithContent | flagDestroyContentOnRemoval;

        if (sdk >= Build.VERSION_CODES.TIRAMISU) {
            flags |= flagTouchFeedbackDisabled;
            if (trusted) {
                flags |= flagTrusted | flagOwnDisplayGroup | flagAlwaysUnlocked;
            }
        }
        if (sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && trusted) {
            flags |= flagOwnFocus | flagStealTopFocusDisabled;
        }
        return flags;
    }
}
