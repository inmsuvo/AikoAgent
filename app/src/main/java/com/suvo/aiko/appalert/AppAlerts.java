package com.suvo.aiko.appalert;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class AppAlerts {

    private static final String PREFS = "aiko_app_alerts";
    private static final String KEY_SEEN = "seen_pkgs";

    private AppAlerts() {}

    public static void scan(Context ctx) {
        if (ctx == null) return;
        PackageManager pm = ctx.getPackageManager();
        if (pm == null) return;
        List<PackageInfo> installed = pm.getInstalledPackages(0);
        Set<String> current = new HashSet<>(installed.size());
        for (PackageInfo pi : installed) {
            if (pi.packageName != null) current.add(pi.packageName);
        }
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit().putStringSet(KEY_SEEN, current).apply();
    }
}
