package com.suvo.aiko.core;

import android.content.Context;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import com.suvo.aiko.core.AikoModels.RoutineItem;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class RoutineScheduler {
    private static final String UNIQUE_WORK_NAME = "aiko_periodic_routines";
    private static volatile ScheduledExecutorService executor;

    private RoutineScheduler() {}

    public static void sync(Context appContext) { start(appContext); }

    public static synchronized void start(Context appContext) {
        Context ctx = appContext.getApplicationContext();

        // Persistent background scheduling via Android WorkManager (survives process kill & reboot)
        try {
            Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
            PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(
                RoutineWorker.class, 15, TimeUnit.MINUTES
            ).setConstraints(constraints).build();

            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            );
        } catch (Throwable ignored) {}

        // Lightweight in-process ticker for sub-15-minute intervals while app is active
        if (executor != null && !executor.isShutdown()) return;
        executor = Executors.newSingleThreadScheduledExecutor();
        BriefRoutineEngine engine = new BriefRoutineEngine();
        executor.scheduleWithFixedDelay(() -> {
            try {
                AikoStorage store = AikoStorage.get();
                long now = System.currentTimeMillis();
                List<RoutineItem> list = store.getRoutines();
                for (RoutineItem rt : list) {
                    if (!rt.enabled) continue;
                    long intervalMs = Math.max(5, rt.intervalMinutes) * 60_000L;
                    if (rt.lastRunMs <= 0L || (now - rt.lastRunMs) >= intervalMs) {
                        engine.runRoutine(ctx, rt);
                    }
                }
            } catch (Throwable ignored) {}
        }, 60, 60, TimeUnit.SECONDS);
    }
}
