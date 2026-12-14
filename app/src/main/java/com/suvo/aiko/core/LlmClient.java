package com.suvo.aiko.core;

import com.suvo.aiko.core.AikoModels.*;
import okhttp3.*;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class LlmClient {
    public interface StreamListener {
        void onDelta(String chunk, String accumulated);
    }

    private static final MediaType JSON_TYPE = MediaType.get("application/json; charset=utf-8");

    private final OkHttpClient http = new OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build();

    public String complete(
        LlmProviderConfig config,
        String systemPrompt,
        List<ChatMessage> history,
        String userPrompt
    ) throws IOException {
        return streamComplete(config, systemPrompt, history, userPrompt, null, null, new AtomicBoolean(false));
    }

    public String streamComplete(
        LlmProviderConfig config,
        String systemPrompt,
        List<ChatMessage> history,
        String userPrompt,
        StreamListener listener,
        AtomicBoolean cancelled
    ) throws IOException {
        return streamComplete(config, systemPrompt, history, userPrompt, null, listener, cancelled);
    }

    public String streamComplete(
        LlmProviderConfig config,
        String systemPrompt,
        List<ChatMessage> history,
        String userPrompt,
        String imageBase64Jpeg,
        StreamListener listener,
        AtomicBoolean cancelled
    ) throws IOException {
        if (config == null || config.apiKey == null || config.apiKey.trim().isEmpty()) {
            throw new IOException("No active LLM API key configured. Open Studio -> Models & API Keys to add one.");
        }
        List<ChatMessage> trimmed = compactHistory(history, 4800);
        String proto = config.protocol == null ? "openai" : config.protocol.toLowerCase();

        if ("anthropic".equals(proto)) {
            return callAnthropic(config, systemPrompt, trimmed, userPrompt, imageBase64Jpeg, listener, cancelled);
        } else if ("gemini".equals(proto)) {
            return callGemini(config, systemPrompt, trimmed, userPrompt, imageBase64Jpeg, listener);
        } else {
            return callOpenAiCompat(config, systemPrompt, trimmed, userPrompt, imageBase64Jpeg, listener, cancelled);
        }
    }

    private List<ChatMessage> compactHistory(List<ChatMessage> history, int tokenBudget) {
        if (history == null || history.isEmpty()) return new ArrayList<>();
        int[] counts = new int[history.size()];
        for (int i = 0; i < history.size(); i++) {
            counts[i] = Math.max(1, history.get(i).content.length() / 4);
        }
        int start = AikoNativeCore.computeCompactionCutoff(counts, tokenBudget);
        if (start < 0) start = 0;
        if (start >= history.size()) return new ArrayList<>();
        return new ArrayList<>(history.subList(start, history.size()));
    }

    private String callOpenAiCompat(
        LlmProviderConfig cfg, String systemPrompt, List<ChatMessage> history,
        String userPrompt, String imageBase64Jpeg, StreamListener listener, AtomicBoolean cancelled
    ) throws IOException {
        try {
            JSONArray messages = new JSONArray();
            if (systemPrompt != null && !systemPrompt.isEmpty()) {
                messages.put(new JSONObject().put("role", "system").put("content", systemPrompt));
            }
            for (ChatMessage m : history) {
                messages.put(new JSONObject()
                    .put("role", m.isUser ? "user" : "assistant")
                    .put("content", m.content));
            }
            if (imageBase64Jpeg != null && !imageBase64Jpeg.isEmpty()) {
                JSONArray parts = new JSONArray();
                parts.put(new JSONObject().put("type", "text").put("text", userPrompt));
                parts.put(new JSONObject()
                    .put("type", "image_url")
                    .put("image_url", new JSONObject().put("url", "data:image/jpeg;base64," + imageBase64Jpeg)));
                messages.put(new JSONObject().put("role", "user").put("content", parts));
            } else {
                messages.put(new JSONObject().put("role", "user").put("content", userPrompt));
            }

            boolean useStream = listener != null;
            JSONObject body = new JSONObject()
                .put("model", cfg.model)
                .put("messages", messages)
                .put("temperature", 0.4)
                .put("stream", useStream);

            Request req = new Request.Builder()
                .url(cfg.endpoint)
                .header("Authorization", "Bearer " + cfg.apiKey.trim())
                .header("Content-Type", "application/json")
                .post(RequestBody.create(body.toString(), JSON_TYPE))
                .build();

            try (Response resp = http.newCall(req).execute()) {
                if (!resp.isSuccessful()) {
                    String errRaw = resp.body() != null ? resp.body().string() : "";
                    throw new IOException("HTTP " + resp.code() + ": " + extractError(errRaw));
                }
                if (!useStream) {
                    String raw = resp.body() != null ? resp.body().string() : "";
                    JSONObject json = new JSONObject(raw);
                    JSONArray choices = json.optJSONArray("choices");
                    if (choices != null && choices.length() > 0) {
                        JSONObject msg = choices.getJSONObject(0).optJSONObject("message");
                        if (msg != null) return msg.optString("content", "").trim();
                    }
                    return raw.trim();
                }

                StringBuilder acc = new StringBuilder();
                if (resp.body() != null) {
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(resp.body().byteStream()))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            if (cancelled != null && cancelled.get()) break;
                            if (!line.startsWith("data:")) continue;
                            String payload = line.substring(5).trim();
                            if (payload.isEmpty() || "[DONE]".equals(payload)) continue;
                            try {
                                JSONObject ev = new JSONObject(payload);
                                JSONArray choices = ev.optJSONArray("choices");
                                if (choices != null && choices.length() > 0) {
                                    JSONObject delta = choices.getJSONObject(0).optJSONObject("delta");
                                    if (delta != null && delta.has("content") && !delta.isNull("content")) {
                                        String chunk = delta.optString("content", "");
                                        if (!chunk.isEmpty()) {
                                            acc.append(chunk);
                                            listener.onDelta(chunk, acc.toString());
                                        }
                                    }
                                }
                            } catch (Throwable ignored) {}
                        }
                    }
                }
                return acc.toString().trim();
            }
        } catch (IOException io) {
            throw io;
        } catch (Throwable t) {
            throw new IOException("Stream error: " + t.getMessage(), t);
        }
    }

    private String callAnthropic(
        LlmProviderConfig cfg, String systemPrompt, List<ChatMessage> history,
        String userPrompt, String imageBase64Jpeg, StreamListener listener, AtomicBoolean cancelled
    ) throws IOException {
        try {
            JSONArray messages = new JSONArray();
            for (ChatMessage m : history) {
                messages.put(new JSONObject()
                    .put("role", m.isUser ? "user" : "assistant")
                    .put("content", m.content));
            }
            if (imageBase64Jpeg != null && !imageBase64Jpeg.isEmpty()) {
                JSONArray blocks = new JSONArray();
                blocks.put(new JSONObject()
                    .put("type", "image")
                    .put("source", new JSONObject()
                        .put("type", "base64")
                        .put("media_type", "image/jpeg")
                        .put("data", imageBase64Jpeg)));
                blocks.put(new JSONObject().put("type", "text").put("text", userPrompt));
                messages.put(new JSONObject().put("role", "user").put("content", blocks));
            } else {
                messages.put(new JSONObject().put("role", "user").put("content", userPrompt));
            }

            boolean useStream = listener != null;
            JSONObject body = new JSONObject()
                .put("model", cfg.model)
                .put("max_tokens", 2048)
                .put("system", systemPrompt == null ? "" : systemPrompt)
                .put("messages", messages)
                .put("stream", useStream);

            Request req = new Request.Builder()
                .url(cfg.endpoint)
                .header("x-api-key", cfg.apiKey.trim())
                .header("anthropic-version", "2023-06-01")
                .header("Content-Type", "application/json")
                .post(RequestBody.create(body.toString(), JSON_TYPE))
                .build();

            try (Response resp = http.newCall(req).execute()) {
                if (!resp.isSuccessful()) {
                    String errRaw = resp.body() != null ? resp.body().string() : "";
                    throw new IOException("HTTP " + resp.code() + ": " + extractError(errRaw));
                }
                if (!useStream) {
                    String raw = resp.body() != null ? resp.body().string() : "";
                    JSONObject json = new JSONObject(raw);
                    JSONArray content = json.optJSONArray("content");
                    if (content != null && content.length() > 0) {
                        return content.getJSONObject(0).optString("text", "").trim();
                    }
                    return raw.trim();
                }

                StringBuilder acc = new StringBuilder();
                if (resp.body() != null) {
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(resp.body().byteStream()))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            if (cancelled != null && cancelled.get()) break;
                            if (!line.startsWith("data:")) continue;
                            String payload = line.substring(5).trim();
                            if (payload.isEmpty()) continue;
                            try {
                                JSONObject ev = new JSONObject(payload);
                                if ("content_block_delta".equals(ev.optString("type"))) {
                                    JSONObject delta = ev.optJSONObject("delta");
                                    if (delta != null) {
                                        String chunk = delta.optString("text", "");
                                        if (!chunk.isEmpty()) {
                                            acc.append(chunk);
                                            listener.onDelta(chunk, acc.toString());
                                        }
                                    }
                                }
                            } catch (Throwable ignored) {}
                        }
                    }
                }
                return acc.toString().trim();
            }
        } catch (IOException io) {
            throw io;
        } catch (Throwable t) {
            throw new IOException("Anthropic error: " + t.getMessage(), t);
        }
    }

    private String callGemini(
        LlmProviderConfig cfg, String systemPrompt, List<ChatMessage> history,
        String userPrompt, String imageBase64Jpeg, StreamListener listener
    ) throws IOException {
        try {
            String url = cfg.endpoint.trim();
            if (!url.contains(":generateContent")) {
                if (!url.endsWith("/")) url += "/";
                url = url + "models/" + cfg.model + ":generateContent";
            }
            url += (url.contains("?") ? "&key=" : "?key=") + cfg.apiKey.trim();

            JSONArray contents = new JSONArray();
            for (ChatMessage m : history) {
                contents.put(new JSONObject()
                    .put("role", m.isUser ? "user" : "model")
                    .put("parts", new JSONArray().put(new JSONObject().put("text", m.content))));
            }
            JSONArray userParts = new JSONArray();
            if (imageBase64Jpeg != null && !imageBase64Jpeg.isEmpty()) {
                userParts.put(new JSONObject().put("inline_data", new JSONObject()
                    .put("mime_type", "image/jpeg")
                    .put("data", imageBase64Jpeg)));
            }
            userParts.put(new JSONObject().put("text", userPrompt));
            contents.put(new JSONObject().put("role", "user").put("parts", userParts));

            JSONObject body = new JSONObject().put("contents", contents);
            if (systemPrompt != null && !systemPrompt.isEmpty()) {
                body.put("system_instruction", new JSONObject()
                    .put("parts", new JSONArray().put(new JSONObject().put("text", systemPrompt))));
            }

            Request req = new Request.Builder()
                .url(url)
                .header("Content-Type", "application/json")
                .post(RequestBody.create(body.toString(), JSON_TYPE))
                .build();

            try (Response resp = http.newCall(req).execute()) {
                String raw = resp.body() != null ? resp.body().string() : "";
                if (!resp.isSuccessful()) {
                    throw new IOException("HTTP " + resp.code() + ": " + extractError(raw));
                }
                JSONObject json = new JSONObject(raw);
                JSONArray cands = json.optJSONArray("candidates");
                if (cands != null && cands.length() > 0) {
                    JSONObject c = cands.getJSONObject(0).optJSONObject("content");
                    if (c != null) {
                        JSONArray parts = c.optJSONArray("parts");
                        if (parts != null && parts.length() > 0) {
                            String text = parts.getJSONObject(0).optString("text", "").trim();
                            if (listener != null && !text.isEmpty()) listener.onDelta(text, text);
                            return text;
                        }
                    }
                }
                return raw.trim();
            }
        } catch (IOException io) {
            throw io;
        } catch (Throwable t) {
            throw new IOException("Gemini error: " + t.getMessage(), t);
        }
    }

    private String extractError(String raw) {
        try {
            JSONObject obj = new JSONObject(raw);
            JSONObject err = obj.optJSONObject("error");
            if (err != null && err.has("message")) return err.getString("message");
        } catch (Throwable ignored) {}
        return raw.length() > 180 ? raw.substring(0, 180) : raw;
    }
}
