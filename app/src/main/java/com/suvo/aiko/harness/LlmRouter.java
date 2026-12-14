package com.suvo.aiko.harness;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

public final class LlmRouter {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    public static final class LlmResponse {
        public final String text;
        public final List<AgentModel.ToolCall> toolCalls;
        public final String error;

        public LlmResponse(String text, List<AgentModel.ToolCall> toolCalls, String error) {
            this.text = text == null ? "" : text;
            this.toolCalls = toolCalls == null ? new ArrayList<>() : toolCalls;
            this.error = error;
        }
    }

    private final OkHttpClient client;
    private volatile Call activeCall;

    public LlmRouter() {
        this.client = new OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();
    }

    public void cancelActiveCall() {
        Call c = activeCall;
        if (c != null) {
            c.cancel();
        }
    }

    public LlmResponse invoke(
        AgentModel.ProviderConfig config,
        boolean useFastModel,
        String systemPrompt,
        List<AgentModel.AgentMessage> messages,
        JSONArray openAiToolSchemas
    ) {
        if (config == null || config.apiKey == null || config.apiKey.trim().isEmpty()) {
            return new LlmResponse(
                "API key is not configured yet. Open the Vault tab to add your Gemini, Claude, or OpenAI-compatible BYOK key.",
                null,
                null
            );
        }

        String model = useFastModel ? config.fastModel : config.reasoningModel;
        try {
            if (config.providerType == AgentModel.ProviderType.ANTHROPIC) {
                return callAnthropic(config, model, systemPrompt, messages, openAiToolSchemas);
            } else if (config.providerType == AgentModel.ProviderType.GEMINI) {
                return callGemini(config, model, systemPrompt, messages, openAiToolSchemas);
            } else {
                return callOpenAiCompat(config, model, systemPrompt, messages, openAiToolSchemas);
            }
        } catch (Exception e) {
            return new LlmResponse("", null, "LLM request failed: " + e.getMessage());
        }
    }

    private LlmResponse callOpenAiCompat(
        AgentModel.ProviderConfig config,
        String model,
        String systemPrompt,
        List<AgentModel.AgentMessage> messages,
        JSONArray toolSchemas
    ) throws Exception {
        String base = config.baseUrl.endsWith("/")
            ? config.baseUrl.substring(0, config.baseUrl.length() - 1)
            : config.baseUrl;
        String url = base.endsWith("/chat/completions") ? base : (base + "/v1/chat/completions");

        JSONObject body = new JSONObject();
        body.put("model", model);

        JSONArray arr = new JSONArray();
        arr.put(new JSONObject().put("role", "system").put("content", systemPrompt));
        for (AgentModel.AgentMessage m : messages) {
            JSONObject obj = new JSONObject();
            if (m.role == AgentModel.Role.USER) {
                obj.put("role", "user").put("content", m.content);
            } else if (m.role == AgentModel.Role.ASSISTANT) {
                obj.put("role", "assistant").put("content", m.content);
                if (!m.toolCalls.isEmpty()) {
                    JSONArray tcs = new JSONArray();
                    for (AgentModel.ToolCall tc : m.toolCalls) {
                        JSONObject fn = new JSONObject()
                            .put("name", tc.name)
                            .put("arguments", tc.argumentsJson);
                        tcs.put(new JSONObject().put("id", tc.id).put("type", "function").put("function", fn));
                    }
                    obj.put("tool_calls", tcs);
                }
            } else if (m.role == AgentModel.Role.TOOL) {
                obj.put("role", "tool")
                    .put("tool_call_id", m.toolCallId == null ? "call_0" : m.toolCallId)
                    .put("content", m.content);
            } else {
                continue;
            }
            arr.put(obj);
        }
        body.put("messages", arr);
        if (toolSchemas != null && toolSchemas.length() > 0) {
            body.put("tools", toolSchemas);
        }

        Request req = new Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer " + config.apiKey.trim())
            .addHeader("Content-Type", "application/json")
            .post(RequestBody.create(body.toString(), JSON))
            .build();

        String respText = execute(req);
        JSONObject json = new JSONObject(respText);
        JSONObject choice = json.getJSONArray("choices").getJSONObject(0);
        JSONObject msg = choice.getJSONObject("message");
        String text = msg.optString("content", "");
        List<AgentModel.ToolCall> calls = new ArrayList<>();
        JSONArray tcs = msg.optJSONArray("tool_calls");
        if (tcs != null) {
            for (int i = 0; i < tcs.length(); i++) {
                JSONObject tc = tcs.getJSONObject(i);
                JSONObject fn = tc.getJSONObject("function");
                calls.add(new AgentModel.ToolCall(
                    tc.optString("id"),
                    fn.getString("name"),
                    fn.optString("arguments", "{}")
                ));
            }
        }
        return new LlmResponse(text, calls, null);
    }

