package com.suvo.aiko.core;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Rect;
import android.os.Build;
import android.util.SparseArray;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.List;

public class AikoAccessibilityService extends AccessibilityService {
    private static volatile AikoAccessibilityService activeInstance = null;

    public static boolean isConnected() {
        return activeInstance != null;
    }

    /**
     * Resolves the active AccessibilityNodeInfo root on the Virtual Display first (Android 11+
     * multi-display API) so background Phone-Use inspects the Virtual Display app rather than
     * the user's foreground screen; falls back to Display 0 active window if no VD window exists.
     */
    private static AccessibilityNodeInfo resolveTargetRoot(AikoAccessibilityService svc) {
        if (svc == null) return null;
        int vdId = VirtualDisplayController.get().getActiveDisplayId();
        if (vdId > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                SparseArray<List<AccessibilityWindowInfo>> all = svc.getWindowsOnAllDisplays();
                List<AccessibilityWindowInfo> vdWindows = all != null ? all.get(vdId) : null;
                if (vdWindows != null && !vdWindows.isEmpty()) {
                    for (int i = vdWindows.size() - 1; i >= 0; i--) {
                        AccessibilityWindowInfo w = vdWindows.get(i);
                        if (w != null && w.getType() == AccessibilityWindowInfo.TYPE_APPLICATION) {
                            AccessibilityNodeInfo root = w.getRoot();
                            if (root != null) return root;
                        }
                    }
                    AccessibilityNodeInfo fallback = vdWindows.get(vdWindows.size() - 1).getRoot();
                    if (fallback != null) return fallback;
                }
            } catch (Throwable ignored) {}
        }
        return svc.getRootInActiveWindow();
    }

    public static String capturePrunedUiTree(int maxNodes) {
        AikoAccessibilityService svc = activeInstance;
        if (svc == null) return "";
        AccessibilityNodeInfo root = resolveTargetRoot(svc);
        if (root == null) return "";
        StringBuilder raw = new StringBuilder();
        dumpNode(root, raw, 0);
        return AikoNativeCore.pruneAccessibilityTree(raw.toString(), maxNodes);
    }

    public static int[] findNodeCenter(String query) {
        AikoAccessibilityService svc = activeInstance;
        if (svc == null || query == null || query.trim().isEmpty()) return null;
        AccessibilityNodeInfo root = resolveTargetRoot(svc);
        if (root == null) return null;
        String needle = query.trim().toLowerCase();
        AccessibilityNodeInfo match = findFirstMatching(root, needle, 0);
        if (match == null) return null;
        Rect r = new Rect();
        match.getBoundsInScreen(r);
        return new int[]{(r.left + r.right) / 2, (r.top + r.bottom) / 2};
    }

    public static String findAndClick(String query) {
        AikoAccessibilityService svc = activeInstance;
        if (svc == null) return "Accessibility Service not connected";
        AccessibilityNodeInfo root = resolveTargetRoot(svc);
        if (root == null) return "Active window root unavailable";
        String needle = query == null ? "" : query.trim().toLowerCase();
        if (needle.isEmpty()) return "Empty target query";
        AccessibilityNodeInfo match = findFirstMatching(root, needle, 0);
        if (match == null) return "Element not found: " + query;
        AccessibilityNodeInfo target = match;
        while (target != null && !target.isClickable()) {
            target = target.getParent();
        }
        if (target != null && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return "Clicked element via Accessibility: " + query;
        }
        Rect r = new Rect();
        match.getBoundsInScreen(r);
        return VirtualDisplayController.get().dispatchTap((r.left + r.right) / 2, (r.top + r.bottom) / 2);
    }

    private static AccessibilityNodeInfo findFirstMatching(AccessibilityNodeInfo node, String needle, int depth) {
        if (node == null || depth > 16) return null;
        CharSequence t = node.getText();
        CharSequence d = node.getContentDescription();
        String id = node.getViewIdResourceName();
        if ((t != null && t.toString().toLowerCase().contains(needle)) ||
            (d != null && d.toString().toLowerCase().contains(needle)) ||
            (id != null && id.toLowerCase().contains(needle))) {
            return node;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo found = findFirstMatching(node.getChild(i), needle, depth + 1);
            if (found != null) return found;
        }
        return null;
    }

    private static void dumpNode(AccessibilityNodeInfo node, StringBuilder sb, int depth) {
        if (node == null || depth > 14) return;
        Rect r = new Rect();
        node.getBoundsInScreen(r);
        CharSequence text = node.getText();
        CharSequence desc = node.getContentDescription();
        sb.append("cls=").append(node.getClassName())
          .append(" click=").append(node.isClickable() ? "1" : "0")
          .append(" edit=").append(node.isEditable() ? "1" : "0")
          .append(" bounds=[").append(r.left).append(",").append(r.top).append(",").append(r.right).append(",").append(r.bottom).append("]");
        if (text != null && text.length() > 0) sb.append(" text=").append(text);
        if (desc != null && desc.length() > 0) sb.append(" desc=").append(desc);
        sb.append('\n');
        for (int i = 0; i < node.getChildCount(); i++) {
            dumpNode(node.getChild(i), sb, depth + 1);
        }
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        activeInstance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || !TeachByDemoEngine.isRecording()) return;
        int type = event.getEventType();
        if (type != AccessibilityEvent.TYPE_VIEW_CLICKED && type != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) {
            return;
        }
        String pkg = event.getPackageName() != null ? event.getPackageName().toString() : "";
        String action = (type == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) ? "TYPE" : "CLICK";
        String label = event.getContentDescription() != null ? event.getContentDescription().toString() : "";
        String text = (event.getText() != null && !event.getText().isEmpty())
            ? String.valueOf(event.getText().get(0)) : "";
        if (label.isEmpty()) label = text.isEmpty() ? "UI Element" : text;
        TeachByDemoEngine.recordEvent(pkg, action, label, action.equals("TYPE") ? text : "");
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        activeInstance = null;
        super.onDestroy();
    }
}
