package com.suvo.aiko.core;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class McpClient {
    private static final MediaType JSON_TYPE = MediaType.get("application/json; charset=utf-8");
    private static final AtomicInteger RPC_ID = new AtomicInteger(1);

    private final OkHttpClient http = new OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build();

    public String callTool(String endpointUrl, String bearerToken, String toolName, JSONObject arguments) throws IOException {
        if (endpointUrl == null || endpointUrl.trim().isEmpty()) {
            throw new IOException("MCP endpoint URL is empty.");
        }
        try {
            JSONObject params = new JSONObject()
                .put("name", toolName)
                .put("arguments", arguments != null ? arguments : new JSONObject());
            JSONObject payload = new JSONObject()
                .put("jsonrpc", "2.0")
                .put("id", RPC_ID.getAndIncrement())
                .put("method", "tools/call")
                .put("params", params);

            Request.Builder rb = new Request.Builder()
                .url(endpointUrl.trim())
                .header("Content-Type", "application/json")
                .post(RequestBody.create(payload.toString(), JSON_TYPE));
            if (bearerToken != null && !bearerToken.trim().isEmpty()) {
                rb.header("Authorization", "Bearer " + bearerToken.trim());
            }

            try (Response resp = http.newCall(rb.build()).execute()) {
                String raw = resp.body() != null ? resp.body().string() : "";
                if (!resp.isSuccessful()) {
                    throw new IOException("MCP HTTP " + resp.code() + ": " + raw);
                }
                return raw.length() > 4000 ? raw.substring(0, 4000) + "...(truncated)" : raw;
            }
        } catch (IOException io) {
            throw io;
        } catch (Throwable t) {
            throw new IOException("MCP error: " + t.getMessage(), t);
        }
    }
}
