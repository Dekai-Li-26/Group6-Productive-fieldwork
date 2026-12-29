package com.lidekai.smartpool.ai;

import com.lidekai.smartpool.common.LoginUser;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 一次 AI 提问的上下文：当前登录用户（来自 HttpSession）、本次生成的待确认操作和工具调用记录。
 * 通过 Spring AI 的 ToolContext 传给工具方法，工具方法只调用业务 Service/公共 Mapper，
 * 不直接改数据库；写操作只生成待确认操作，由用户在前端确认后执行。
 */
public class AiTurnContext {

    /** ToolContext 中保存本对象的键。 */
    public static final String TOOL_CONTEXT_KEY = "aiTurn";

    private final LoginUser loginUser;
    private final List<AiDtos.PendingAction> pendingActions = new CopyOnWriteArrayList<>();
    private final List<AiDtos.ToolEvent> toolEvents = new CopyOnWriteArrayList<>();

    public AiTurnContext(LoginUser loginUser) {
        this.loginUser = loginUser;
    }

    public LoginUser loginUser() {
        return loginUser;
    }

    public List<AiDtos.PendingAction> pendingActions() {
        return pendingActions;
    }

    public List<AiDtos.ToolEvent> toolEvents() {
        return toolEvents;
    }

    public void addPendingAction(AiDtos.PendingAction action) {
        pendingActions.add(action);
    }

    public void addToolEvent(AiDtos.ToolEvent event) {
        toolEvents.add(event);
    }
}
