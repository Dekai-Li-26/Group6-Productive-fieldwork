package com.lidekai.day07backend.service;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 课程问答助手：作为后端代理调用尚云模型，通过 SSE 把文字片段转发给前端。
 * 历史记录保存在当前 HttpSession 中，只保留最近三轮完整问答。
 */
@Service
public class ChatService {

    public static final String SYSTEM_PROMPT = "你是课程助教，请用中文简洁回答。";
    private static final String HISTORY_KEY = "chatHistory";
    private static final int MAX_ROUNDS = 3;

    public record ModelOption(String id, String name) {
    }

    /**
     * 当前尚云平台可用的对话模型。切换模型只需更换请求中的 model 字段，
     * 仍然使用同一个后端密钥和同一个模型服务地址。
     */
    private static final List<ModelOption> MODELS = List.of(
            new ModelOption("glm-5.3-flash", "GLM-5.3 Flash（默认、低价）"),
            new ModelOption("glm-5.3-flashx", "GLM-5.3 FlashX"),
            new ModelOption("deepseek-v4.1-flash-1214", "DeepSeek V4.1 Flash 1214"),
            new ModelOption("deepseek-v4.1-flash-1017", "DeepSeek V4.1 Flash 1017"),
            new ModelOption("qwen3.7-plus", "通义千问 Qwen3.7 Plus"),
            new ModelOption("qwen3.7-max", "通义千问 Qwen3.7 Max"),
            new ModelOption("qwen3.8-max", "通义千问 Qwen3.8 Max"),
            new ModelOption("qwen4-max", "通义千问 Qwen4 Max"),
            new ModelOption("glm-5.3", "GLM-5.3"),
            new ModelOption("glm-5.4", "GLM-5.4"),
            new ModelOption("deepseek-v4-pro", "DeepSeek V4 Pro"),
            new ModelOption("kimi-k3", "Kimi K3"),
            new ModelOption("kimi-k3.1-pro", "Kimi K3.1 Pro"),
            new ModelOption("kimi-k3.1-pro-highspeed", "Kimi K3.1 Pro HighSpeed"),
            new ModelOption("doubao-seed-2.1-pro", "豆包 Seed 2.1 Pro"),
            new ModelOption("doubao-seed-evolving", "豆包 Seed Evolving")
    );

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String apiUrl;

    public ChatService(ObjectMapper objectMapper,
                       @Value("${chat.api-url:https://maas.opc.shangyuninfo.com/v1/chat/completions}") String apiUrl) {
        this.objectMapper = objectMapper;
        this.apiUrl = apiUrl;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    public void clear(HttpSession session) {
        session.removeAttribute(HISTORY_KEY);
    }

    public List<ModelOption> models() {
        List<ModelOption> result = new ArrayList<>(MODELS);
        String defaultModel = System.getenv("OPENAI_MODEL");
        if (!isBlank(defaultModel) && result.stream().noneMatch(m -> m.id().equals(defaultModel))) {
            result.add(0, new ModelOption(defaultModel, defaultModel + "（环境变量默认）"));
        }
        return result;
    }

    public boolean isSupportedModel(String model) {
        if (isBlank(model)) {
            return false;
        }
        String id = model.trim();
        return MODELS.stream().anyMatch(m -> m.id().equals(id)) || id.equals(System.getenv("OPENAI_MODEL"));
    }

    /**
     * 前端 POST /api/chat/stream 提交 {"text":"...","model":"..."}。
     * model 为空时使用环境变量 OPENAI_MODEL 中的默认模型；
     * 指定模型时只允许使用 models() 返回的模型，避免任意模型调用。
     * 调用模型后把 choices[0].delta.content 封装为 delta 事件；
     * 成功结束发送 done 并写入历史；失败发送 fault 且不写入本轮历史；
     * 客户端中断（停止生成）后不会写入未完成轮次。
     */
    public void stream(String text, String requestedModel, HttpSession session, HttpServletResponse response) throws IOException {
        response.setContentType("text/event-stream;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");

        OutputStream out;
        try {
            out = response.getOutputStream();
        } catch (IOException e) {
            return;
        }

        String apiKey = System.getenv("OPENAI_API_KEY");
        if (isBlank(apiKey)) {
            sendFault(out, "后端未配置 OPENAI_API_KEY 环境变量，无法调用模型");
            return;
        }
        String defaultModel = System.getenv("OPENAI_MODEL");
        String model = isBlank(requestedModel) ? defaultModel : requestedModel.trim();
        if (isBlank(model)) {
            sendFault(out, "后端未配置 OPENAI_MODEL 环境变量，无法调用模型");
            return;
        }

        @SuppressWarnings("unchecked")
        List<Map<String, String>> history =
                (List<Map<String, String>>) session.getAttribute(HISTORY_KEY);
        if (history == null) {
            history = new ArrayList<>();
        }

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", SYSTEM_PROMPT));
        messages.addAll(history);
        messages.add(Map.of("role", "user", "content", text));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("stream", true);

        String requestJson;
        try {
            requestJson = objectMapper.writeValueAsString(body);
        } catch (Exception e) {
            sendFault(out, "后端组装模型请求失败: " + e.getMessage());
            return;
        }

        HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(apiUrl))
                .timeout(Duration.ofSeconds(120))
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(requestJson, StandardCharsets.UTF_8))
                .build();

