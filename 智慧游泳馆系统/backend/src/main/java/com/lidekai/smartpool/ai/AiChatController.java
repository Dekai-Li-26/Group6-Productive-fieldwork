package com.lidekai.smartpool.ai;

import com.lidekai.smartpool.common.LoginUser;
import com.lidekai.smartpool.common.Result;
import com.lidekai.smartpool.dto.BookingView;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.service.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.OutputStream;
import java.util.List;

/**
 * AI 助手接口（封越珩负责的模块）。
 *
 * 沿用之前对话助手工程的接口约定（都需要登录，用户身份来自 Session）：
 *   POST /api/chat/stream   {"text":"明天下午 2 号池还有位置吗？"}  SSE 流式回答
 *   POST /api/chat/clear    清空本次会话上下文
 * 本模块新增的业务确认接口：
 *   POST /api/chat/confirm  {"confirmId":"..."}  用户确认后由后端重新校验并执行预约/取消
 *   GET  /api/chat/history  当前会话的历史问答（刷新页面后恢复显示用）
 *
 * SSE 事件：delta（文字片段）、tool（实际工具调用）、confirm（待确认操作卡片）、done（完成）、fault（失败原因）。
 */
@RestController
@RequestMapping("/api/chat")
public class AiChatController {

    private final AiChatService aiChatService;
    private final AuthService authService;

    public AiChatController(AiChatService aiChatService, AuthService authService) {
        this.aiChatService = aiChatService;
        this.authService = authService;
    }

    /**
     * 流式提问：一次请求建立连接后连续发送 SSE 事件。
     * 请求体 {"text":"..."}。用户身份从 Session 获取，请求体中不接受 userId/role。
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public StreamingResponseBody stream(@RequestBody(required = false) AiDtos.AskRequest request,
                                        HttpSession session, HttpServletResponse response) {
        LoginUser user = authService.current(session);
        String text = request == null ? null : request.text();
        response.setContentType("text/event-stream;charset=UTF-8");
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        return outputStream -> aiChatService.chat(session, user, text, outputStream);
    }

    /** 清空本次会话上下文：清除最近三轮历史问答和尚未确认的待确认操作。 */
    @PostMapping("/clear")
    public Result<Void> clear(HttpSession session) {
        authService.current(session);
        aiChatService.clear(session);
        return Result.ok();
    }

    /**
     * 确认待确认操作（预约/取消预约）。
     * 用户在前端点确认卡片后调用；后端用 Session 里的当前用户重新校验权限、容量、重复预约后再执行。
     */
    @PostMapping("/confirm")
    public Result<BookingView> confirm(@RequestBody(required = false) AiDtos.ConfirmRequest request,
                                       HttpSession session) {
        LoginUser user = authService.current(session);
        String confirmId = request == null ? null : request.confirmId();
        if (confirmId == null || confirmId.isBlank()) {
            throw new BusinessException(400, "缺少待确认操作编号 confirmId");
        }
        return Result.ok(aiChatService.confirm(session, user, confirmId.trim()));
    }

    /** 当前会话的历史问答（刷新页面后恢复显示，只包含命中的问答正文，不含密钥）。 */
    @GetMapping("/history")
    public Result<List<AiDtos.HistoryMessage>> history(HttpSession session) {
        authService.current(session);
        return Result.ok(aiChatService.history(session));
    }
}