    private LlmResponse callAnthropic(
        AgentModel.ProviderConfig config,
        String model,
        String systemPrompt,
        List<AgentModel.AgentMessage> messages,
        JSONArray openAiSchemas
    ) throws Exception {
        String base = config.baseUrl.isEmpty() ? "https://api.anthropic.com" : config.baseUrl;
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        String url = base + "/v1/messages";

        JSONObject body = new JSONObject();
        body.put("model", model);
        body.put("max_tokens", 2048);
        body.put("system", systemPrompt);

        JSONArray arr = new JSONArray();
        for (AgentModel.AgentMessage m : messages) {
            if (m.role == AgentModel.Role.USER) {
                arr.put(new JSONObject().put("role", "user").put("content", m.content));
            } else if (m.role == AgentModel.Role.ASSISTANT) {
                JSONArray blocks = new JSONArray();
                if (!m.content.isEmpty()) {
                    blocks.put(new JSONObject().put("type", "text").put("text", m.content));
                }
                for (AgentModel.ToolCall tc : m.toolCalls) {
                    blocks.put(new JSONObject()
                        .put("type", "tool_use")
                        .put("id", tc.id)
                        .put("name", tc.name)
                        .put("input", new JSONObject(tc.argumentsJson)));
                }
                arr.put(new JSONObject().put("role", "assistant").put("content", blocks));
            } else if (m.role == AgentModel.Role.TOOL) {
                JSONArray blocks = new JSONArray();
                blocks.put(new JSONObject()
                    .put("type", "tool_result")
                    .put("tool_use_id", m.toolCallId == null ? "tool_0" : m.toolCallId)
                    .put("content", m.content));
                arr.put(new JSONObject().put("role", "user").put("content", blocks));
            }
        }
        body.put("messages", arr);

        if (openAiSchemas != null && openAiSchemas.length() > 0) {
            JSONArray tools = new JSONArray();
            for (int i = 0; i < openAiSchemas.length(); i++) {
                JSONObject fn = openAiSchemas.getJSONObject(i).getJSONObject("function");
                tools.put(new JSONObject()
                    .put("name", fn.getString("name"))
                    .put("description", fn.optString("description", ""))
                    .put("input_schema", fn.getJSONObject("parameters")));
            }
            body.put("tools", tools);
        }

        Request req = new Request.Builder()
            .url(url)
            .addHeader("x-api-key", config.apiKey.trim())
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Content-Type", "application/json")
            .post(RequestBody.create(body.toString(), JSON))
            .build();

        String respText = execute(req);
        JSONObject json = new JSONObject(respText);
        JSONArray contentArr = json.getJSONArray("content");
        StringBuilder sb = new StringBuilder();
        List<AgentModel.ToolCall> calls = new ArrayList<>();
        for (int i = 0; i < contentArr.length(); i++) {
            JSONObject block = contentArr.getJSONObject(i);
            String type = block.optString("type");
            if ("text".equals(type)) {
                sb.append(block.optString("text"));
            } else if ("tool_use".equals(type)) {
                calls.add(new AgentModel.ToolCall(
                    block.optString("id"),
                    block.getString("name"),
                    block.getJSONObject("input").toString()
                ));
            }
        }
        return new LlmResponse(sb.toString(), calls, null);
    }

