package com.suvo.aiko.phoneuse;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Rect;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import com.suvo.aiko.nativebridge.AikoNativeEngine;
import java.util.ArrayList;
import java.util.List;

public final class AikoAccessibilityService extends AccessibilityService {

    private static volatile AikoAccessibilityService instance;
    private static volatile boolean demoRecording = false;
    private static final List<String> demoSteps = new ArrayList<>();

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!demoRecording || event == null) return;
        int type = event.getEventType();
        String pkg = event.getPackageName() != null ? event.getPackageName().toString() : "unknown";
        if (type == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            String label = event.getText() != null && !event.getText().isEmpty()
                ? event.getText().get(0).toString()
                : String.valueOf(event.getContentDescription());
            synchronized (demoSteps) {
                demoSteps.add("Tap \"" + label + "\" in " + pkg);
            }
        } else if (type == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) {
            synchronized (demoSteps) {
                demoSteps.add("Type text in " + pkg);
            }
        } else if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            synchronized (demoSteps) {
                demoSteps.add("Scroll in " + pkg);
            }
        }
    }

    public static boolean isConnected() {
        return instance != null;
    }

    public static void startDemoRecording() {
        synchronized (demoSteps) {
            demoSteps.clear();
        }
        demoRecording = true;
    }

    public static String stopDemoRecordingAsMarkdown() {
        demoRecording = false;
        StringBuilder sb = new StringBuilder();
        synchronized (demoSteps) {
            if (demoSteps.isEmpty()) {
                return "No interactions were recorded during the demo.";
            }
            for (int i = 0; i < demoSteps.size(); i++) {
                sb.append(i + 1).append(". ").append(demoSteps.get(i)).append("\n");
            }
        }
        return sb.toString();
    }

    public static boolean isDemoRecording() {
        return demoRecording;
    }

    public static String capturePrunedTree(int displayId, int maxNodes) {
        AikoAccessibilityService svc = instance;
        if (svc == null) return "";

        StringBuilder raw = new StringBuilder();
        List<AccessibilityWindowInfo> windows = svc.getWindows();
        if (windows != null && !windows.isEmpty()) {
            for (AccessibilityWindowInfo win : windows) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && displayId >= 0) {
                    if (win.getDisplayId() != displayId) continue;
                }
                AccessibilityNodeInfo root = win.getRoot();
                if (root != null) {
                    dumpNode(root, raw, 0);
                }
            }
        } else {
            AccessibilityNodeInfo root = svc.getRootInActiveWindow();
            if (root != null) {
                dumpNode(root, raw, 0);
            }
        }

        DisplayMetrics dm = svc.getResources().getDisplayMetrics();
        return AikoNativeEngine.pruneA11yTree(raw.toString(), dm.widthPixels, dm.heightPixels, maxNodes);
    }

    private static void dumpNode(AccessibilityNodeInfo node, StringBuilder out, int depth) {
        if (node == null || depth > 28) return;
        Rect r = new Rect();
        node.getBoundsInScreen(r);

        out.append(safe(node.getClassName())).append('\t')
            .append(safe(node.getText())).append('\t')
            .append(safe(node.getContentDescription())).append('\t')
            .append(safe(node.getViewIdResourceName())).append('\t')
            .append(r.left).append('\t')
            .append(r.top).append('\t')
            .append(r.right).append('\t')
            .append(r.bottom).append('\t')
            .append(node.isClickable() ? '1' : '0').append('\t')
            .append(node.isEditable() ? '1' : '0').append('\t')
            .append(node.isScrollable() ? '1' : '0').append('\t')
            .append(node.isCheckable() ? '1' : '0').append('\t')
            .append(node.isChecked() ? '1' : '0').append('\t')
            .append(node.isVisibleToUser() ? '1' : '0').append('\n');

        int count = node.getChildCount();
        for (int i = 0; i < count; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                dumpNode(child, out, depth + 1);
            }
        }
    }

    private static String safe(CharSequence cs) {
        if (cs == null) return "";
        return cs.toString().replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }
}
