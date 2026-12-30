package com.suvo.aiko;

import android.content.Context;

import com.suvo.aiko.data.Settings;
import com.suvo.aiko.files.SafAccess;
import com.suvo.aiko.files.Workspace;

public final class AppGraph {

    private static volatile AppGraph instance;

    public final Context appContext;
    public final Settings settings;
    public final Workspace workspace;
    public final SafAccess saf;

    private AppGraph(Context ctx) {
        this.appContext = ctx.getApplicationContext();
        this.settings = new Settings(this.appContext);
        this.workspace = new Workspace(this.appContext);
        this.saf = new SafAccess(this.appContext);
    }

    public static AppGraph init(Context ctx) {
        if (instance == null) {
            synchronized (AppGraph.class) {
                if (instance == null) {
                    instance = new AppGraph(ctx);
                }
            }
        }
        return instance;
    }

    public static AppGraph get() {
        AppGraph g = instance;
        if (g == null) {
            throw new IllegalStateException("AppGraph not initialized");
        }
        return g;
    }
}