    private LlmResponse callGemini(
        AgentModel.ProviderConfig config,
        String model,
        String systemPrompt,
        List<AgentModel.AgentMessage> messages,
        JSONArray openAiSchemas
    ) throws Exception {
        String base = config.baseUrl.isEmpty() ? "https://generativelanguage.googleapis.com" : config.baseUrl;
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        String url = base + "/v1beta/models/" + model + ":generateContent?key=" + config.apiKey.trim();

        JSONObject body = new JSONObject();
        body.put("system_instruction", new JSONObject()
            .put("parts", new JSONArray().put(new JSONObject().put("text", systemPrompt))));

        JSONArray contents = new JSONArray();
        for (AgentModel.AgentMessage m : messages) {
            if (m.role == AgentModel.Role.USER) {
                contents.put(new JSONObject()
                    .put("role", "user")
                    .put("parts", new JSONArray().put(new JSONObject().put("text", m.content))));
            } else if (m.role == AgentModel.Role.ASSISTANT) {
                JSONArray parts = new JSONArray();
                if (!m.content.isEmpty()) {
                    parts.put(new JSONObject().put("text", m.content));
                }
                for (AgentModel.ToolCall tc : m.toolCalls) {
                    parts.put(new JSONObject().put("functionCall", new JSONObject()
                        .put("name", tc.name)
                        .put("args", new JSONObject(tc.argumentsJson))));
                }
                contents.put(new JSONObject().put("role", "model").put("parts", parts));
            } else if (m.role == AgentModel.Role.TOOL) {
                JSONObject resp = new JSONObject()
                    .put("name", m.toolName == null ? "tool" : m.toolName)
                    .put("response", new JSONObject().put("result", m.content));
                contents.put(new JSONObject()
                    .put("role", "user")
                    .put("parts", new JSONArray().put(new JSONObject().put("functionResponse", resp))));
            }
        }
        body.put("contents", contents);

        if (openAiSchemas != null && openAiSchemas.length() > 0) {
            JSONArray decls = new JSONArray();
            for (int i = 0; i < openAiSchemas.length(); i++) {
                JSONObject fn = openAiSchemas.getJSONObject(i).getJSONObject("function");
                decls.put(new JSONObject()
                    .put("name", fn.getString("name"))
                    .put("description", fn.optString("description", ""))
                    .put("parameters", fn.getJSONObject("parameters")));
            }
            body.put("tools", new JSONArray().put(new JSONObject().put("functionDeclarations", decls)));
        }

        Request req = new Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .post(RequestBody.create(body.toString(), JSON))
            .build();

        String respText = execute(req);
        JSONObject json = new JSONObject(respText);
        JSONArray candidates = json.optJSONArray("candidates");
        if (candidates == null || candidates.length() == 0) {
            return new LlmResponse("", null, "Empty Gemini response");
        }
        JSONArray parts = candidates.getJSONObject(0).getJSONObject("content").getJSONArray("parts");
        StringBuilder sb = new StringBuilder();
        List<AgentModel.ToolCall> calls = new ArrayList<>();
        for (int i = 0; i < parts.length(); i++) {
            JSONObject part = parts.getJSONObject(i);
            if (part.has("text")) {
                sb.append(part.optString("text"));
            } else if (part.has("functionCall")) {
                JSONObject fc = part.getJSONObject("functionCall");
                calls.add(new AgentModel.ToolCall(
                    "gem_" + i,
                    fc.getString("name"),
                    fc.optJSONObject("args") != null ? fc.getJSONObject("args").toString() : "{}"
                ));
            }
        }
        return new LlmResponse(sb.toString(), calls, null);
    }

    private String execute(Request req) throws IOException {
        Call call = client.newCall(req);
        activeCall = call;
        try (Response resp = call.execute()) {
            String body = resp.body() != null ? resp.body().string() : "";
            if (!resp.isSuccessful()) {
                throw new IOException("HTTP " + resp.code() + ": " + body);
            }
            return body;
        } finally {
            activeCall = null;
        }
    }
}
