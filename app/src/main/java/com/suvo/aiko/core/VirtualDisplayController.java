package com.suvo.aiko.core;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.PixelFormat;
import android.graphics.SurfaceTexture;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.util.Base64;
import android.view.Surface;
import rikka.shizuku.Shizuku;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class VirtualDisplayController {
    public static final int VD_WIDTH = 720;
    public static final int VD_HEIGHT = 1280;
    public static final int VD_DPI = 320;

    private static volatile VirtualDisplayController instance;
    private VirtualDisplay activeDisplay;
    private Surface activeSurface;
    private SurfaceTexture fallbackTexture;
    private ImageReader frameReader;
    private boolean previewAttached = false;
    private byte[] lastFrameBytes;
    private int activeDisplayId = -1;
    private String lastLaunchedPkg = "";
    private final ExecutorService shellExecutor = Executors.newSingleThreadExecutor();

    public static synchronized VirtualDisplayController get() {
        if (instance == null) instance = new VirtualDisplayController();
        return instance;
    }

    private VirtualDisplayController() {}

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

    public synchronized int ensureVirtualDisplay(Context ctx) {
        if (activeDisplay != null && activeDisplayId > 0) return activeDisplayId;
        DisplayManager dm = (DisplayManager) ctx.getSystemService(Context.DISPLAY_SERVICE);
        if (dm == null) return -1;
        if (activeSurface == null) {
            frameReader = ImageReader.newInstance(VD_WIDTH, VD_HEIGHT, PixelFormat.RGBA_8888, 2);
            activeSurface = frameReader.getSurface();
            previewAttached = false;
        }
        activeDisplay = dm.createVirtualDisplay(
            "AikoVirtualDisplay",
            VD_WIDTH, VD_HEIGHT, VD_DPI,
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
        previewAttached = true;
        if (activeDisplay == null) {
            activeSurface = previewSurface;
            ensureVirtualDisplay(ctx);
        } else {
            activeDisplay.setSurface(previewSurface);
            activeSurface = previewSurface;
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
        // Fallback when live TextureView preview owns the VirtualDisplay surface: capture via Shizuku screencap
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

    public String launchAppOnVirtualDisplay(Context ctx, String packageName) {
        int displayId = ensureVirtualDisplay(ctx);
        if (displayId <= 0) return "Could not create Virtual Display";
        lastLaunchedPkg = packageName;
        if (isShizukuReady()) {
            String amCmd = "am start --display " + displayId + " $(cmd package resolve-activity --brief " + packageName + " | tail -n 1)";
            String out = runShellViaShizuku(amCmd);
            AikoStorage.get().recordAudit("VirtualDisplay", "LAUNCH_APP", packageName + " on display #" + displayId, "EXECUTED");
            return "Launched " + packageName + " on Virtual Display #" + displayId + (out.isEmpty() ? "" : " (" + out + ")");
        }
        AikoStorage.get().recordAudit("VirtualDisplay", "LAUNCH_APP", packageName, "SHIZUKU_REQUIRED");
        return "Virtual Display #" + displayId + " created. Grant Shizuku permission for background app injection.";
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
        int d = activeDisplayId > 0 ? activeDisplayId : 0;
        String safe = text.replace(" ", "%s").replace("\"", "");
        String cmd = "input -d " + d + " text \"" + safe + "\"";
        if (!isShizukuReady()) return "Shizuku required for: " + cmd;
        String out = runShellViaShizuku(cmd);
        AikoStorage.get().recordAudit("VirtualDisplay", "TYPE_TEXT", text.length() + " chars", "EXECUTED");
        return out.isEmpty() ? "Typed text on display #" + d : out;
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
