package com.suvo.aiko.core;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

public final class AikoNetworkInspector implements Interceptor {
    public static final class NetEntry {
        public final String id;
        public final String method;
        public final String url;
        public final int statusCode;
        public final long durationMs;
        public final String bodyPreview;
        public final String error;
        public final long timestamp;

        public NetEntry(String id, String method, String url, int statusCode, long durationMs, String bodyPreview, String error, long timestamp) {
            this.id = id;
            this.method = method;
            this.url = url;
            this.statusCode = statusCode;
            this.durationMs = durationMs;
            this.bodyPreview = bodyPreview == null ? "" : bodyPreview;
            this.error = error == null ? "" : error;
            this.timestamp = timestamp;
        }
    }

    private static final int MAX_ENTRIES = 100;
    private static final AikoNetworkInspector INSTANCE = new AikoNetworkInspector();
    private final CopyOnWriteArrayList<NetEntry> entries = new CopyOnWriteArrayList<>();

    public static AikoNetworkInspector get() {
        return INSTANCE;
    }

    private AikoNetworkInspector() {}

    public List<NetEntry> getEntries() {
        return new ArrayList<>(entries);
    }

    public void clear() {
        entries.clear();
    }

    public void record(NetEntry entry) {
        entries.add(0, entry);
        while (entries.size() > MAX_ENTRIES) {
            entries.remove(entries.size() - 1);
        }
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request req = chain.request();
        long start = System.currentTimeMillis();
        String url = req.url().toString();
        String method = req.method();
        try {
            Response res = chain.proceed(req);
            long dur = Math.max(1L, System.currentTimeMillis() - start);
            String preview = "";
            try {
                ResponseBody peek = res.peekBody(2048);
                preview = peek.string().replace("\n", " ").trim();
                if (preview.length() > 360) preview = preview.substring(0, 360) + "…";
            } catch (Throwable ignored) {}
            record(new NetEntry(
                "net_" + UUID.randomUUID().toString().substring(0, 8),
                method, url, res.code(), dur, preview, "", start
            ));
            return res;
        } catch (IOException e) {
            long dur = Math.max(1L, System.currentTimeMillis() - start);
            record(new NetEntry(
                "net_" + UUID.randomUUID().toString().substring(0, 8),
                method, url, 0, dur, "", e.getMessage() != null ? e.getMessage() : "IO Error", start
            ));
            throw e;
        }
    }

    public String replayGet(String url) {
        OkHttpClient client = new OkHttpClient.Builder()
            .addInterceptor(this)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build();
        try (Response res = client.newCall(new Request.Builder().url(url).get().build()).execute()) {
            String body = res.body() != null ? new String(res.body().bytes(), StandardCharsets.UTF_8) : "";
            if (body.length() > 300) body = body.substring(0, 300) + "…";
            return "HTTP " + res.code() + " · " + body;
        } catch (Throwable t) {
            return "Replay error: " + t.getMessage();
        }
    }
}
