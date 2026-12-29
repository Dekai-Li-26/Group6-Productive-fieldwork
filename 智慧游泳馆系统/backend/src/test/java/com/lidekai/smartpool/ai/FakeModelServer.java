package com.lidekai.smartpool.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * 测试用的“假模型服务”：实现 OpenAI 兼容的 /v1/chat/completions 流式接口，不访问外网。
 * 按用户最后一条问题（或工具结果）决定返回普通文本还是工具调用，便于验证 AI 模块完整链路：
 * 普通聊天、check_availability / list_my_bookings / create_booking / cancel_booking /
 * list_on_duty_staff / list_pending_cleaning_tasks 工具调用、确认操作、JSON 意图模式。
 * 同时记录收到的每次请求，供测试核对 messages、tools、tool_choice 等。
 */
public class FakeModelServer implements AutoCloseable {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpServer server;
    private final List<JsonNode> requests = new CopyOnWriteArrayList<>();
    /** 为 true 时对带 tools 的请求返回 400（模拟模型服务不支持 function calling）。 */
    private final boolean rejectTools;
    /** 为 true 时第一个请求直接返回 500（模拟模型服务错误）。 */
    private boolean failNextWith500;
    /** 流式文本片段之间的延迟（毫秒），用于手动验证“逐字流式”的到达时间；默认 0。 */
    private long slowDelayMs;

    public FakeModelServer() throws IOException {
        this(false);
    }

    public FakeModelServer(boolean rejectTools) throws IOException {
        this.rejectTools = rejectTools;
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        this.server.setExecutor(Executors.newCachedThreadPool());
        this.server.createContext("/v1/chat/completions", this::handle);
        this.server.start();
    }

    /** 与尚云服务地址一致，带 /v1；客户端会在后面追加 /chat/completions。 */
    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    public void stop() {
        server.stop(0);
    }

    @Override
    public void close() {
        stop();
    }

    public List<JsonNode> requests() {
        return requests;
    }

    public JsonNode lastRequest() {
        return requests.get(requests.size() - 1);
    }

    public void clear() {
        requests.clear();
    }

    public void failNextWith500() {
        this.failNextWith500 = true;
    }

    public void setSlowDelayMs(long slowDelayMs) {
        this.slowDelayMs = slowDelayMs;
    }

    private void handle(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        JsonNode request = JSON.readTree(body);
        requests.add(request);
        synchronized (this) {
            if (failNextWith500) {
                failNextWith500 = false;
                exchange.sendResponseHeaders(500, -1);
                exchange.close();
                return;
            }
        }
        if (rejectTools && request.has("tools") && request.path("tools").size() > 0) {
            byte[] error = "{\"error\":{\"message\":\"This model does not support tools\",\"type\":\"invalid_request_error\"}}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(400, error.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(error);
            }
            return;
        }

