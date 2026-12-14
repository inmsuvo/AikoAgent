package com.suvo.aiko.core;

import android.content.Context;
import com.suvo.aiko.core.AikoModels.*;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AikoGatewayBridge {
    private static final AikoGatewayBridge INSTANCE = new AikoGatewayBridge();
    private static final MediaType JSON_TYPE = MediaType.parse("application/json; charset=utf-8");

    private final OkHttpClient http = new OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ExecutorService webhookExecutor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile long lastUpdateId = 0L;
    private volatile String lastStatus = "Stopped";

    private AikoGatewayBridge() {}

    public static AikoGatewayBridge get() {
        return INSTANCE;
    }

    public boolean isRunning() {
        return running.get();
    }

    public String getLastStatus() {
        return lastStatus;
    }

    public void start(Context appContext) {
        GatewayConfig cfg = AikoStorage.get().getGatewayConfig();
        if (cfg.telegramBotToken.isEmpty() && cfg.webhookUrl.isEmpty()) {
            lastStatus = "Add Telegram Bot Token or Webhook URL first";
            return;
        }
        if (running.getAndSet(true)) return;
        lastStatus = "Running";
        Context ctx = appContext.getApplicationContext();
        executor.execute(() -> pollLoop(ctx));
    }

    public void stop() {
        running.set(false);
        lastStatus = "Stopped";
    }

    public void dispatchWebhookEvent(String eventType, String summary) {
        GatewayConfig cfg = AikoStorage.get().getGatewayConfig();
        if (cfg.webhookUrl.isEmpty()) return;
        webhookExecutor.execute(() -> {
            try {
                JSONObject payload = new JSONObject()
                    .put("event", eventType)
                    .put("summary", AikoSecurityGuard.redactSecrets(summary))
                    .put("timestampMs", System.currentTimeMillis());
                Request req = new Request.Builder()
                    .url(cfg.webhookUrl)
                    .post(RequestBody.create(payload.toString(), JSON_TYPE))
                    .build();
                try (Response resp = http.newCall(req).execute()) {
                    lastStatus = "Webhook HTTP " + resp.code();
                }
            } catch (Throwable t) {
                lastStatus = "Webhook error: " + t.getMessage();
            }
        });
    }

    private void pollLoop(Context ctx) {
        AikoAgentOrchestrator orchestrator = new AikoAgentOrchestrator();
        while (running.get()) {
            GatewayConfig cfg = AikoStorage.get().getGatewayConfig();
            if (cfg.telegramBotToken.isEmpty()) {
                lastStatus = "Webhook-only mode active";
                sleepQuietly(4000);
                continue;
            }
            try {
                String url = "https://api.telegram.org/bot" + cfg.telegramBotToken
                    + "/getUpdates?timeout=20&offset=" + (lastUpdateId + 1);
                Request req = new Request.Builder().url(url).get().build();
                try (Response resp = http.newCall(req).execute()) {
                    if (!resp.isSuccessful() || resp.body() == null) {
                        lastStatus = "Telegram HTTP " + resp.code();
                        sleepQuietly(4000);
                        continue;
                    }
                    JSONObject root = new JSONObject(resp.body().string());
                    JSONArray arr = root.optJSONArray("result");
                    lastStatus = "Connected (Telegram polling)";
                    if (arr == null) continue;
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject upd = arr.getJSONObject(i);
                        long uid = upd.optLong("update_id", 0L);
                        if (uid > lastUpdateId) lastUpdateId = uid;
                        JSONObject msg = upd.optJSONObject("message");
                        if (msg == null) continue;
                        String text = msg.optString("text", "").trim();
                        JSONObject chat = msg.optJSONObject("chat");
                        if (text.isEmpty() || chat == null) continue;
                        String chatId = String.valueOf(chat.optLong("id", 0L));
                        if (!cfg.allowedChatId.isEmpty() && !cfg.allowedChatId.equals(chatId)) continue;

                        BotProfile bot = AikoStorage.get().getBot("aiko_core");
                        if (bot == null) continue;
                        ChatMessage reply = orchestrator.executeTurn(
                            ctx, bot, Collections.emptyList(), text, null, new AtomicBoolean(false)
                        );
                        sendTelegramMessage(cfg.telegramBotToken, chatId, AikoSecurityGuard.redactSecrets(reply.content));
                        AikoStorage.get().recordAudit("Gateway", "TELEGRAM_REPLY", "chat=" + chatId, "EXECUTED");
                    }
                }
            } catch (Throwable t) {
                lastStatus = "Poll retry: " + t.getMessage();
                sleepQuietly(4000);
            }
        }
    }

    private void sendTelegramMessage(String token, String chatId, String text) {
        try {
            String safeText = text.length() > 3800 ? text.substring(0, 3800) + "..." : text;
            JSONObject body = new JSONObject().put("chat_id", chatId).put("text", safeText);
            Request req = new Request.Builder()
                .url("https://api.telegram.org/bot" + token + "/sendMessage")
                .post(RequestBody.create(body.toString(), JSON_TYPE))
                .build();
            try (Response ignored = http.newCall(req).execute()) {}
        } catch (Throwable ignored) {}
    }

    private void sleepQuietly(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }
}
