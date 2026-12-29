package com.lidekai.smartpool.ai;

import jakarta.servlet.http.HttpSession;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 对话上下文和待确认操作的存放：都放在当前浏览器的 HttpSession 里（与登录身份绑定）。
 * - AI_CHAT_HISTORY：最近三轮完整问答（每轮一问一答），超过三轮时移除最早的一轮；
 * - AI_PENDING_ACTIONS：AI 生成、等待用户点击确认的预约/取消操作，确认（或清空上下文）后移除。
 */
public final class AiSessionStore {

    private static final String HISTORY_KEY = "SMART_POOL_AI_CHAT_HISTORY";
    private static final String PENDING_KEY = "SMART_POOL_AI_PENDING_ACTIONS";

    /** 发给模型的前文最多保留 3 轮（6 条消息）。 */
    public static final int MAX_HISTORY_MESSAGES = 6;

    private AiSessionStore() {
    }

    @SuppressWarnings("unchecked")
    public static List<AiDtos.HistoryMessage> history(HttpSession session) {
        Object value = session.getAttribute(HISTORY_KEY);
        if (value instanceof List<?> list) {
            return (List<AiDtos.HistoryMessage>) list;
        }
        List<AiDtos.HistoryMessage> created = new ArrayList<>();
        session.setAttribute(HISTORY_KEY, created);
        return created;
    }

    /** 一轮回答完整生成后才把问题和回答一起写入；超过三轮移除最早一问一答。 */
    public static synchronized void addRound(HttpSession session, String question, String answer) {
        List<AiDtos.HistoryMessage> list = history(session);
        list.add(new AiDtos.HistoryMessage("user", question));
        list.add(new AiDtos.HistoryMessage("assistant", answer));
        while (list.size() > MAX_HISTORY_MESSAGES) {
            list.remove(0);
        }
        session.setAttribute(HISTORY_KEY, list);
    }

    public static synchronized void clearHistory(HttpSession session) {
        session.removeAttribute(HISTORY_KEY);
    }

    @SuppressWarnings("unchecked")
    public static Map<String, StoredAction> pending(HttpSession session) {
        Object value = session.getAttribute(PENDING_KEY);
        if (value instanceof Map<?, ?> map) {
            return (Map<String, StoredAction>) map;
        }
        Map<String, StoredAction> created = new LinkedHashMap<>();
        session.setAttribute(PENDING_KEY, created);
        return created;
    }

    /** 保存本次生成、等待用户确认的操作（记录所属用户，确认时再次核对）。 */
    public static synchronized void addPending(HttpSession session, Long ownerId, AiDtos.PendingAction action) {
        Map<String, StoredAction> map = pending(session);
        map.put(action.confirmId(), new StoredAction(ownerId, action));
        session.setAttribute(PENDING_KEY, map);
    }

    public static synchronized StoredAction takePending(HttpSession session, String confirmId) {
        if (confirmId == null) {
            return null;
        }
        Map<String, StoredAction> map = pending(session);
        StoredAction action = map.remove(confirmId);
        session.setAttribute(PENDING_KEY, map);
        return action;
    }

    public static synchronized boolean discardPending(HttpSession session, String confirmId) {
        if (confirmId == null) {
            return false;
        }
        Map<String, StoredAction> map = pending(session);
        StoredAction removed = map.remove(confirmId);
        session.setAttribute(PENDING_KEY, map);
        return removed != null;
    }

    public static synchronized void clearPending(HttpSession session) {
        session.removeAttribute(PENDING_KEY);
    }

    /** 待确认操作及其所属用户：确认时校验当前登录用户就是生成操作的人。 */
    public record StoredAction(Long ownerId, AiDtos.PendingAction action) implements java.io.Serializable {
    }
}
