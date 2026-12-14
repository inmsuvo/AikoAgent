package com.suvo.aiko.service;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.suvo.aiko.AikoApplication;
import com.suvo.aiko.harness.AgentModel;
import com.suvo.aiko.harness.HarnessLoop;
import com.suvo.aiko.harness.MemoryStore;
import java.util.List;

public final class HeartbeatWorker extends Worker {

    public HeartbeatWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        AikoApplication app = AikoApplication.get();
        if (app == null) return Result.success();

        MemoryStore store = app.getMemoryStore();
        HarnessLoop loop = app.getHarnessLoop();
        if (store.getProviderConfig().apiKey == null || store.getProviderConfig().apiKey.trim().isEmpty()) {
            return Result.success();
        }

        long now = System.currentTimeMillis();
        List<AgentModel.RoutineTask> routines = store.getRoutines();
        for (AgentModel.RoutineTask task : routines) {
            if (!task.enabled || task.userMarkedComplete) continue;
            long intervalMs = Math.max(15L, task.intervalMinutes) * 60_000L;
            if (now - task.lastRunMs >= intervalMs) {
                store.recordAudit(task.botId, "heartbeat_routine", task.title, "RUNNING");
                loop.runTurn(task.botId, "[Scheduled Routine: " + task.title + "] " + task.prompt, true, 6);
                store.upsertRoutine(new AgentModel.RoutineTask(
                    task.id,
                    task.title,
                    task.botId,
                    task.prompt,
                    task.intervalMinutes,
                    task.enabled,
                    task.userMarkedComplete,
                    "Last run complete",
                    now
                ));
            }
        }
        return Result.success();
    }
}
