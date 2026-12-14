package com.suvo.aiko;

import android.app.Application;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import com.suvo.aiko.harness.HarnessLoop;
import com.suvo.aiko.harness.LlmRouter;
import com.suvo.aiko.harness.MemoryStore;
import com.suvo.aiko.harness.SentinelPolicyEngine;
import com.suvo.aiko.harness.ToolRegistry;
import com.suvo.aiko.phoneuse.ShellPointerDriver;
import com.suvo.aiko.phoneuse.VirtualDisplayController;
import com.suvo.aiko.service.HeartbeatWorker;
import java.util.concurrent.TimeUnit;

public final class AikoApplication extends Application {

    private static volatile AikoApplication instance;

    private MemoryStore memoryStore;
    private SentinelPolicyEngine policyEngine;
    private VirtualDisplayController virtualDisplayController;
    private ShellPointerDriver shellPointerDriver;
    private LlmRouter llmRouter;
    private ToolRegistry toolRegistry;
    private HarnessLoop harnessLoop;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;

        memoryStore = new MemoryStore(this);
        policyEngine = new SentinelPolicyEngine();
        virtualDisplayController = new VirtualDisplayController(this);
        shellPointerDriver = new ShellPointerDriver();
        llmRouter = new LlmRouter();
        toolRegistry = new ToolRegistry(memoryStore, virtualDisplayController, shellPointerDriver);
        harnessLoop = new HarnessLoop(memoryStore, policyEngine, llmRouter, toolRegistry);

        scheduleHeartbeat();
    }

    private void scheduleHeartbeat() {
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
            HeartbeatWorker.class,
            30,
            TimeUnit.MINUTES
        ).build();
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "aiko_proactive_heartbeat",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        );
    }

    public static AikoApplication get() {
        return instance;
    }

    public MemoryStore getMemoryStore() { return memoryStore; }
    public SentinelPolicyEngine getPolicyEngine() { return policyEngine; }
    public VirtualDisplayController getVirtualDisplayController() { return virtualDisplayController; }
    public HarnessLoop getHarnessLoop() { return harnessLoop; }
}