        String model = request.path("model").asText("");
        boolean stream = request.path("stream").asBoolean(false);
        String question = lastUserMessage(request);
        boolean lastIsTool = lastMessageIsTool(request);
        try {
            if (lastIsTool || question.contains("工具返回结果")) {
                writeText(exchange, stream, model, "根据工具结果整理完毕。");
                return;
            }
            switch (classify(question)) {
                case "availability" -> writeToolCall(exchange, stream, model, "call_avail", "check_availability",
                        "{\"poolId\":2,\"date\":\"" + nextDay() + "\",\"slot\":\"AFTERNOON\"}");
                case "availabilityAll" -> writeToolCall(exchange, stream, model, "call_avail_all", "check_availability",
                        "{\"date\":\"" + nextDay() + "\",\"slot\":\"AFTERNOON\"}");
                case "myBookings" -> writeToolCall(exchange, stream, model, "call_my", "list_my_bookings", "{}");
                case "create" -> writeToolCall(exchange, stream, model, "call_create", "create_booking",
                        "{\"poolId\":2,\"date\":\"" + nextDay() + "\",\"slot\":\"AFTERNOON\"}");
                case "cancel" -> writeToolCall(exchange, stream, model, "call_cancel", "cancel_booking",
                        "{\"bookingId\":1}");
                case "staff" -> writeToolCall(exchange, stream, model, "call_staff", "list_on_duty_staff",
                        "{\"poolId\":1}");
                case "cleaning" -> writeToolCall(exchange, stream, model, "call_clean", "list_pending_cleaning_tasks",
                        "{\"poolId\":1}");
                case "error500" -> {
                    exchange.sendResponseHeaders(500, -1);
                    exchange.close();
                }
                case "intentAvailability" -> writeText(exchange, stream, model,
                        "{\"action\":\"check_availability\",\"params\":{\"poolId\":2,\"date\":\"" + nextDay()
                                + "\",\"slot\":\"AFTERNOON\"}}");
                default -> writeText(exchange, stream, model, "你好，我是智慧游泳馆的 AI 助手。");
            }
        } catch (IOException e) {
            exchange.close();
        }
    }

    private static String classify(String question) {
        if (question.contains("JSON意图余量") || question.contains("意图演示")) {
            return "intentAvailability";
        }
        if (question.contains("余量") || question.contains("还有位置") || question.contains("还剩") || question.contains("有没有位置")) {
            return question.contains("全部") || question.contains("所有") || question.contains("哪些") ? "availabilityAll" : "availability";
        }
        if (question.contains("我的预约") || question.contains("我预约了哪些") || question.contains("预约了哪些")) {
            return "myBookings";
        }
        if (question.contains("取消")) {
            return "cancel";
        }
        if (question.contains("预约") || question.contains("预订")) {
            return "create";
        }
        if (question.contains("在岗") || question.contains("救生员") || question.contains("教练")) {
            return "staff";
        }
        if (question.contains("保洁")) {
            return "cleaning";
        }
        if (question.contains("出错")) {
            return "error500";
        }
        return "chat";
    }

    private static String nextDay() {
        return java.time.LocalDate.now().plusDays(1).toString();
    }

    private static String lastUserMessage(JsonNode request) {
        String last = "";
        for (JsonNode m : request.path("messages")) {
            if ("user".equals(m.path("role").asText())) {
                last = m.path("content").asText("");
            }
        }
        return last;
    }

    private static boolean lastMessageIsTool(JsonNode request) {
        JsonNode messages = request.path("messages");
        if (messages.isEmpty()) {
            return false;
        }
        return "tool".equals(messages.get(messages.size() - 1).path("role").asText());
    }

    private static void writeToolCall(HttpExchange exchange, boolean stream, String model, String callId,
                                      String name, String arguments) throws IOException {
        if (!stream) {
            ObjectNode root = JSON.createObjectNode();
            root.put("id", "chatcmpl-fake");
            root.put("object", "chat.completion");
            root.put("created", 1700000000);
            root.put("model", model);
            ArrayNode choices = root.putArray("choices");
            ObjectNode choice = choices.addObject();
            choice.put("index", 0);
            ObjectNode message = choice.putObject("message");
            message.put("role", "assistant");
            message.putNull("content");
            ArrayNode tcs = message.putArray("tool_calls");
            ObjectNode c = tcs.addObject();
            c.put("id", callId);
            c.put("type", "function");
            ObjectNode fn = c.putObject("function");
            fn.put("name", name);
            fn.put("arguments", arguments);
            choice.put("finish_reason", "tool_calls");
            writeJson(exchange, root);
            return;
        }
        exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
        exchange.sendResponseHeaders(200, 0);
        try (OutputStream out = exchange.getResponseBody()) {
            send(out, chunk(model, "{\"role\":\"assistant\",\"content\":\"\"}", null, null));
            ArrayNode calls = JSON.createArrayNode();
            ObjectNode call = calls.addObject();
            call.put("index", 0);
            call.put("id", callId);
            call.put("type", "function");
            ObjectNode fn = call.putObject("function");
            fn.put("name", name);
            fn.put("arguments", arguments);
            send(out, chunk(model, "{\"content\":null}", calls, "tool_calls"));
            send(out, chunk(model, "{}", null, "tool_calls"));
            send(out, "[DONE]");
        }
    }

    private void writeText(HttpExchange exchange, boolean stream, String model, String text) throws IOException {
        if (!stream) {
            ObjectNode root = JSON.createObjectNode();
            root.put("id", "chatcmpl-fake");
            root.put("object", "chat.completion");
            root.put("created", 1700000000);
            root.put("model", model);
            ArrayNode choices = root.putArray("choices");
            ObjectNode choice = choices.addObject();
            choice.put("index", 0);
            ObjectNode message = choice.putObject("message");
            message.put("role", "assistant");
            message.put("content", text);
            choice.put("finish_reason", "stop");
            writeJson(exchange, root);
            return;
        }
        exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
        exchange.sendResponseHeaders(200, 0);
        try (OutputStream out = exchange.getResponseBody()) {
            send(out, chunk(model, "{\"role\":\"assistant\",\"content\":\"\"}", null, null));
            int mid = Math.max(1, text.length() / 2);
            for (String piece : List.of(text.substring(0, mid), text.substring(mid))) {
                if (piece.isEmpty()) {
                    continue;
                }
                ObjectNode delta = JSON.createObjectNode();
                delta.put("content", piece);
                send(out, chunk(model, delta.toString(), null, null));
                if (slowDelayMs > 0) {
                    try {
                        Thread.sleep(slowDelayMs);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
            send(out, chunk(model, "{}", null, "stop"));
            send(out, "[DONE]");
        }
    }

    private static void writeJson(HttpExchange exchange, ObjectNode root) throws IOException {
        byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static String chunk(String model, String deltaJson, ArrayNode toolCalls, String finishReason) {
        ObjectNode root = JSON.createObjectNode();
        root.put("id", "chatcmpl-fake");
        root.put("object", "chat.completion.chunk");
        root.put("created", 1700000000);
        root.put("model", model);
        ArrayNode choices = root.putArray("choices");
        ObjectNode choice = choices.addObject();
        choice.put("index", 0);
        ObjectNode delta = choice.putObject("delta");
        try {
            JsonNode parsed = JSON.readTree(deltaJson);
            delta.setAll((ObjectNode) parsed);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        if (toolCalls != null) {
            delta.set("tool_calls", toolCalls);
        }
        if (finishReason != null) {
            choice.put("finish_reason", finishReason);
        } else {
            choice.putNull("finish_reason");
        }
        return root.toString();
    }

    private static void send(OutputStream out, String data) throws IOException {
        out.write(("data: " + data + "\n\n").getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    /** 只用于测试：统计最后一个请求中某工具定义是否存在。 */
    public boolean lastRequestHasTool(String name) {
        if (requests.isEmpty()) {
            return false;
        }
        for (JsonNode t : requests.get(requests.size() - 1).path("tools")) {
            if (name.equals(t.path("function").path("name").asText())) {
                return true;
            }
        }
        return false;
    }

    /** 测试辅助：最后一个请求中的消息角色列表。 */
    public List<String> lastRequestRoles() {
        List<String> roles = new ArrayList<>();
        for (JsonNode m : requests.get(requests.size() - 1).path("messages")) {
            roles.add(m.path("role").asText());
        }
        return roles;
    }
}