        HttpResponse<InputStream> upstream;
        try {
            upstream = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            sendFault(out, "模型服务连接被中断");
            return;
        } catch (Exception e) {
            sendFault(out, "模型服务连接失败: " + e.getMessage());
            return;
        }

        if (upstream.statusCode() != 200) {
            String errorBody = "";
            try (InputStream errStream = upstream.body()) {
                errorBody = new String(errStream.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException ignored) {
            }
            System.err.println("[chat] upstream HTTP " + upstream.statusCode() + ": "
                    + errorBody.substring(0, Math.min(300, errorBody.length())));
            sendFault(out, "模型服务调用失败（HTTP " + upstream.statusCode() + "）");
            return;
        }

        StringBuilder answer = new StringBuilder();
        boolean aborted = false;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(upstream.body(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.startsWith("data:")) {
                    continue;
                }
                String data = line.substring(5).trim();
                if (data.isEmpty()) {
                    continue;
                }
                if ("[DONE]".equals(data)) {
                    break;
                }
                String piece;
                try {
                    JsonNode root = objectMapper.readTree(data);
                    JsonNode contentNode = root.path("choices").path(0).path("delta").path("content");
                    if (!contentNode.isString()) {
                        continue;
                    }
                    piece = contentNode.stringValue();
                } catch (Exception parseError) {
                    // 忽略模型服务发送的非 JSON 数据行
                    continue;
                }
                if (piece.isEmpty()) {
                    continue;
                }
                answer.append(piece);
                try {
                    sendEvent(out, "delta", Map.of("content", piece));
                } catch (IOException clientGone) {
                    // 前端点击了停止生成或关闭页面，停止向上游发送并放弃本轮历史
                    aborted = true;
                    break;
                }
            }
        } catch (IOException readError) {
            if (!aborted) {
                sendFault(out, "模型服务读取失败: " + readError.getMessage());
            }
            return;
        }

        if (aborted) {
            return;
        }

        try {
            sendEvent(out, "done", Map.of());
        } catch (IOException clientGone) {
            // done 没有发出去，说明客户端中途断开，本轮不写入历史
            return;
        }

        // 只有完整成功的一轮才写入会话历史，并只保留最近三轮
        List<Map<String, String>> updated = new ArrayList<>(history);
        updated.add(Map.of("role", "user", "content", text));
        updated.add(Map.of("role", "assistant", "content", answer.toString()));
        while (updated.size() > MAX_ROUNDS * 2) {
            updated.remove(0);
        }
        session.setAttribute(HISTORY_KEY, updated);
    }

    private void sendFault(OutputStream out, String message) {
        try {
            sendEvent(out, "fault", Map.of("message", message == null ? "生成失败" : message));
        } catch (IOException ignored) {
        }
    }

    private void sendEvent(OutputStream out, String event, Object data) throws IOException {
        String json;
        try {
            json = objectMapper.writeValueAsString(data);
        } catch (Exception e) {
            json = "{}";
        }
        String sse = "event: " + event + "\n"
                + "data: " + json.replace("\r", " ").replace("\n", " ") + "\n\n";
        out.write(sse.getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
