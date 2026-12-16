package com.suvo.aiko.core;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.PixelFormat;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

public class FloatingPreviewService extends Service {
    public static final String EXTRA_STATUS = "status_text";
    private static final String CHANNEL_ID = "aiko_floating_preview";
    private static volatile boolean running = false;
    private static volatile Runnable stateListener = null;

    public static void setStateListener(Runnable r) { stateListener = r; }
    private static void notifyState() { Runnable r = stateListener; if (r != null) r.run(); }

    private WindowManager wm;
    private View overlayView;
    private boolean minimized = false;

    public static boolean isRunning() {
        return running;
    }

    public static boolean start(Context ctx, String statusText) {
        if (!Settings.canDrawOverlays(ctx)) return false;
        Intent i = new Intent(ctx, FloatingPreviewService.class);
        i.putExtra(EXTRA_STATUS, statusText);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.startForegroundService(i);
        } else {
            ctx.startService(i);
        }
        return true;
    }

    public static void stop(Context ctx) {
        ctx.stopService(new Intent(ctx, FloatingPreviewService.class));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        running = true;
        notifyState();
        startForegroundNotification();
        String label = intent != null && intent.hasExtra(EXTRA_STATUS)
            ? intent.getStringExtra(EXTRA_STATUS)
            : "Aiko Virtual Display";
        showPipOverlay(label);
        return START_STICKY;
    }

    private void startForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, "Aiko Virtual Display PiP", NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
            Notification n = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Aiko Virtual Display PiP")
                .setContentText("Floating Phone-Use takeover preview is active")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(4041, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(4041, n);
            }
        }
    }

    private void showPipOverlay(String label) {
        if (!Settings.canDrawOverlays(this) || overlayView != null) return;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (wm == null) return;

        float density = getResources().getDisplayMetrics().density;
        VirtualDisplayController vdRef = VirtualDisplayController.get();
        int vdW = Math.max(1, vdRef.getCurrentWidth());
        int vdH = Math.max(1, vdRef.getCurrentHeight());
        boolean land = vdW > vdH;
        int pipW = (int) ((land ? 288 : 180) * density);
        int pipH = Math.max(1, (int) Math.round((double) pipW * vdH / vdW));

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#EB0D1017"));
        bg.setCornerRadius(18 * density);
        bg.setStroke((int) (1.2f * density), Color.parseColor("#5560A5FA"));
        container.setBackground(bg);
        container.setClipToOutline(true);

        // Top drag header + minimize pill button + close button
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setPadding((int) (10 * density), (int) (6 * density), (int) (10 * density), (int) (6 * density));
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("● " + label);
        title.setTextColor(Color.WHITE);
        title.setTextSize(11f);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(title);

        TextView minBtn = new TextView(this);
        minBtn.setText("—");
        minBtn.setTextColor(Color.parseColor("#94A3B8"));
        minBtn.setTextSize(13f);
        minBtn.setPadding((int) (8 * density), 0, (int) (8 * density), 0);
        header.addView(minBtn);

        TextView closeBtn = new TextView(this);
        closeBtn.setText("✕");
        closeBtn.setTextColor(Color.parseColor("#F87171"));
        closeBtn.setTextSize(13f);
        closeBtn.setPadding((int) (6 * density), 0, (int) (2 * density), 0);
        closeBtn.setOnClickListener(v -> stopSelf());
        header.addView(closeBtn);
        container.addView(header);

        // Live Virtual Display TextureView mirror with both tap AND swipe forwarding
        TextureView tv = new TextureView(this);
        tv.setOpaque(false);
        tv.setLayoutParams(new LinearLayout.LayoutParams(pipW, pipH));
        VirtualDisplayController vd = VirtualDisplayController.get();
        tv.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
                st.setDefaultBufferSize(vd.getCurrentWidth(), vd.getCurrentHeight());
                tv.setTransform(new Matrix());
                vd.attachPreviewSurface(FloatingPreviewService.this, new Surface(st));
            }
            @Override
            public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {
                st.setDefaultBufferSize(vd.getCurrentWidth(), vd.getCurrentHeight());
                tv.setTransform(new Matrix());
            }
            @Override
            public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
                vd.detachPreviewSurface();
                return true;
            }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture st) {}
        });
        tv.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            long downTime;
            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                if (v.getWidth() <= 0 || v.getHeight() <= 0) return true;
                if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                    downX = ev.getX();
                    downY = ev.getY();
                    downTime = System.currentTimeMillis();
                } else if (ev.getAction() == MotionEvent.ACTION_UP) {
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    int x1 = (int) ((downX / v.getWidth()) * vd.getCurrentWidth());
                    int y1 = (int) ((downY / v.getHeight()) * vd.getCurrentHeight());
                    int x2 = (int) ((ev.getX() / v.getWidth()) * vd.getCurrentWidth());
                    int y2 = (int) ((ev.getY() / v.getHeight()) * vd.getCurrentHeight());
                    if (Math.hypot(dx, dy) < 18f) {
                        vd.dispatchTapAsync(x2, y2);
                    } else {
                        int dur = (int) Math.max(120, Math.min(800, System.currentTimeMillis() - downTime));
                        vd.dispatchSwipeAsync(x1, y1, x2, y2, dur);
                    }
                }
                return true;
            }
        });
        container.addView(tv);

        // Bottom nav controls (Back / Home)
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, (int) (6 * density), 0, (int) (6 * density));

        TextView backBtn = new TextView(this);
        backBtn.setText("◀ Back");
        backBtn.setTextColor(Color.parseColor("#CBD5E1"));
        backBtn.setTextSize(11f);
        backBtn.setPadding((int) (14 * density), (int) (4 * density), (int) (14 * density), (int) (4 * density));
        backBtn.setOnClickListener(v -> vd.dispatchKeyEventAsync(4));
        footer.addView(backBtn);

        TextView homeBtn = new TextView(this);
        homeBtn.setText("● Home");
        homeBtn.setTextColor(Color.parseColor("#CBD5E1"));
        homeBtn.setTextSize(11f);
        homeBtn.setPadding((int) (14 * density), (int) (4 * density), (int) (14 * density), (int) (4 * density));
        homeBtn.setOnClickListener(v -> vd.dispatchKeyEventAsync(3));
        footer.addView(homeBtn);
        container.addView(footer);

        // Minimize-to-Pill toggle
        minBtn.setOnClickListener(v -> {
            minimized = !minimized;
            tv.setVisibility(minimized ? View.GONE : View.VISIBLE);
            footer.setVisibility(minimized ? View.GONE : View.VISIBLE);
            minBtn.setText(minimized ? "▢" : "—");
        });

        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            : WindowManager.LayoutParams.TYPE_PHONE;
        final WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        );
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = (int) (16 * density);
        lp.y = (int) (96 * density);

        // Make header draggable
        header.setOnTouchListener(new View.OnTouchListener() {
            int initX, initY;
            float touchX, touchY;
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initX = lp.x; initY = lp.y;
                        touchX = e.getRawX(); touchY = e.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        lp.x = initX - (int) (e.getRawX() - touchX);
                        lp.y = initY + (int) (e.getRawY() - touchY);
                        if (wm != null && overlayView != null) wm.updateViewLayout(overlayView, lp);
                        return true;
                }
                return false;
            }
        });

        overlayView = container;
        wm.addView(overlayView, lp);
    }

    @Override
    public void onDestroy() {
        running = false;
        notifyState();
        VirtualDisplayController.get().detachPreviewSurface();
        if (wm != null && overlayView != null) {
            try { wm.removeView(overlayView); } catch (Throwable ignored) {}
            overlayView = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
