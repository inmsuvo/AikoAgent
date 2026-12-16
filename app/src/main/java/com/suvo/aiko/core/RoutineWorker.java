package com.suvo.aiko.core;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.suvo.aiko.core.AikoModels.RoutineItem;

import java.util.List;

public final class RoutineWorker extends Worker {
    public RoutineWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            Context appCtx = getApplicationContext();
            AikoDatabase.init(appCtx);
            AikoStorage.init(appCtx);
            AikoStorage store = AikoStorage.get();
            BriefRoutineEngine engine = new BriefRoutineEngine();
            long now = System.currentTimeMillis();
            List<RoutineItem> routines = store.getRoutines();
            for (RoutineItem rt : routines) {
                if (!rt.enabled) continue;
                long intervalMs = Math.max(15, rt.intervalMinutes) * 60_000L;
                if (rt.lastRunMs <= 0L || (now - rt.lastRunMs) >= intervalMs) {
                    engine.runRoutine(appCtx, rt);
                }
            }
            return Result.success();
        } catch (Throwable ignored) {
            return Result.retry();
        }
    }
}
