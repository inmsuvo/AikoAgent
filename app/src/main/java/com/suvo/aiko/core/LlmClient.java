package com.suvo.aiko.core;

import com.suvo.aiko.core.AikoModels.*;
import okhttp3.*;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class LlmClient {
    public interface StreamListener {
        void onDelta(String chunk, String accumulated);
    }

    public static final class NativeToolCall {
        public final String id;
        public final String name;
        public final JSONObject arguments;

        public NativeToolCall(String id, String name, JSONObject arguments) {
            this.id = id == null ? "" : id;
            this.name = name == null ? "" : name;
            this.arguments = arguments == null ? new JSONObject() : arguments;
        }
    }

    public static final class LlmTurnResult {
        public final String text;
        public final List<NativeToolCall> toolCalls;
        public final long promptTokens;
        public final long completionTokens;

        public LlmTurnResult(String text, List<NativeToolCall> toolCalls, long promptTokens, long completionTokens) {
            this.text = text == null ? "" : text;
            this.toolCalls = toolCalls == null ? new ArrayList<>() : toolCalls;
            this.promptTokens = promptTokens;
            this.completionTokens = completionTokens;
        }
    }

    private static final MediaType JSON_TYPE = MediaType.get("application/json; charset=utf-8");

    private final OkHttpClient http = new OkHttpClient.Builder()
        .addInterceptor(AikoNetworkInspector.get())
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
        return streamCompleteWithTools(config, systemPrompt, history, userPrompt, imageBase64Jpeg, false, listener, cancelled).text;
    }

    public LlmTurnResult streamCompleteWithTools(
        LlmProviderConfig config,
        String systemPrompt,
        List<ChatMessage> history,
        String userPrompt,
        String imageBase64Jpeg,
        boolean attachNativeTools,
        StreamListener listener,
        AtomicBoolean cancelled
    ) throws IOException {
        if (config == null || config.apiKey == null || config.apiKey.trim().isEmpty()) {
            throw new IOException("No active LLM API key configured. Open Studio -> Models & API Keys to add one.");
        }
        List<ChatMessage> trimmed = compactHistory(history, 4800);
        String proto = config.protocol == null ? "openai" : config.protocol.toLowerCase();

        if ("anthropic".equals(proto)) {
            return callAnthropic(config, systemPrompt, trimmed, userPrompt, imageBase64Jpeg, attachNativeTools, listener, cancelled);
        } else if ("gemini".equals(proto)) {
            return callGemini(config, systemPrompt, trimmed, userPrompt, imageBase64Jpeg, attachNativeTools, listener);
        } else {
            return callOpenAiCompat(config, systemPrompt, trimmed, userPrompt, imageBase64Jpeg, attachNativeTools, listener, cancelled);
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

    private LlmTurnResult callOpenAiCompat(
        LlmProviderConfig cfg, String systemPrompt, List<ChatMessage> history,
        String userPrompt, String imageBase64Jpeg, boolean attachTools,
        StreamListener listener, AtomicBoolean cancelled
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
            if (attachTools) {
                body.put("tools", AikoToolSchemas.toOpenAiTools());
                body.put("tool_choice", "auto");
            }

            Request req = new Request.Builder()
                .url(cfg.endpoint)
                .header("Authorization", "Bearer " + cfg.apiKey.trim())
                .header("Content-Type", "application/json")
                .post(RequestBody.create(body.toString(), JSON_TYPE))
                .build();

            try (Response resp = http.newCall(req).execute()) {
                if (!resp.isSuccessful()) {
                    String err = resp.body() != null ? resp.body().string() : "";
                    throw new IOException("HTTP " + resp.code() + ": " + truncate(err, 240));
                }
                if (resp.body() == null) return new LlmTurnResult("", null, 0, 0);

                if (!useStream) {
                    JSONObject root = new JSONObject(resp.body().string());
                    JSONObject msg = root.getJSONArray("choices").getJSONObject(0).getJSONObject("message");
                    String txt = msg.optString("content", "");
                    List<NativeToolCall> calls = parseOpenAiToolCalls(msg.optJSONArray("tool_calls"));
                    JSONObject usage = root.optJSONObject("usage");
                    long pTok = usage != null ? usage.optLong("prompt_tokens", 0L) : 0L;
                    long cTok = usage != null ? usage.optLong("completion_tokens", 0L) : 0L;
                    return new LlmTurnResult(txt, calls, pTok, cTok);
                }

                StringBuilder acc = new StringBuilder();
                StringBuilder reasoning = new StringBuilder();
                Map<Integer, StringBuilder> tcArgs = new LinkedHashMap<>();
                Map<Integer, String> tcNames = new LinkedHashMap<>();
                Map<Integer, String> tcIds = new LinkedHashMap<>();
                long pTok = 0L, cTok = 0L;

                try (BufferedReader br = new BufferedReader(new InputStreamReader(resp.body().byteStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (cancelled != null && cancelled.get()) break;
                        if (!line.startsWith("data:")) continue;
                        String data = line.substring(5).trim();
                        if (data.isEmpty() || "[DONE]".equals(data)) break;
                        try {
                            JSONObject evt = new JSONObject(data);
                            JSONObject usage = evt.optJSONObject("usage");
                            if (usage != null) {
                                pTok = usage.optLong("prompt_tokens", pTok);
                                cTok = usage.optLong("completion_tokens", cTok);
                            }
                            JSONArray choices = evt.optJSONArray("choices");
                            if (choices == null || choices.length() == 0) continue;
                            JSONObject delta = choices.getJSONObject(0).optJSONObject("delta");
                            if (delta == null) continue;
                            String rChunk = delta.optString("reasoning_content", "");
                            if (!rChunk.isEmpty()) reasoning.append(rChunk);
                            String chunk = delta.optString("content", "");
                            if (!chunk.isEmpty()) {
                                acc.append(chunk);
                                listener.onDelta(chunk, acc.toString());
                            }
                            JSONArray dtc = delta.optJSONArray("tool_calls");
                            if (dtc != null) {
                                for (int i = 0; i < dtc.length(); i++) {
                                    JSONObject tc = dtc.getJSONObject(i);
                                    int idx = tc.optInt("index", i);
                                    if (tc.has("id") && !tc.isNull("id")) tcIds.put(idx, tc.optString("id"));
                                    JSONObject fn = tc.optJSONObject("function");
                                    if (fn != null) {
                                        if (fn.has("name") && !fn.isNull("name") && !fn.optString("name").isEmpty()) {
                                            tcNames.put(idx, fn.optString("name"));
                                        }
                                        String argPart = fn.optString("arguments", "");
                                        if (!argPart.isEmpty()) {
                                            tcArgs.computeIfAbsent(idx, k -> new StringBuilder()).append(argPart);
                                        }
                                    }
                                }
                            }
                        } catch (Throwable ignored) {}
                    }
                }
                List<NativeToolCall> calls = new ArrayList<>();
                for (Map.Entry<Integer, String> entry : tcNames.entrySet()) {
                    int idx = entry.getKey();
                    String rawArgs = tcArgs.containsKey(idx) ? tcArgs.get(idx).toString() : "{}";
                    JSONObject parsed;
                    try { parsed = new JSONObject(rawArgs); } catch (Throwable t) { parsed = new JSONObject(); }
                    calls.add(new NativeToolCall(tcIds.getOrDefault(idx, "tc_" + idx), entry.getValue(), parsed));
                }
                String finalText = acc.toString();
                if (reasoning.length() > 0 && !finalText.contains("<think>")) {
                    finalText = "<think>\n" + reasoning.toString().trim() + "\n</think>\n" + finalText;
                }
                return new LlmTurnResult(finalText, calls, pTok, cTok);
            }
        } catch (IOException e) {
            throw e;
        } catch (Throwable t) {
            throw new IOException("OpenAI-compat error: " + t.getMessage(), t);
        }
    }

    private List<NativeToolCall> parseOpenAiToolCalls(JSONArray arr) {
        List<NativeToolCall> list = new ArrayList<>();
        if (arr == null) return list;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject tc = arr.optJSONObject(i);
            if (tc == null) continue;
            JSONObject fn = tc.optJSONObject("function");
            if (fn == null) continue;
            JSONObject parsed;
            try { parsed = new JSONObject(fn.optString("arguments", "{}")); } catch (Throwable t) { parsed = new JSONObject(); }
            list.add(new NativeToolCall(tc.optString("id", "tc_" + i), fn.optString("name", ""), parsed));
        }
        return list;
    }

    private LlmTurnResult callAnthropic(
        LlmProviderConfig cfg, String systemPrompt, List<ChatMessage> history,
        String userPrompt, String imageBase64Jpeg, boolean attachTools,
        StreamListener listener, AtomicBoolean cancelled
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
                .put("messages", messages)
                .put("stream", useStream);
            if (systemPrompt != null && !systemPrompt.isEmpty()) {
                body.put("system", systemPrompt);
            }
            if (attachTools) {
                body.put("tools", AikoToolSchemas.toAnthropicTools());
            }

            Request req = new Request.Builder()
                .url(cfg.endpoint)
                .header("x-api-key", cfg.apiKey.trim())
                .header("anthropic-version", "2023-06-01")
                .header("Content-Type", "application/json")
                .post(RequestBody.create(body.toString(), JSON_TYPE))
                .build();

            try (Response resp = http.newCall(req).execute()) {
                if (!resp.isSuccessful()) {
                    String err = resp.body() != null ? resp.body().string() : "";
                    throw new IOException("Anthropic HTTP " + resp.code() + ": " + truncate(err, 240));
                }
                if (resp.body() == null) return new LlmTurnResult("", null, 0, 0);

                if (!useStream) {
                    JSONObject root = new JSONObject(resp.body().string());
                    JSONArray content = root.optJSONArray("content");
                    StringBuilder sb = new StringBuilder();
                    List<NativeToolCall> calls = new ArrayList<>();
                    if (content != null) {
                        for (int i = 0; i < content.length(); i++) {
                            JSONObject b = content.getJSONObject(i);
                            String type = b.optString("type");
                            if ("text".equals(type)) sb.append(b.optString("text"));
                            else if ("tool_use".equals(type)) {
                                calls.add(new NativeToolCall(b.optString("id"), b.optString("name"), b.optJSONObject("input")));
                            }
                        }
                    }
                    JSONObject usage = root.optJSONObject("usage");
                    return new LlmTurnResult(sb.toString(), calls,
                        usage != null ? usage.optLong("input_tokens", 0L) : 0L,
                        usage != null ? usage.optLong("output_tokens", 0L) : 0L);
                }

                StringBuilder acc = new StringBuilder();
                List<NativeToolCall> calls = new ArrayList<>();
                String curToolId = null;
                String curToolName = null;
                StringBuilder curToolJson = new StringBuilder();
                long pTok = 0L, cTok = 0L;

                try (BufferedReader br = new BufferedReader(new InputStreamReader(resp.body().byteStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (cancelled != null && cancelled.get()) break;
                        if (!line.startsWith("data:")) continue;
                        String data = line.substring(5).trim();
                        if (data.isEmpty()) continue;
                        try {
                            JSONObject evt = new JSONObject(data);
                            String type = evt.optString("type");
                            if ("message_start".equals(type)) {
                                JSONObject msg = evt.optJSONObject("message");
                                JSONObject u = msg != null ? msg.optJSONObject("usage") : null;
                                if (u != null) pTok = u.optLong("input_tokens", pTok);
                            } else if ("message_delta".equals(type)) {
                                JSONObject u = evt.optJSONObject("usage");
                                if (u != null) cTok = u.optLong("output_tokens", cTok);
                            } else if ("content_block_start".equals(type)) {
                                JSONObject cb = evt.optJSONObject("content_block");
                                if (cb != null && "tool_use".equals(cb.optString("type"))) {
                                    curToolId = cb.optString("id", "tu");
                                    curToolName = cb.optString("name", "");
                                    curToolJson.setLength(0);
                                }
                            } else if ("content_block_delta".equals(type)) {
                                JSONObject d = evt.optJSONObject("delta");
                                if (d != null) {
                                    String dt = d.optString("type");
                                    if ("text_delta".equals(dt)) {
                                        String chunk = d.optString("text", "");
                                        if (!chunk.isEmpty()) {
                                            acc.append(chunk);
                                            listener.onDelta(chunk, acc.toString());
                                        }
                                    } else if ("input_json_delta".equals(dt)) {
                                        curToolJson.append(d.optString("partial_json", ""));
                                    }
                                }
                            } else if ("content_block_stop".equals(type) && curToolName != null) {
                                JSONObject parsed;
                                try { parsed = new JSONObject(curToolJson.length() > 0 ? curToolJson.toString() : "{}"); }
                                catch (Throwable t) { parsed = new JSONObject(); }
                                calls.add(new NativeToolCall(curToolId, curToolName, parsed));
                                curToolId = null; curToolName = null; curToolJson.setLength(0);
                            }
                        } catch (Throwable ignored) {}
                    }
                }
                return new LlmTurnResult(acc.toString(), calls, pTok, cTok);
            }
        } catch (IOException e) {
            throw e;
        } catch (Throwable t) {
            throw new IOException("Anthropic error: " + t.getMessage(), t);
        }
    }

    private LlmTurnResult callGemini(
        LlmProviderConfig cfg, String systemPrompt, List<ChatMessage> history,
        String userPrompt, String imageBase64Jpeg, boolean attachTools, StreamListener listener
    ) throws IOException {
        try {
            String base = cfg.endpoint.endsWith("/") ? cfg.endpoint : (cfg.endpoint + "/");
            String url = base + "models/" + cfg.model + ":generateContent?key=" + cfg.apiKey.trim();

            JSONArray contents = new JSONArray();
            for (ChatMessage m : history) {
                contents.put(new JSONObject()
                    .put("role", m.isUser ? "user" : "model")
                    .put("parts", new JSONArray().put(new JSONObject().put("text", m.content))));
            }
            JSONArray userParts = new JSONArray();
            userParts.put(new JSONObject().put("text", userPrompt));
            if (imageBase64Jpeg != null && !imageBase64Jpeg.isEmpty()) {
                userParts.put(new JSONObject().put("inlineData", new JSONObject()
                    .put("mimeType", "image/jpeg")
                    .put("data", imageBase64Jpeg)));
            }
            contents.put(new JSONObject().put("role", "user").put("parts", userParts));

            JSONObject body = new JSONObject().put("contents", contents);
            if (systemPrompt != null && !systemPrompt.isEmpty()) {
                body.put("systemInstruction", new JSONObject()
                    .put("parts", new JSONArray().put(new JSONObject().put("text", systemPrompt))));
            }
            if (attachTools) {
                body.put("tools", AikoToolSchemas.toGeminiTools());
            }

            Request req = new Request.Builder()
                .url(url)
                .header("Content-Type", "application/json")
                .post(RequestBody.create(body.toString(), JSON_TYPE))
                .build();

            try (Response resp = http.newCall(req).execute()) {
                if (!resp.isSuccessful()) {
                    String err = resp.body() != null ? resp.body().string() : "";
                    throw new IOException("Gemini HTTP " + resp.code() + ": " + truncate(err, 240));
                }
                if (resp.body() == null) return new LlmTurnResult("", null, 0, 0);
                JSONObject root = new JSONObject(resp.body().string());
                JSONArray candidates = root.optJSONArray("candidates");
                StringBuilder sb = new StringBuilder();
                List<NativeToolCall> calls = new ArrayList<>();
                if (candidates != null && candidates.length() > 0) {
                    JSONObject content = candidates.getJSONObject(0).optJSONObject("content");
                    JSONArray parts = content != null ? content.optJSONArray("parts") : null;
                    if (parts != null) {
                        for (int i = 0; i < parts.length(); i++) {
                            JSONObject pt = parts.getJSONObject(i);
                            if (pt.has("text")) sb.append(pt.optString("text"));
                            if (pt.has("functionCall")) {
                                JSONObject fc = pt.getJSONObject("functionCall");
                                calls.add(new NativeToolCall("gem_" + i, fc.optString("name"), fc.optJSONObject("args")));
                            }
                        }
                    }
                }
                String txt = sb.toString();
                if (listener != null && !txt.isEmpty()) listener.onDelta(txt, txt);
                JSONObject um = root.optJSONObject("usageMetadata");
                long pTok = um != null ? um.optLong("promptTokenCount", 0L) : 0L;
                long cTok = um != null ? um.optLong("candidatesTokenCount", 0L) : 0L;
                return new LlmTurnResult(txt, calls, pTok, cTok);
            }
        } catch (IOException e) {
            throw e;
        } catch (Throwable t) {
            throw new IOException("Gemini error: " + t.getMessage(), t);
        }
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
