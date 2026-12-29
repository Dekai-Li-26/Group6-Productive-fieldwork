package com.lidekai.smartpool.ai;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * AI 助手模块使用的数据结构（只在本模块内使用）。
 */
public final class AiDtos {

    private AiDtos() {
    }

    /** 流式提问请求体：text 为用户问题。 */
    public record AskRequest(String text) {
    }

    /** 确认请求体：confirmId 为 confirm 事件里给出的待确认操作编号。 */
    public record ConfirmRequest(String confirmId) {
    }

    /** 对话历史中的一条消息（只保存 user / assistant 的正文，用于多轮上下文）。 */
    public record HistoryMessage(String role, String content) implements Serializable {
    }

    /**
     * 待确认的写操作（预约或取消预约）。由工具在 AI 问答中生成，
     * 用户在前端点击确认后才由后端重新校验并执行。
     * type：CREATE_BOOKING（预约）/ CANCEL_BOOKING（取消预约）。
     */
    public record PendingAction(
            String confirmId,
            String type,
            String title,
            String summary,
            List<Detail> details,
            Map<String, Object> params
    ) implements Serializable {
    }

    /** 确认卡片里的一行信息。 */
    public record Detail(String label, String value) implements Serializable {
    }

    /**
     * 发给页面的确认卡片（不含内部参数）。
     * confirmId 在点击确认时回传给 POST /api/chat/confirm。
     */
    public record ConfirmCard(
            String confirmId,
            String type,
            String title,
            String summary,
            List<Detail> details
    ) {
    }

    /**
     * 一次实际发生的工具调用记录（供页面展示和排查问题）：
     * name 为工具名，params 为模型给出的参数，result 为工具返回给模型的结果。
     */
    public record ToolEvent(String name, String params, String result) {
    }

    /** 一次提问的结果汇总（写日志/测试用）。 */
    public record AskResult(List<PendingAction> pendingActions, List<ToolEvent> toolEvents, String answer) {
    }
}
