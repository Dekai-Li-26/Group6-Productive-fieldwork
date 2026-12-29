package com.lidekai.smartpool.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lidekai.smartpool.common.Constants;
import com.lidekai.smartpool.common.LoginUser;
import com.lidekai.smartpool.dto.BookingRequest;
import com.lidekai.smartpool.dto.BookingView;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.service.BookingService;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 智慧游泳馆 AI 助手核心服务（封越珩负责的模块）。
 *
 * 一次提问的流程：
 * 1. 从 Session 取得当前登录用户（{@link LoginUser}），把系统提示词 + 最近三轮历史 + 本轮问题发给模型；
 * 2. 交互模式（ai.mode）：
 *    - 默认 auto：普通聊天走“不带 tools 的流式通道”（{@link #runJsonIntentMode} 的智能流式），
 *      模型逐字输出，满足任务书“普通聊天：流式输出”；
 *    - 命中业务关键词的问题走 function calling（{@link #runToolsMode}），把 {@link AiTools} 的 @Tool 方法注册给模型，
 *      由 Spring AI 的 ToolCallingAdvisor 执行工具并继续。
 *      注意：Spring AI 2.1.1 启用 tools 时会先聚合响应再输出，所以 tools 模式下页面是整段出现（不是逐字）；
 *    - 模型不支持 tools（返回 400）时会改用不带 tools 的流式 + JSON 意图通道：模型只输出一行 JSON 意图，后端解析后调用同一个工具；
 * 3. 回答片段以 SSE delta 事件发给页面；工具调用记录以 tool 事件、待确认操作以 confirm 事件发给页面；
 * 4. 写操作（预约/取消）只生成本 Session 的待确认操作，用户在前端点确认后由 {@link #confirm} 重新校验并调用业务 Service；
 * 5. 只有完整生成的回答才写入历史（最近三轮）；失败、停止生成不写入历史。
 */
@Service
public class AiChatService {

    private static final Logger log = LoggerFactory.getLogger(AiChatService.class);

    /** 单次提问最多字符数。 */
    public static final int MAX_QUESTION_LENGTH = 600;

    private final AiModelHolder modelHolder;
    private final AiTools aiTools;
    private final BookingService bookingService;
    private final SseWriter sse;
    /** Jackson 2 的 ObjectMapper 自行创建（Spring Boot 4 默认 JSON 是 Jackson 3，不提供这个 bean）。 */
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String mode;

    public AiChatService(AiModelHolder modelHolder, AiTools aiTools, BookingService bookingService,
                         SseWriter sse, @Value("${ai.mode:tools}") String mode) {
        this.modelHolder = modelHolder;
        this.aiTools = aiTools;
        this.bookingService = bookingService;
        this.sse = sse;
        this.mode = mode == null ? "tools" : mode.trim().toLowerCase();
    }

    /**
     * 处理一次提问，把 delta / tool / confirm / done / fault 事件写入 SSE 输出流。
     * out 写出失败（浏览器停止生成或关闭页面）时停止读取模型，不写入历史，不保存待确认操作。
     */
    public void chat(HttpSession session, LoginUser user, String rawText, OutputStream out) {
        String question = rawText == null ? "" : rawText.strip();
        if (question.isEmpty()) {
            safeFault(out, "问题不能为空，内容不能全为空格", false);
            return;
        }
        if (question.length() > MAX_QUESTION_LENGTH) {
            safeFault(out, "问题最多 " + MAX_QUESTION_LENGTH + " 个字符，请精简后再问", false);
            return;
        }
        if (!modelHolder.configured()) {
            safeFault(out, modelHolder.missingMessage(), false);
            return;
        }

        AiTurnContext turn = new AiTurnContext(user);
        List<AiDtos.HistoryMessage> history = new ArrayList<>(AiSessionStore.history(session));
        List<Message> messages = buildMessages(user, history, question, false);

        boolean toolsRequested = "tools".equals(mode);
        boolean jsonRequested = "json".equals(mode);
        boolean plainStream = jsonRequested || (!toolsRequested && !looksLikeBusiness(question));
        if (plainStream) {
            // 普通聊天 / JSON 意图模式：走不带 tools 的真流式通道，模型逐字返回；
            // 如果问题实际是业务请求，模型按提示词输出一行 JSON 意图，后端解析后调用同一个工具，再流式生成最终回答。
            runJsonIntentMode(session, user, question, out, turn, messages);
            return;
        }
        // tools 模式（显式配置 tools，或 auto 模式下问题命中业务关键词）：
        // Spring AI 2.1.1 在启用 tools 时会聚合响应后再输出文字，所以只用于业务请求；
        // 模型服务明确拒绝 tools 参数（400）时改用 JSON 意图模式再试一次。
        try {
            runToolsMode(session, user, question, out, turn, messages);
        } catch (ToolsNotSupportedException e) {
            log.info("模型服务不支持 tools，改用 JSON 意图模式：{}", e.getMessage());
            AiTurnContext fallbackTurn = new AiTurnContext(user);
            List<Message> jsonMessages = buildMessages(user, history, question, true);
            runJsonIntentMode(session, user, question, out, fallbackTurn, jsonMessages);
        }
    }

    /**
     * 判断问题是否“像业务请求”（查询余量、我的预约、预约、取消、在岗人员、保洁任务等）。
     * 命中则走 tools 模式（可靠但 Spring AI 不逐字输出）；否则走不带 tools 的流式通道（逐字输出）。
     * 这是一个粗判断：漏判时普通流式通道仍会把模型的 JSON 意图交给后端处理，不会丢业务能力。
     */
    static boolean looksLikeBusiness(String question) {
        if (question == null || question.isBlank()) {
            return false;
        }
        String q = question.strip();
        String[] keywords = {
                "余量", "名额", "剩余", "还剩", "还有位置", "还有空位", "有没有位置", "有空位", "位置",
                "可预约", "能预约", "能约", "可以预约", "能约到", "能订",
                "预约", "预订", "取消",
                "我的预约", "我预约", "我约了",
                "在岗", "救生员", "安全员", "教练",
                "保洁",
                "泳池", "号池", "池子"
        };
        for (String k : keywords) {
            if (q.contains(k)) {
                return true;
            }
        }
        return false;
    }

    /** 清空本次会话的上下文（历史问答）和尚未确认的待确认操作。 */
    public void clear(HttpSession session) {
        AiSessionStore.clearHistory(session);
        AiSessionStore.clearPending(session);
    }

    /** 当前会话的历史（不含密钥；供页面刷新后恢复历史记录，只返回本轮问答正文）。 */
    public List<AiDtos.HistoryMessage> history(HttpSession session) {
        return new ArrayList<>(AiSessionStore.history(session));
    }

    /**
     * 执行用户确认后的写操作。重新校验：
     * 1. 待确认操作存在且属于当前登录用户（身份来自 Session）；
     * 2. 调用业务 Service 重新校验容量、重复预约、时段是否开始等规则（BookingService 内完成）。
     * 确认后该待确认操作从 Session 移除，不能重复确认。
     */
    public BookingView confirm(HttpSession session, LoginUser user, String confirmId) {
        AiSessionStore.StoredAction stored = AiSessionStore.takePending(session, confirmId);
        if (stored == null) {
            throw new BusinessException(404, "待确认操作不存在或已过期，请重新让 AI 发起");
        }
        if (!Objects.equals(stored.ownerId(), user.id())) {
            throw new BusinessException(403, "不能确认其他用户的操作");
        }
        AiDtos.PendingAction action = stored.action();
        Map<String, Object> params = action.params() == null ? Map.of() : action.params();
        if ("CREATE_BOOKING".equals(action.type())) {
            Long poolId = toLong(params.get("poolId"));
            String date = params.get("date") == null ? null : String.valueOf(params.get("date"));
            String slot = params.get("slot") == null ? null : String.valueOf(params.get("slot"));
            if (poolId == null) {
                throw new BusinessException(400, "待确认操作缺少泳池信息，请重新让 AI 发起预约");
            }
            return bookingService.create(user.id(), new BookingRequest(poolId, date, slot));
        }
        if ("CANCEL_BOOKING".equals(action.type())) {
            Long bookingId = toLong(params.get("bookingId"));
            if (bookingId == null) {
                throw new BusinessException(400, "待确认操作缺少预约编号，请重新让 AI 发起取消");
            }
            return bookingService.cancel(user.id(), bookingId);
        }
        throw new BusinessException(400, "不支持的待确认操作类型");
    }

    // ---------------------------------------------------------------- 两种模型交互模式

    /** 工具调用模式（function calling）：ChatClient + @Tool，工具循环由 Spring AI 完成。 */
    private void runToolsMode(HttpSession session, LoginUser user, String question, OutputStream out,
                              AiTurnContext turn, List<Message> messages) {
        ChatClient client = modelHolder.chatClient();
        String answer = streamToSse(out, () -> client.prompt()
                .messages(messages)
                .tools(aiTools)
                .toolContext(Map.of(AiTurnContext.TOOL_CONTEXT_KEY, turn))
                .stream()
                .content(), true, true, null);

        if (answer != null) {
            AiSessionStore.addRound(session, question, answer);
            emitToolAndConfirm(session, user, out, turn);
            safeDone(out);
        }
    }

    /**
     * 不带 tools 的流式通道（普通聊天 / JSON 意图模式），真正做到逐字输出：
     * - 模型普通回答：从第一个片段起就以 delta 事件逐字发给页面；
     * - 模型输出一行 JSON 意图（{"action":"...","params":{...}}）：首个非空白字符是 `{` 时先缓冲、不显示，
     *   流结束后由后端解析并调用同一个工具，再把工具结果交给模型生成最终回答（第二次也走不带 tools 的流式通道，逐字输出）。
     * 这样普通聊天不受 Spring AI 启用 tools 后聚合响应的限制，业务请求仍能得到真实业务数据。
     */
    private void runJsonIntentMode(HttpSession session, LoginUser user, String question, OutputStream out,
                                   AiTurnContext turn, List<Message> messages) {
        ChatClient client = modelHolder.chatClient();
        String systemPrompt = AiSystemPrompt.forJsonIntent(user.realName(), roleLabel(user), LocalDate.now());
        List<Message> withSystem = new ArrayList<>();
        withSystem.add(new SystemMessage(systemPrompt));
        withSystem.addAll(messages.subList(1, messages.size()));

        AtomicBoolean buffered = new AtomicBoolean(false);
        String firstResult = streamSmart(out, () -> client.prompt()
                .messages(withSystem)
                .stream()
                .content(), buffered);
        if (firstResult == null) {
            return; // 出错或客户端断开：已给出原因
        }

        String firstText = firstResult.strip();
        if (!buffered.get()) {
            // 已经逐字发给页面
            if (firstText.isBlank()) {
                safeFault(out, "模型没有返回内容", true);
                return;
            }
            AiSessionStore.addRound(session, question, firstText);
            emitToolAndConfirm(session, user, out, turn);
            safeDone(out);
            return;
        }

        String json = extractIntentJson(firstText);
        if (json == null) {
            // 以 { 开头但不是合法意图（或只有空白）：作为普通文本一次性发给页面
            if (!firstResult.isBlank()) {
                try {
                    sse.delta(out, firstResult);
                } catch (IOException e) {
                    return; // 客户端已断开：不写入历史
                }
            } else {
                safeFault(out, "模型没有返回内容", true);
                return;
            }
            AiSessionStore.addRound(session, question, firstText);
            emitToolAndConfirm(session, user, out, turn);
            safeDone(out);
            return;
        }

        // 解析意图并调用工具
        Map<String, Object> toolResult = invokeIntent(json, turn);
        if (toolResult == null) {
            // 无法解析的 JSON：按普通回答显示
            try {
                sse.delta(out, firstResult);
            } catch (IOException e) {
                return;
            }
            AiSessionStore.addRound(session, question, firstText);
            emitToolAndConfirm(session, user, out, turn);
            safeDone(out);
            return;
        }
        String resultJson;
        try {
            resultJson = objectMapper.writeValueAsString(toolResult);
        } catch (Exception e) {
            resultJson = String.valueOf(toolResult);
        }
        // 第二次调用：把工具结果交给模型生成最终回答（同样不带 tools，逐字流式输出）
        List<Message> followUp = new ArrayList<>(withSystem);
        followUp.add(new AssistantMessage(json));
        followUp.add(new UserMessage("工具返回结果：" + resultJson
                + "\n请用简洁中文向用户说明结果，不要输出 JSON；如果是待确认操作，请提示用户点击页面上的确认卡片。"));
        AtomicBoolean secondBuffered = new AtomicBoolean(false);
        String answer = streamSmart(out, () -> client.prompt()
                .messages(followUp)
                .stream()
                .content(), secondBuffered);
        if (answer == null) {
            return;
        }
        if (secondBuffered.get()) {
            // 第二次回答又以 { 开头（少见）：作为普通文本发给页面
            if (!answer.isBlank()) {
                try {
                    sse.delta(out, answer);
                } catch (IOException e) {
                    return;
                }
            }
        }
        String answerText = answer.strip();
        if (answerText.isBlank()) {
            safeFault(out, "模型没有返回内容", true);
            return;
        }
        AiSessionStore.addRound(session, question, answerText);
        emitToolAndConfirm(session, user, out, turn);
        safeDone(out);
    }

    /**
     * 不启用 tools 的流式写出，边收边判断是否为 JSON 意图：
     * - 开头是 `{`（忽略前导空白）：先缓冲，不发送 delta，流结束后由调用方判断是否为意图 JSON；
     * - 开头是其它字符：立即把已收到的内容作为 delta 发出，之后的每个片段直接发 delta（逐字）；
     * - 客户端断开：取消订阅并返回 null（不写历史）。
     *
     * @param bufferedOut 输出参数：true 表示文本被缓冲、尚未发给页面；false 表示已经逐字发出
     * @return 完整回答文本；出错或客户端断开时返回 null（fault 已写出）
     */
    private String streamSmart(OutputStream out, java.util.function.Supplier<Flux<String>> fluxSupplier,
                               AtomicBoolean bufferedOut) {
        StringBuilder full = new StringBuilder();
        StringBuilder pending = new StringBuilder();
        CountDownLatch done = new CountDownLatch(1);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        AtomicBoolean errored = new AtomicBoolean(false);
        AtomicBoolean streaming = new AtomicBoolean(false);
        AtomicReference<Disposable> ref = new AtomicReference<>();
        AtomicReference<Throwable> errorRef = new AtomicReference<>();
        Flux<String> flux;
        try {
            flux = fluxSupplier.get();
        } catch (RuntimeException e) {
            safeFault(out, errorMessage(e), true);
            return null;
        }
        Disposable disposable = flux.subscribe(
                piece -> {
                    if (cancelled.get() || piece == null || piece.isEmpty()) {
                        return;
                    }
                    full.append(piece);
                    try {
                        if (streaming.get()) {
                            sse.delta(out, piece);
                            return;
                        }
                        pending.append(piece);
                        String s = pending.toString().stripLeading();
                        if (s.isEmpty()) {
                            return; // 只有空白，继续判断
                        }
                        if (s.startsWith("{")) {
                            return; // 可能是 JSON 意图，先缓冲不显示
                        }
                        // 普通文本：立即发送已收到内容，进入逐字流式
                        streaming.set(true);
                        sse.delta(out, pending.toString());
                        pending.setLength(0);
                    } catch (IOException e) {
                        cancelled.set(true);
                        Disposable d = ref.get();
                        if (d != null) {
                            d.dispose();
                        }
                        done.countDown();
                    }
                },
                error -> {
                    errorRef.set(error);
                    errored.set(true);
                    done.countDown();
                },
                done::countDown);
        ref.set(disposable);
        try {
            boolean finished = done.await(5, TimeUnit.MINUTES);
            if (!finished) {
                disposable.dispose();
                safeFault(out, "模型响应超时，请稍后重试", true);
                return null;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            disposable.dispose();
            return null;
        }
        if (cancelled.get()) {
            return null; // 停止生成：不写历史
        }
        if (errored.get()) {
            Throwable error = errorRef.get();
            safeFault(out, error == null ? "调用模型服务失败" : errorMessage(error), true);
            return null;
        }
        bufferedOut.set(!streaming.get());
        return full.toString();
    }

    /**
     * 订阅模型流并把文字片段写入 SSE。返回完整回答文本；客户端断开或失败时返回 null。
     * streaming 为 true 时立即写 delta；为 false 时只把文本记录到 buffer（JSON 意图模式先缓冲再判断）。
     * toolsMode 为 true 时，如果模型服务明确拒绝（400），抛出 ToolsNotSupportedException 让调用方改用 JSON 意图模式。
     */
    private String streamToSse(OutputStream out, java.util.function.Supplier<Flux<String>> fluxSupplier,
                               boolean streaming, boolean toolsMode, StringBuilder buffer) {
        StringBuilder full = buffer != null ? buffer : new StringBuilder();
        CountDownLatch done = new CountDownLatch(1);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        AtomicBoolean errored = new AtomicBoolean(false);
        AtomicReference<Disposable> ref = new AtomicReference<>();
        AtomicReference<Throwable> errorRef = new AtomicReference<>();
        Flux<String> flux;
        try {
            flux = fluxSupplier.get();
        } catch (RuntimeException e) {
            if (toolsMode) {
                throw new ToolsNotSupportedException(e.getMessage(), e);
            }
            safeFault(out, errorMessage(e), true);
            return null;
        }
        Disposable disposable = flux.subscribe(
                piece -> {
                    if (cancelled.get() || piece == null || piece.isEmpty()) {
                        return;
                    }
                    full.append(piece);
                    if (streaming) {
                        try {
                            sse.delta(out, piece);
                        } catch (IOException e) {
                            // 浏览器停止生成或断开：取消订阅并结束等待（不写历史，不发 done）
                            cancelled.set(true);
                            Disposable d = ref.get();
                            if (d != null) {
                                d.dispose();
                            }
                            done.countDown();
                        }
                    }
                },
                error -> {
                    errorRef.set(error);
                    errored.set(true);
                    done.countDown();
                },
                done::countDown);
        ref.set(disposable);
        try {
            boolean finished = done.await(5, TimeUnit.MINUTES);
            if (!finished) {
                disposable.dispose();
                safeFault(out, "模型响应超时，请稍后重试", true);
                return null;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            disposable.dispose();
            return null;
        }
        if (cancelled.get()) {
            return null; // 停止生成：不写历史
        }
        if (errored.get()) {
            Throwable error = errorRef.get();
            String message = error == null ? "调用模型服务失败" : errorMessage(error);
            if (toolsMode && isToolsUnsupported(error)) {
                throw new ToolsNotSupportedException(message, error);
            }
            safeFault(out, message, true);
            return null;
        }
        return full.toString();
    }
    private void emitToolAndConfirm(HttpSession session, LoginUser user, OutputStream out, AiTurnContext turn) {
        try {
            for (AiDtos.ToolEvent toolEvent : turn.toolEvents()) {
                sse.tool(out, toolEvent);
            }
            for (AiDtos.PendingAction action : turn.pendingActions()) {
                AiSessionStore.addPending(session, user.id(), action);
                sse.confirm(out, new AiDtos.ConfirmCard(action.confirmId(), action.type(),
                        action.title(), action.summary(), action.details()));
            }
        } catch (IOException e) {
            // 客户端断开：已生成的操作保留在 Session 里（页面重新加载后可继续确认）
        }
    }

    // ---------------------------------------------------------------- JSON 意图模式：解析与调用

    /** 从模型输出中取出 JSON 意图（整段就是一个 JSON 对象，允许前后有空白）。不是意图时返回 null。 */
    private String extractIntentJson(String text) {
        if (text == null) {
            return null;
        }
        String t = text.strip();
        if (!t.startsWith("{") || !t.endsWith("}")) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(t);
            if (node.isObject() && node.hasNonNull("action")) {
                return t;
            }
        } catch (Exception ignore) {
            // 不是合法 JSON
        }
        return null;
    }

    /**
     * 处理 {"action":"...","params":{...}}：调用对应的工具，返回工具结果。
     * 工具执行时会把 ToolEvent（以及待确认操作）记入 turn，后续随 SSE 发出。
     */
    private Map<String, Object> invokeIntent(String json, AiTurnContext turn) {
        try {
            JsonNode node = objectMapper.readTree(json);
            String action = node.path("action").asText("");
            JsonNode p = node.path("params");
            ToolContext ctx = new ToolContext(Map.of(AiTurnContext.TOOL_CONTEXT_KEY, turn));
            return switch (action) {
                case "check_availability" -> aiTools.checkAvailability(
                        toLong(p.get("poolId")), text(p.get("date")), text(p.get("slot")), ctx);
                case "list_my_bookings" -> aiTools.listMyBookings(ctx);
                case "create_booking" -> aiTools.createBooking(
                        toLong(p.get("poolId")), text(p.get("date")), text(p.get("slot")), ctx);
                case "cancel_booking" -> aiTools.cancelBooking(toLong(p.get("bookingId")), ctx);
                case "list_on_duty_staff" -> aiTools.listOnDutyStaff(toLong(p.get("poolId")), ctx);
                case "list_pending_cleaning_tasks" -> aiTools.listPendingCleaningTasks(toLong(p.get("poolId")), ctx);
                default -> null;
            };
        } catch (Exception e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- 消息组装与工具函数

    /**
     * 组装发给模型的消息：system（占位，调用时按模式替换成真正的系统提示词）+ 最近三轮问答 + 本轮问题。
     */
    private List<Message> buildMessages(LoginUser user, List<AiDtos.HistoryMessage> history,
                                        String question, boolean jsonMode) {
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(jsonMode
                ? AiSystemPrompt.forJsonIntent(user.realName(), roleLabel(user), LocalDate.now())
                : AiSystemPrompt.forTools(user.realName(), roleLabel(user), LocalDate.now())));
        for (AiDtos.HistoryMessage m : history) {
            if ("user".equals(m.role())) {
                messages.add(new UserMessage(m.content()));
            } else if ("assistant".equals(m.role()) && m.content() != null && !m.content().isBlank()) {
                messages.add(new AssistantMessage(m.content()));
            }
        }
        messages.add(new UserMessage(question));
        return messages;
    }

    private static String roleLabel(LoginUser user) {
        return user.hasAdminRole() ? "管理员" : "普通用户";
    }

    private static Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value).strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String text(JsonNode node) {
        return node == null || node.isNull() ? null : node.asText();
    }

    // ---------------------------------------------------------------- 错误处理与 SSE 辅助

    private void safeFault(OutputStream out, String message, boolean retryable) {
        try {
            sse.fault(out, message, retryable);
        } catch (IOException ignore) {
            // 客户端已断开
        }
    }

    private void safeDone(OutputStream out) {
        try {
            sse.done(out);
        } catch (IOException ignore) {
            // 客户端已断开
        }
    }

    /** 把模型服务异常转换成给用户看的原因（不含密钥）。 */
    private static String errorMessage(Throwable error) {
        String message = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
        message = message.replaceAll("\\s+", " ").strip();
        if (message.contains("401") || message.toLowerCase().contains("unauthorized")) {
            return "模型服务返回 401：授权失败，请检查后端的 OPENAI_API_KEY 是否正确";
        }
        if (message.contains("403") || message.toLowerCase().contains("forbidden")) {
            return "模型服务返回 403：账号没有权限使用该模型";
        }
        if (message.contains("404") || message.toLowerCase().contains("not found")) {
            return "模型服务返回 404：模型名称不存在，请检查 OPENAI_MODEL";
        }
        if (message.contains("429") || message.toLowerCase().contains("rate limit")) {
            return "模型服务返回 429：请求过于频繁或额度不足，请稍后重试";
        }
        if (message.toLowerCase().contains("timeout") || message.contains("timed out")) {
            return "模型服务响应超时，请稍后重试";
        }
        return "模型服务调用失败："
                + (message.length() > 200 ? message.substring(0, 200) + "…" : message);
    }

    /**
     * 判断异常是否像“模型服务不支持 tools/function calling”：
     * 模型服务对带 tools 的请求返回 400（不认识的参数）时，改用 JSON 意图模式再试；
     * 其它错误（401/404/429/超时等）不重试，直接提示原因。
     */
    private static boolean isToolsUnsupported(Throwable error) {
        if (error == null) {
            return false;
        }
        Throwable t = error;
        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        String m = t.getMessage() == null ? "" : t.getMessage().toLowerCase();
        return m.contains("400") || m.contains("bad request") || m.contains("invalid");
    }

    /** 模型服务不支持 tools 时抛出，由 chat 捕获后改用 JSON 意图模式。 */
    static final class ToolsNotSupportedException extends RuntimeException {
        ToolsNotSupportedException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
