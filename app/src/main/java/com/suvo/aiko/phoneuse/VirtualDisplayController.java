package com.suvo.aiko.phoneuse;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Binder;
import android.os.IBinder;
import android.view.MotionEvent;
import android.view.Surface;
import com.suvo.aiko.BuildConfig;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import rikka.shizuku.Shizuku;

public final class VirtualDisplayController {

    public enum StartResult {
        OK,
        IN_USE_ON_MAIN,
        NOT_FOUND,
        FAILED
    }

    private final Context appContext;
    private final IBinder hostToken = new Binder();
    private volatile IAikoVirtualDisplayService remoteService;
    private volatile int activeDisplayId = -1;
    private volatile boolean userTakeoverActive = false;

    private Shizuku.UserServiceArgs serviceArgs;

    public VirtualDisplayController(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public int getActiveDisplayId() {
        return activeDisplayId;
    }

    public boolean isUserTakeoverActive() {
        return userTakeoverActive;
    }

    public void setUserTakeoverActive(boolean active) {
        this.userTakeoverActive = active;
    }

    public boolean isShizukuReady() {
        try {
            return Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public void requestShizukuPermission(int requestCode) {
        try {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(requestCode);
            }
        } catch (Throwable ignored) {
        }
    }

    public synchronized boolean bindIfNeeded() {
        if (remoteService != null && remoteService.asBinder().isBinderAlive()) {
            return true;
        }
        if (!isShizukuReady()) {
            return false;
        }

        CountDownLatch latch = new CountDownLatch(1);
        serviceArgs = new Shizuku.UserServiceArgs(
            new ComponentName(appContext.getPackageName(), AikoVirtualDisplayService.class.getName())
        )
            .daemon(false)
            .processNameSuffix("aiko_vd")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE);

        ServiceConnection conn = new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder service) {
                remoteService = IAikoVirtualDisplayService.Stub.asInterface(service);
                try {
                    if (remoteService != null) {
                        remoteService.registerClient(hostToken);
                    }
                } catch (Throwable ignored) {
                }
                latch.countDown();
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
                remoteService = null;
                activeDisplayId = -1;
            }
        };

        try {
            Shizuku.bindUserService(serviceArgs, conn);
            latch.await(5, TimeUnit.SECONDS);
        } catch (Throwable ignored) {
        }
        return remoteService != null;
    }

    public int createDisplay(Surface surface, int width, int height, int dpi) {
        if (!bindIfNeeded() || remoteService == null || surface == null) {
            return -1;
        }
        try {
            int id = remoteService.createVirtualDisplay(surface, width, height, dpi);
            activeDisplayId = id;
            return id;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    public StartResult startApp(int displayId, String packageName) {
        if (remoteService == null || displayId <= 0) {
            return StartResult.FAILED;
        }
        try {
            int code = remoteService.startApp(displayId, packageName);
            if (code == AikoVirtualDisplayService.START_OK) return StartResult.OK;
            if (code == AikoVirtualDisplayService.START_IN_USE_ON_MAIN) return StartResult.IN_USE_ON_MAIN;
            if (code == AikoVirtualDisplayService.START_NOT_FOUND) return StartResult.NOT_FOUND;
            return StartResult.FAILED;
        } catch (Throwable ignored) {
            return StartResult.FAILED;
        }
    }

    public void injectTouch(MotionEvent event) {
        if (remoteService == null || activeDisplayId <= 0 || event == null) return;
        try {
            remoteService.injectMotionEvent(activeDisplayId, MotionEvent.obtain(event));
        } catch (Throwable ignored) {
        }
    }

    public void releaseActiveDisplay() {
        int id = activeDisplayId;
        activeDisplayId = -1;
        if (remoteService != null && id > 0) {
            try {
                remoteService.releaseDisplay(id);
            } catch (Throwable ignored) {
            }
        }
    }
}
