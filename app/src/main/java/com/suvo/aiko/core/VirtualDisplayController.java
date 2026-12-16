package com.suvo.aiko.core;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.PixelFormat;
import android.graphics.SurfaceTexture;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.Surface;
import rikka.shizuku.Shizuku;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class VirtualDisplayController {
    public static final int VD_WIDTH = 720;
    public static final int VD_HEIGHT = 1280;
    public static final int VD_DPI = 280;

    private static volatile VirtualDisplayController instance;
    private VirtualDisplay activeDisplay;
    private Surface activeSurface;
    private SurfaceTexture fallbackTexture;
    private ImageReader frameReader;
    private boolean previewAttached = false;
    private boolean isLandscape = false;
    private int currentWidth = VD_WIDTH;
    private int currentHeight = VD_HEIGHT;
    private byte[] lastFrameBytes;
    private int activeDisplayId = -1;
    private String lastLaunchedPkg = "";
    private boolean shizukuListenersRegistered = false;
    private final CopyOnWriteArrayList<Runnable> shizukuCallbacks = new CopyOnWriteArrayList<>();
    private final ExecutorService shellExecutor = Executors.newSingleThreadExecutor();

    private final Shizuku.OnBinderReceivedListener binderReceivedListener = this::notifyShizukuStateChanged;
    private final Shizuku.OnBinderDeadListener binderDeadListener = this::notifyShizukuStateChanged;
    private final Shizuku.OnRequestPermissionResultListener permissionResultListener =
        (requestCode, grantResult) -> notifyShizukuStateChanged();

    public static synchronized VirtualDisplayController get() {
        if (instance == null) instance = new VirtualDisplayController();
        return instance;
    }

    private VirtualDisplayController() {
        ensureShizukuListeners();
    }

    private synchronized void ensureShizukuListeners() {
        if (shizukuListenersRegistered) return;
        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener);
            Shizuku.addBinderDeadListener(binderDeadListener);
            Shizuku.addRequestPermissionResultListener(permissionResultListener);
            shizukuListenersRegistered = true;
        } catch (Throwable ignored) {}
    }

    public void addShizukuStateListener(Runnable callback) {
        ensureShizukuListeners();
        if (callback != null && !shizukuCallbacks.contains(callback)) {
            shizukuCallbacks.add(callback);
        }
    }

    public void removeShizukuStateListener(Runnable callback) {
        shizukuCallbacks.remove(callback);
    }

    private void notifyShizukuStateChanged() {
        for (Runnable r : shizukuCallbacks) {
            try { r.run(); } catch (Throwable ignored) {}
        }
    }

    public boolean isShizukuReady() {
        try {
            return Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public boolean isShizukuBinderAlive() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public void requestShizukuPermission(int requestCode) {
        try {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(requestCode);
            }
        } catch (Throwable ignored) {}
    }

    public synchronized boolean isLandscape() { return isLandscape; }
    public synchronized int getCurrentWidth() { return currentWidth; }
    public synchronized int getCurrentHeight() { return currentHeight; }

    public synchronized String toggleOrientation() {
        isLandscape = !isLandscape;
        currentWidth = isLandscape ? VD_HEIGHT : VD_WIDTH;
        currentHeight = isLandscape ? VD_WIDTH : VD_HEIGHT;
        if (activeDisplay != null) {
            try {
                activeDisplay.resize(currentWidth, currentHeight, VD_DPI);
                if (!previewAttached) {
                    if (frameReader != null) {
                        try { frameReader.close(); } catch (Throwable ignored) {}
                    }
                    frameReader = ImageReader.newInstance(currentWidth, currentHeight, PixelFormat.RGBA_8888, 2);
                    activeSurface = frameReader.getSurface();
                    activeDisplay.setSurface(activeSurface);
                }
            } catch (Throwable ignored) {}
        }
        return (isLandscape ? "Landscape (" : "Portrait (") + currentWidth + "x" + currentHeight + ")";
    }

    public synchronized int ensureVirtualDisplay(Context ctx) {
        if (activeDisplay != null && activeDisplayId > 0) return activeDisplayId;
        DisplayManager dm = (DisplayManager) ctx.getSystemService(Context.DISPLAY_SERVICE);
        if (dm == null) return -1;
        if (activeSurface == null) {
            frameReader = ImageReader.newInstance(currentWidth, currentHeight, PixelFormat.RGBA_8888, 2);
            activeSurface = frameReader.getSurface();
            previewAttached = false;
        }
        activeDisplay = dm.createVirtualDisplay(
            "AikoVirtualDisplay",
            currentWidth, currentHeight, VD_DPI,
            activeSurface,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC | DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
        );
        if (activeDisplay != null && activeDisplay.getDisplay() != null) {
            activeDisplayId = activeDisplay.getDisplay().getDisplayId();
        }
        return activeDisplayId;
    }

    public synchronized void attachPreviewSurface(Context ctx, Surface previewSurface) {
        if (previewSurface == null || !previewSurface.isValid()) return;
        Surface oldPreview = previewAttached ? activeSurface : null;
        previewAttached = true;
        if (activeDisplay == null) {
            activeSurface = previewSurface;
            ensureVirtualDisplay(ctx);
        } else {
            activeDisplay.setSurface(previewSurface);
            activeSurface = previewSurface;
            try { activeDisplay.resize(currentWidth, currentHeight, VD_DPI); } catch (Throwable ignored) {}
        }
        if (oldPreview != null && oldPreview != previewSurface) {
            try { oldPreview.release(); } catch (Throwable ignored) {}
        }
    }

    public synchronized void detachPreviewSurface() {
        previewAttached = false;
        if (activeDisplay != null && frameReader != null) {
            activeDisplay.setSurface(frameReader.getSurface());
            activeSurface = frameReader.getSurface();
        }
    }

    public synchronized float measureFrameChangeRatio() {
        byte[] current = null;
        if (!previewAttached && frameReader != null) {
            try (Image img = frameReader.acquireLatestImage()) {
                if (img != null && img.getPlanes().length > 0) {
                    ByteBuffer buf = img.getPlanes()[0].getBuffer();
                    current = new byte[Math.min(buf.remaining(), 65536)];
                    buf.get(current);
                }
            } catch (Throwable ignored) {}
        }
        if (current == null && isShizukuReady()) {
            Bitmap bmp = captureBitmapViaShizuku();
            if (bmp != null) {
                Bitmap small = Bitmap.createScaledBitmap(bmp, 90, 160, true);
                ByteBuffer bb = ByteBuffer.allocate(small.getByteCount());
                small.copyPixelsToBuffer(bb);
                current = bb.array();
                small.recycle();
                bmp.recycle();
            }
        }
        if (current == null) return 0f;
        float diff = (lastFrameBytes != null && lastFrameBytes.length == current.length)
            ? AikoNativeCore.computeRgbaFrameDiff(lastFrameBytes, current)
            : 1.0f;
        lastFrameBytes = current;
        return diff;
    }

    /**
     * Captures the active Virtual Display (or main screen fallback) as a compact base64 JPEG
     * for multimodal Vision LLMs (Gemini, GPT-4o, Claude).
     */
    public synchronized String captureScreenBase64Jpeg(Context ctx) {
        Bitmap bmp = null;
        if (!previewAttached && frameReader != null) {
            try (Image img = frameReader.acquireLatestImage()) {
                if (img != null && img.getPlanes().length > 0) {
                    Image.Plane plane = img.getPlanes()[0];
                    ByteBuffer buffer = plane.getBuffer();
                    int pixelStride = plane.getPixelStride();
                    int rowStride = plane.getRowStride();
                    int rowPadding = rowStride - pixelStride * img.getWidth();
                    Bitmap raw = Bitmap.createBitmap(
                        img.getWidth() + rowPadding / pixelStride,
                        img.getHeight(),
                        Bitmap.Config.ARGB_8888
                    );
                    raw.copyPixelsFromBuffer(buffer);
                    bmp = Bitmap.createBitmap(raw, 0, 0, img.getWidth(), img.getHeight());
                    if (raw != bmp) raw.recycle();
                }
            } catch (Throwable ignored) {}
        }
        if (bmp == null && isShizukuReady()) {
            bmp = captureBitmapViaShizuku();
        }
        if (bmp == null) return "";
        try {
            int targetW = 540;
            int targetH = Math.max(1, (int) ((long) bmp.getHeight() * targetW / Math.max(1, bmp.getWidth())));
            Bitmap scaled = Bitmap.createScaledBitmap(bmp, targetW, targetH, true);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG, 72, baos);
            scaled.recycle();
            bmp.recycle();
            AikoStorage.get().recordAudit("VirtualDisplay", "CAPTURE_VISION", targetW + "x" + targetH + " JPEG", "EXECUTED");
            return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
        } catch (Throwable ignored) {
            bmp.recycle();
            return "";
        }
    }

    private Bitmap captureBitmapViaShizuku() {
        try {
            int d = activeDisplayId > 0 ? activeDisplayId : 0;
            String cmd = d > 0 ? ("screencap -d " + d + " -p") : "screencap -p";
            byte[] pngBytes = runShellBytesViaShizuku(cmd);
            if (pngBytes == null || pngBytes.length < 64) {
                if (d > 0) pngBytes = runShellBytesViaShizuku("screencap -p");
            }
            if (pngBytes == null || pngBytes.length < 64) return null;
            return BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.length);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public synchronized int getActiveDisplayId() { return activeDisplayId; }
    public synchronized String getLastLaunchedPkg() { return lastLaunchedPkg; }

    public synchronized void releaseVirtualDisplay() {
        if (activeDisplay != null) { activeDisplay.release(); activeDisplay = null; }
        if (frameReader != null) { frameReader.close(); frameReader = null; }
        if (fallbackTexture != null) { fallbackTexture.release(); fallbackTexture = null; }
        activeSurface = null;
        previewAttached = false;
        lastFrameBytes = null;
        activeDisplayId = -1;
        lastLaunchedPkg = "";
    }

    /**
     * Multi-strategy app launcher targeting the isolated Virtual Display:
     * 1. PackageManager.getLaunchIntentForPackage -> exact ComponentName (`am start --display <id> -n <comp>`)
     * 2. Shell `cmd package resolve-activity --brief <pkg>` -> `am start --display <id>`
     * 3. Fallback `monkey -p <pkg> -c android.intent.category.LAUNCHER 1`
     */
    public String launchAppOnVirtualDisplay(Context ctx, String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) return "Missing package name.";
        String pkg = packageName.trim();
        int displayId = ensureVirtualDisplay(ctx);
        if (displayId <= 0) return "Could not create Virtual Display";
        lastLaunchedPkg = pkg;
        if (!isShizukuReady()) {
            AikoStorage.get().recordAudit("VirtualDisplay", "LAUNCH_APP", pkg, "SHIZUKU_REQUIRED");
            return "Virtual Display #" + displayId + " created. Grant Shizuku permission for background app injection.";
        }
        String component = null;
        try {
            if (ctx != null) {
                Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch != null && launch.getComponent() != null) {
                    ComponentName cn = launch.getComponent();
                    component = cn.flattenToShortString();
                }
            }
        } catch (Throwable ignored) {}

        String targetComp = component;
        if (targetComp == null || targetComp.isEmpty()) {
            String resolved = runShellViaShizuku("cmd package resolve-activity --brief " + shellQuote(pkg) + " | tail -n 1");
            if (resolved != null && resolved.contains("/")) targetComp = resolved.trim();
        }
        String out;
        if (targetComp != null && !targetComp.isEmpty()) {
            out = runShellViaShizuku("am start --display " + displayId + " -f 0x10008000 -n " + shellQuote(targetComp));
            if (out != null && (out.contains("Error") || out.contains("Exception") || out.contains("SecurityException"))) {
                // Retry without --display fallback if OEM blocks untrusted virtual display
                String retry = runShellViaShizuku("am start --display " + displayId + " -n " + shellQuote(targetComp));
                if (retry != null && !retry.contains("Error") && !retry.contains("Exception")) {
                    out = retry;
                } else {
                    AikoStorage.get().recordAudit("VirtualDisplay", "LAUNCH_APP", pkg + " -> " + out, "FAILED");
                    return "Virtual Display #" + displayId + " launch failed: " + out;
                }
            }
        } else {
            out = runShellViaShizuku("monkey -p " + shellQuote(pkg) + " -c android.intent.category.LAUNCHER 1");
        }
        AikoStorage.get().recordAudit("VirtualDisplay", "LAUNCH_APP", pkg + " on display #" + displayId, "EXECUTED");
        return "Launched " + pkg + " on Virtual Display #" + displayId + (out == null || out.isEmpty() ? "" : " (" + out + ")");
    }

    public String dispatchTap(int x, int y) {
        int d = activeDisplayId > 0 ? activeDisplayId : 0;
        String cmd = "input -d " + d + " tap " + x + " " + y;
        if (!isShizukuReady()) return "Shizuku required for: " + cmd;
        String out = runShellViaShizuku(cmd);
        AikoStorage.get().recordAudit("VirtualDisplay", "TAP", "(" + x + "," + y + ") display #" + d, "EXECUTED");
        return out.isEmpty() ? "Tapped (" + x + ", " + y + ") on display #" + d : out;
    }

    public String dispatchSwipe(int x1, int y1, int x2, int y2, int durationMs) {
        int d = activeDisplayId > 0 ? activeDisplayId : 0;
        String cmd = "input -d " + d + " swipe " + x1 + " " + y1 + " " + x2 + " " + y2 + " " + Math.max(80, durationMs);
        if (!isShizukuReady()) return "Shizuku required for: " + cmd;
        String out = runShellViaShizuku(cmd);
        AikoStorage.get().recordAudit("VirtualDisplay", "SWIPE", "(" + x1 + "," + y1 + ")->(" + x2 + "," + y2 + ")", "EXECUTED");
        return out.isEmpty() ? "Swiped on display #" + d : out;
    }

    public String dispatchText(String text) {
        return dispatchText(null, text);
    }

    /**
     * Unicode-safe text input:
     * 1. If text contains non-ASCII (Hindi/Bengali/Emoji) or newlines: tries Accessibility ACTION_SET_TEXT first,
     *    then sets clipboard via ClipboardManager + sends KEYCODE_PASTE (279) on the Virtual Display.
     * 2. For pure printable ASCII: properly shell-escapes metacharacters and sends `input -d <d> text`.
     */
    public String dispatchText(Context ctx, String text) {
        if (text == null) return "Empty text";
        int d = activeDisplayId > 0 ? activeDisplayId : 0;
        boolean pureAscii = isPureSingleLineAscii(text);
        if (!pureAscii) {
            if (AikoAccessibilityService.isConnected()) {
                String accRes = AikoAccessibilityService.findAndSetText("", text);
                if (accRes.startsWith("Set text")) {
                    AikoStorage.get().recordAudit("VirtualDisplay", "TYPE_UNICODE_A11Y", text.length() + " chars", "EXECUTED");
                    return accRes;
                }
            }
            if (ctx != null && isShizukuReady()) {
                if (setClipboardSync(ctx, text)) {
                    runShellViaShizuku("input -d " + d + " keyevent 279");
                    AikoStorage.get().recordAudit("VirtualDisplay", "TYPE_UNICODE_PASTE", text.length() + " chars", "EXECUTED");
                    return "Pasted Unicode text (" + text.length() + " chars) on display #" + d;
                }
            }
        }
        if (!isShizukuReady()) return "Shizuku required to type text on display #" + d;
        String escaped = escapeForAndroidInputText(text);
        String out = runShellViaShizuku("input -d " + d + " text " + shellQuote(escaped));
        AikoStorage.get().recordAudit("VirtualDisplay", "TYPE_TEXT", text.length() + " chars", "EXECUTED");
        return out.isEmpty() ? "Typed text on display #" + d : out;
    }

    private boolean isPureSingleLineAscii(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c > 0x7E) return false;
        }
        return true;
    }

    private String escapeForAndroidInputText(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ') sb.append("%s");
            else if (c == '\\' || c == '"' || c == '\'' || c == '$' || c == '`'
                || c == '&' || c == ';' || c == '|' || c == '(' || c == ')'
                || c == '<' || c == '>' || c == '*' || c == '?') {
                sb.append('\\').append(c);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private String shellQuote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    private boolean setClipboardSync(Context ctx, String text) {
        try {
            CountDownLatch latch = new CountDownLatch(1);
            final boolean[] ok = new boolean[]{false};
            new Handler(Looper.getMainLooper()).post(() -> {
                try {
                    ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("aiko_input", text));
                        ok[0] = true;
                    }
                } catch (Throwable ignored) {} finally {
                    latch.countDown();
                }
            });
            latch.await(2, TimeUnit.SECONDS);
            return ok[0];
        } catch (Throwable ignored) {
            return false;
        }
    }

    public String dispatchLongPress(int x, int y, int durationMs) {
        return dispatchSwipe(x, y, x, y, Math.max(600, durationMs));
    }

    public String waitForScreenSettle(int timeoutMs) {
        long deadline = System.currentTimeMillis() + Math.max(400, timeoutMs);
        float lastDiff = 0f;
        while (System.currentTimeMillis() < deadline) {
            try { Thread.sleep(220); } catch (InterruptedException e) { break; }
            lastDiff = measureFrameChangeRatio();
            if (lastDiff < 0.02f) {
                return "Screen settled (RGBA delta=" + String.format("%.3f", lastDiff) + ")";
            }
        }
        return "Screen wait elapsed (last RGBA delta=" + String.format("%.3f", lastDiff) + ")";
    }

    public String dispatchKeyEvent(int keyCode) {
        int d = activeDisplayId > 0 ? activeDisplayId : 0;
        String cmd = "input -d " + d + " keyevent " + keyCode;
        if (!isShizukuReady()) return "Shizuku required for: " + cmd;
        String out = runShellViaShizuku(cmd);
        AikoStorage.get().recordAudit("VirtualDisplay", "KEYEVENT", "code=" + keyCode, "EXECUTED");
        return out.isEmpty() ? "Sent keyevent " + keyCode + " on display #" + d : out;
    }

    public void dispatchTapAsync(int x, int y) {
        shellExecutor.execute(() -> dispatchTap(x, y));
    }

    public void dispatchSwipeAsync(int x1, int y1, int x2, int y2, int durationMs) {
        shellExecutor.execute(() -> dispatchSwipe(x1, y1, x2, y2, durationMs));
    }

    public void dispatchKeyEventAsync(int keyCode) {
        shellExecutor.execute(() -> dispatchKeyEvent(keyCode));
    }

    public String runShizukuShell(String command) {
        try {
            java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod(
                "newProcess", String[].class, String[].class, String.class
            );
            m.setAccessible(true);
            Process proc = (Process) m.invoke(null, new String[]{"sh", "-c", command}, null, null);
            if (proc == null) return "Failed to start Shizuku shell process";
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
                String line;
                int count = 0;
                while ((line = br.readLine()) != null && count < 400) {
                    sb.append(line).append('\n');
                    count++;
                }
            }
            proc.waitFor(15, TimeUnit.SECONDS);
            return sb.toString().trim();
        } catch (Throwable t) {
            return "Shizuku shell error: " + t.getMessage();
        }
    }

    private String runShellViaShizuku(String command) {
        try {
            java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod(
                "newProcess", String[].class, String[].class, String.class
            );
            m.setAccessible(true);
            Process proc = (Process) m.invoke(null, new String[]{"sh", "-c", command}, null, null);
            if (proc == null) return "Failed to start shell process";
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append(' ');
            }
            proc.waitFor();
            return sb.toString().trim();
        } catch (Throwable t) {
            return "Shell error: " + t.getMessage();
        }
    }

    private byte[] runShellBytesViaShizuku(String command) {
        try {
            java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod(
                "newProcess", String[].class, String[].class, String.class
            );
            m.setAccessible(true);
            Process proc = (Process) m.invoke(null, new String[]{"sh", "-c", command}, null, null);
            if (proc == null) return null;
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (InputStream is = proc.getInputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) > 0) baos.write(buf, 0, n);
            }
            proc.waitFor();
            return baos.toByteArray();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
