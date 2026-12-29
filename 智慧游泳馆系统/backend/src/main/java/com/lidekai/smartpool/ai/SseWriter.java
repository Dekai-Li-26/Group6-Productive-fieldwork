package com.lidekai.smartpool.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * SSE 事件写出。格式与之前对话助手工程一致：event 是事件名，data 是 JSON 内容，空行分隔。
 * 事件类型：
 *   delta   文字片段 {"text":"..."}
 *   tool    实际发生的工具调用 {"name":"...","params":"...","result":"..."}
 *   confirm 待确认操作卡片 {"confirmId":"...","type":"...","title":"...","summary":"...","details":[...]}
 *   done    回答完成 {"ok":true}
 *   fault   失败 {"message":"...","retryable":false}
 */
@Component
public class SseWriter {

    /** 使用 Jackson 2 的 ObjectMapper 自行创建（Spring Boot 4 默认 JSON 是 Jackson 3，不提供这个 bean）。 */
    private final ObjectMapper objectMapper = new ObjectMapper();

    public void send(OutputStream out, String event, Object data) throws IOException {
        String json = data instanceof String s ? s : objectMapper.writeValueAsString(data);
        String text = "event: " + event + "\ndata: " + json + "\n\n";
        out.write(text.getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    public void delta(OutputStream out, String text) throws IOException {
        send(out, "delta", java.util.Map.of("text", text));
    }

    public void tool(OutputStream out, AiDtos.ToolEvent toolEvent) throws IOException {
        send(out, "tool", toolEvent);
    }

    public void confirm(OutputStream out, AiDtos.ConfirmCard card) throws IOException {
        send(out, "confirm", card);
    }

    public void done(OutputStream out) throws IOException {
        send(out, "done", java.util.Map.of("ok", true));
    }

    public void fault(OutputStream out, String message, boolean retryable) throws IOException {
        send(out, "fault", java.util.Map.of("message", message, "retryable", retryable));
    }
}
