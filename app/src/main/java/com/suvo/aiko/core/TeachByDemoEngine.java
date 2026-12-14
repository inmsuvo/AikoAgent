package com.suvo.aiko.core;

import com.suvo.aiko.core.AikoModels.DemoPlaybook;
import com.suvo.aiko.core.AikoModels.DemoStep;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class TeachByDemoEngine {
    private static volatile boolean recording = false;
    private static String currentTitle = "";
    private static final List<DemoStep> captured = new ArrayList<>();
    private static volatile Runnable listener = null;

    private TeachByDemoEngine() {}

    public static void setChangeListener(Runnable r) {
        listener = r;
    }

    private static void notifyChanged() {
        Runnable r = listener;
        if (r != null) r.run();
    }

    public static synchronized boolean isRecording() { return recording; }
    public static synchronized List<DemoStep> getCapturedSteps() { return new ArrayList<>(captured); }

    public static synchronized void startRecording(String title) {
        currentTitle = (title == null || title.trim().isEmpty()) ? "Recorded Playbook" : title.trim();
        captured.clear();
        recording = true;
        notifyChanged();
    }

    public static synchronized void recordEvent(String pkg, String action, String label, String text) {
        if (!recording) return;
        if ("com.suvo.aiko".equals(pkg)) return;
        captured.add(new DemoStep(
            pkg == null ? "" : pkg,
            action == null ? "CLICK" : action,
            label == null ? "Element" : label,
            text == null ? "" : text,
            System.currentTimeMillis()
        ));
        notifyChanged();
    }

    public static synchronized DemoPlaybook stopAndSave(String overrideTitle) {
        recording = false;
        if (captured.isEmpty()) {
            notifyChanged();
            return null;
        }
        String finalTitle = (overrideTitle != null && !overrideTitle.trim().isEmpty())
            ? overrideTitle.trim() : currentTitle;
        DemoPlaybook pb = new DemoPlaybook(
            "pb_" + UUID.randomUUID().toString().substring(0, 8),
            finalTitle,
            new ArrayList<>(captured),
            System.currentTimeMillis()
        );
        captured.clear();
        AikoStorage.get().addPlaybook(pb);
        notifyChanged();
        return pb;
    }

    public static synchronized void cancelRecording() {
        recording = false;
        captured.clear();
        notifyChanged();
    }
}
