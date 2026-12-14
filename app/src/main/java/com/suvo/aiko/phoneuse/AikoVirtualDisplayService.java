package com.suvo.aiko.phoneuse;

import android.annotation.SuppressLint;
import android.app.ActivityOptions;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.view.Display;
import android.view.InputEvent;
import android.view.MotionEvent;
import android.view.Surface;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@SuppressLint("PrivateApi")
public final class AikoVirtualDisplayService extends IAikoVirtualDisplayService.Stub {

    public static final int START_OK = 0;
    public static final int START_IN_USE_ON_MAIN = 1;
    public static final int START_NOT_FOUND = 2;
    public static final int START_ERROR = 3;

    private static final String DISPLAY_NAME = "aiko-agent-vd";
    private static final int USER_CURRENT = -2;
    private static final int IME_POLICY_LOCAL = 0;

    private final ConcurrentHashMap<Integer, VirtualDisplay> displays = new ConcurrentHashMap<>();
    private final Object launchLock = new Object();

    private Context shellContext;
    private DisplayManager displayManager;
    private Object taskManager;
    private Object inputManager;
    private Method injectInputMethod;
    private Method setDisplayIdMethod;

    public AikoVirtualDisplayService() {
        initInputInjector();
    }

    private synchronized Context ensureContext() throws Exception {
        if (shellContext == null) {
            shellContext = ShellContext.create();
        }
        return shellContext;
    }

    private synchronized DisplayManager ensureDisplayManager() throws Exception {
        if (displayManager == null) {
            Constructor<DisplayManager> ctor = DisplayManager.class.getDeclaredConstructor(Context.class);
            ctor.setAccessible(true);
            displayManager = ctor.newInstance(ensureContext());
        }
        return displayManager;
    }

    private synchronized Object ensureTaskManager() throws Exception {
        if (taskManager == null) {
            taskManager = Class.forName("android.app.ActivityTaskManager")
                .getMethod("getService")
                .invoke(null);
        }
        return taskManager;
    }

    @Override
    public void registerClient(IBinder token) {
        if (token == null) return;
        try {
            token.linkToDeath(this::destroy, 0);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public int createVirtualDisplay(Surface surface, int width, int height, int dpi) {
        try {
            return createDisplayInternal(surface, width, height, dpi, true);
        } catch (Throwable ignored) {
        }
        try {
            return createDisplayInternal(surface, width, height, dpi, false);
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private int createDisplayInternal(Surface surface, int width, int height, int dpi, boolean trusted) throws Exception {
        int flags = DisplayFlags.compute(Build.VERSION.SDK_INT, trusted);
        VirtualDisplay vd = ensureDisplayManager().createVirtualDisplay(
            DISPLAY_NAME, width, height, dpi, surface, flags
        );
        if (vd == null) return -1;
        int id = vd.getDisplay().getDisplayId();
        displays.put(id, vd);
        setImePolicy(id);
        return id;
    }

    private void setImePolicy(int displayId) {
        try {
            Class<?> wmGlobal = Class.forName("android.view.WindowManagerGlobal");
            Object wms = wmGlobal.getMethod("getWindowManagerService").invoke(null);
            if (wms != null) {
                wms.getClass().getMethod("setDisplayImePolicy", int.class, int.class)
                    .invoke(wms, displayId, IME_POLICY_LOCAL);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void releaseDisplay(int displayId) {
        VirtualDisplay vd = displays.remove(displayId);
        if (vd != null) {
            try {
                vd.release();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public int startApp(int displayId, String packageName) {
        synchronized (launchLock) {
            if (!displays.containsKey(displayId)) return START_ERROR;
            if (isForegroundOnMain(packageName)) return START_IN_USE_ON_MAIN;
            try {
                Context ctx = ensureContext();
                Intent launchIntent = ctx.getPackageManager().getLaunchIntentForPackage(packageName);
                if (launchIntent == null) return START_NOT_FOUND;
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                Bundle options = ActivityOptions.makeBasic().setLaunchDisplayId(displayId).toBundle();

                Object atm = ensureTaskManager();
                for (Method m : atm.getClass().getMethods()) {
                    if ("startActivityAsUser".equals(m.getName()) && m.getParameterTypes().length == 12) {
                        Object res = m.invoke(
                            atm, null, ShellContext.SHELL_PACKAGE, null, launchIntent,
                            null, null, null, 0, 0, null, options, USER_CURRENT
                        );
                        if (res instanceof Integer && ((Integer) res) >= 0) {
                            return START_OK;
                        }
                        break;
                    }
                }
                ComponentName cn = launchIntent.getComponent();
                if (cn == null) return START_NOT_FOUND;
                boolean ok = execShell("am", "start", "--display", String.valueOf(displayId), "-n", cn.flattenToShortString());
                return ok ? START_OK : START_ERROR;
            } catch (Throwable t) {
                return START_ERROR;
            }
        }
    }

    private boolean isForegroundOnMain(String packageName) {
        try {
            Object atm = ensureTaskManager();
            Method m = atm.getClass().getMethod("getAllRootTaskInfosOnDisplay", int.class);
            List<?> tasks = (List<?>) m.invoke(atm, Display.DEFAULT_DISPLAY);
            if (tasks == null || tasks.isEmpty()) return false;
            Object top = tasks.get(0);
            ComponentName cn = (ComponentName) top.getClass().getField("topActivity").get(top);
            return cn != null && packageName.equals(cn.getPackageName());
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public void injectMotionEvent(int displayId, MotionEvent event) {
        if (event == null) return;
        try {
            if (inputManager != null && injectInputMethod != null && setDisplayIdMethod != null) {
                setDisplayIdMethod.invoke(event, displayId);
                injectInputMethod.invoke(inputManager, event, 0);
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                event.recycle();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void destroy() {
        for (VirtualDisplay vd : displays.values()) {
            try {
                vd.release();
            } catch (Throwable ignored) {
            }
        }
        displays.clear();
        System.exit(0);
    }

    private void initInputInjector() {
        try {
            Class<?> imClass;
            try {
                imClass = Class.forName("android.hardware.input.InputManagerGlobal");
            } catch (Throwable ignored) {
                imClass = Class.forName("android.hardware.input.InputManager");
            }
            inputManager = imClass.getMethod("getInstance").invoke(null);
            injectInputMethod = imClass.getMethod("injectInputEvent", InputEvent.class, int.class);
            injectInputMethod.setAccessible(true);
            try {
                setDisplayIdMethod = InputEvent.class.getMethod("setDisplayId", int.class);
            } catch (Throwable ignored) {
                setDisplayIdMethod = MotionEvent.class.getMethod("setDisplayId", int.class);
            }
            setDisplayIdMethod.setAccessible(true);
        } catch (Throwable ignored) {
        }
    }

    private boolean execShell(String... cmd) {
        try {
            Process p = Runtime.getRuntime().exec(cmd);
            if (!p.waitFor(5, TimeUnit.SECONDS)) {
                p.destroy();
                return false;
            }
            return p.exitValue() == 0;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
