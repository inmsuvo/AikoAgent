package com.suvo.aiko.phoneuse;

import android.annotation.SuppressLint;
import android.app.Application;
import android.app.Instrumentation;
import android.content.AttributionSource;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.ApplicationInfo;
import android.os.Build;
import androidx.annotation.RequiresApi;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;

@SuppressLint({"PrivateApi", "DiscouragedPrivateApi"})
public final class ShellContext extends ContextWrapper {

    public static final String SHELL_PACKAGE = "com.android.shell";
    public static final int SHELL_UID = 2000;

    private ShellContext(Context base) {
        super(base);
    }

    @Override
    public String getPackageName() {
        return SHELL_PACKAGE;
    }

    @Override
    public String getOpPackageName() {
        return SHELL_PACKAGE;
    }

    @Override
    @RequiresApi(Build.VERSION_CODES.S)
    public AttributionSource getAttributionSource() {
        return new AttributionSource.Builder(SHELL_UID).setPackageName(SHELL_PACKAGE).build();
    }

    @Override
    public Context getApplicationContext() {
        return this;
    }

    public static Context create() throws Exception {
        Class<?> activityThreadClass = Class.forName("android.app.ActivityThread");
        Object thread = activityThreadClass.getMethod("currentActivityThread").invoke(null);
        if (thread == null) {
            thread = createActivityThread(activityThreadClass);
        }
        Context system = (Context) activityThreadClass.getDeclaredMethod("getSystemContext").invoke(thread);
        ShellContext context = new ShellContext(system);

        Field initialApp = activityThreadClass.getDeclaredField("mInitialApplication");
        initialApp.setAccessible(true);
        if (initialApp.get(thread) == null) {
            try {
                Application app = Instrumentation.newApplication(Application.class, context);
                initialApp.set(thread, app);
            } catch (Throwable ignored) {
            }
        }
        return context;
    }

    private static Object createActivityThread(Class<?> activityThreadClass) throws Exception {
        Constructor<?> ctor = activityThreadClass.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object thread = ctor.newInstance();

        Field sCurrent = activityThreadClass.getDeclaredField("sCurrentActivityThread");
        sCurrent.setAccessible(true);
        sCurrent.set(null, thread);

        Field mSystem = activityThreadClass.getDeclaredField("mSystemThread");
        mSystem.setAccessible(true);
        mSystem.setBoolean(thread, true);

        try {
            Class<?> bindDataClass = Class.forName("android.app.ActivityThread$AppBindData");
            Constructor<?> bdCtor = bindDataClass.getDeclaredConstructor();
            bdCtor.setAccessible(true);
            Object bindData = bdCtor.newInstance();
            Field appInfoField = bindDataClass.getDeclaredField("appInfo");
            appInfoField.setAccessible(true);
            ApplicationInfo info = new ApplicationInfo();
            info.packageName = SHELL_PACKAGE;
            appInfoField.set(bindData, info);
            Field mBound = activityThreadClass.getDeclaredField("mBoundApplication");
            mBound.setAccessible(true);
            mBound.set(thread, bindData);
        } catch (Throwable ignored) {
        }
        return thread;
    }
}
