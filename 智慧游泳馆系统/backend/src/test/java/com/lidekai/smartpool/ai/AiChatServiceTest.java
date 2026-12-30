package com.lidekai.smartpool.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lidekai.smartpool.common.LoginUser;
import com.lidekai.smartpool.dto.BookingRequest;
import com.lidekai.smartpool.dto.BookingView;
import com.lidekai.smartpool.dto.PoolAvailability;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.mapper.CleaningTaskMapper;
import com.lidekai.smartpool.service.BookingService;
import com.lidekai.smartpool.service.PoolService;
import com.lidekai.smartpool.service.StaffService;
import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientImpl;
import com.openai.core.ClientOptions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient;
import org.springframework.mock.web.MockHttpSession;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * AI 助手集成测试：真实的 AiChatService / AiTools / SseWriter / AiSessionStore + 假模型服务（不访问外网），
 * 业务 Service 用 Mockito 模拟。验证：普通聊天、工具调用、待确认操作、确认后执行、失败提示、
 * 停止生成不写历史、JSON 意图模式以及模型服务不支持 tools 时自动退回 JSON 模式。
 */
class AiChatServiceTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static FakeModelServer fake;
    private static OpenAIClient openAiClient;

    private BookingService bookingService;
    private StaffService staffService;
    private PoolService poolService;
    private CleaningTaskMapper cleaningTaskMapper;
    private MockHttpSession session;
    private LoginUser user;
    private AiChatService service;

    @BeforeAll
    static void startFake() throws Exception {
        fake = new FakeModelServer();
        openAiClient = new OpenAIClientImpl(ClientOptions.builder()
                .baseUrl(fake.baseUrl())
                .apiKey("test-key")
                .httpClient(SpringAiOpenAiHttpClient.builder().build())
                .maxRetries(0)
                .build());
    }

    @AfterAll
    static void stopFake() {
        fake.stop();
    }

    @BeforeEach
    void setUp() {
        fake.clear();
        bookingService = mock(BookingService.class);
        staffService = mock(StaffService.class);
        poolService = mock(PoolService.class);
        cleaningTaskMapper = mock(CleaningTaskMapper.class);
        session = new MockHttpSession();
        user = new LoginUser(2L, "user", "演示用户", "USER");
        AiTools tools = new AiTools(bookingService, staffService, poolService, cleaningTaskMapper);
        ChatClient.Builder builder = ChatClient.builder(testModel(fake));
        AiModelHolder holder = AiModelHolder.configured(builder.build(), "fake-model");
        service = new AiChatService(holder, tools, bookingService, new SseWriter(), "tools");
    }

    private static OpenAiChatModel testModel(FakeModelServer server) {
        OpenAIClient client = new OpenAIClientImpl(ClientOptions.builder()
                .baseUrl(server.baseUrl())
                .apiKey("test-key")
                .httpClient(SpringAiOpenAiHttpClient.builder().build())
                .maxRetries(0)
                .build());
        return OpenAiChatModel.builder()
                .openAiClient(client)
                .openAiClientAsync(client.async())
                .options(OpenAiChatOptions.builder().model("fake-model").build())
                .build();
    }

    private record Event(String name, String data) {
    }

    private List<Event> parse(String sse) {
        List<Event> list = new ArrayList<>();
        for (String block : sse.split("\\r?\\n\\r?\\n")) {
            String name = null;
            StringBuilder data = new StringBuilder();
            for (String line : block.split("\\r?\\n")) {
                if (line.startsWith("event:")) {
                    name = line.substring(6).strip();
                } else if (line.startsWith("data:")) {
                    data.append(line.substring(5).strip());
                }
            }
            if (name != null) {
                list.add(new Event(name, data.toString()));
            }
        }
        return list;
    }

    private List<Event> chat(String text) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        service.chat(session, user, text, out);
        return parse(out.toString(StandardCharsets.UTF_8));
    }

    private static String deltaText(List<Event> events) {
        StringBuilder sb = new StringBuilder();
        for (Event e : events) {
            if ("delta".equals(e.name())) {
                try {
                    sb.append(JSON.readTree(e.data()).path("text").asText());
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
            }
        }
        return sb.toString();
    }

    private static List<Event> events(List<Event> events, String name) {
        return events.stream().filter(e -> e.name().equals(name)).toList();
    }

    // ---------------------------------------------------------------- 普通聊天与历史

    @Test
    void normalChatStreamsDeltasAndSavesHistory() throws Exception {
        List<Event> events = chat("你好");
        assertEquals("你好，我是智慧游泳馆的 AI 助手。", deltaText(events));
        assertEquals(1, events(events, "done").size());
        assertEquals(0, events(events, "fault").size());
        // 请求消息：system + user
        assertEquals(List.of("system", "user"), fake.lastRequestRoles());
        // 历史保存一问一答
        List<AiDtos.HistoryMessage> history = service.history(session);
        assertEquals(2, history.size());
        assertEquals("你好", history.get(0).content());
        assertEquals("你好，我是智慧游泳馆的 AI 助手。", history.get(1).content());
        // 工具定义已随请求发送
        assertTrue(fake.lastRequestHasTool("check_availability"));
        assertTrue(fake.lastRequestHasTool("list_my_bookings"));
        assertTrue(fake.lastRequestHasTool("create_booking"));
        assertTrue(fake.lastRequestHasTool("cancel_booking"));
        // 系统提示词包含当前用户角色和日期
        String system = fake.lastRequest().path("messages").get(0).path("content").asText();
        assertTrue(system.contains("演示用户"));
        assertTrue(system.contains(LocalDate.now().toString()));
        assertTrue(system.contains("普通用户"));
    }

    @Test
    void historyKeepsOnlyThreeRounds() {
        for (int i = 1; i <= 4; i++) {
            chat("第" + i + "个问题");
        }
        // 第 4 个问题发出时，历史里有第 1~3 轮（第 4 轮完成后才移除第 1 轮）
        assertTrue(fake.lastRequest().path("messages").toString().contains("第1个问题"));
        // 只保留最近 3 轮（6 条）
        assertEquals(6, service.history(session).size());
        assertEquals("第2个问题", service.history(session).get(0).content());
        // 第 5 个问题发出时，上下文里不再出现第 1 个问题
        chat("第5个问题");
        String all = fake.lastRequest().path("messages").toString();
        assertFalse(all.contains("第1个问题"));
        assertTrue(all.contains("第2个问题"));
        assertTrue(all.contains("第5个问题"));
    }

    @Test
    void clearContextRemovesHistoryAndPendingActions() {
        chat("你好");
        assertFalse(service.history(session).isEmpty());
        service.clear(session);
        assertTrue(service.history(session).isEmpty());
    }

    // ---------------------------------------------------------------- 工具调用：查询

    @Test
    void checkAvailabilityToolIsCalledAndReported() throws Exception {
        String date = LocalDate.now().plusDays(1).toString();
        when(bookingService.availability(2L, date, "AFTERNOON"))
                .thenReturn(new PoolAvailability(2L, 2, "训练池", 20, 0, date, "AFTERNOON", 3, 17, true));

        List<Event> events = chat("明天下午 2 号池还有位置吗？");

        assertTrue(deltaText(events).startsWith("根据工具结果整理完毕"));
        List<Event> tools = events(events, "tool");
        assertEquals(1, tools.size());
        JsonNode tool = JSON.readTree(tools.get(0).data());
        assertEquals("check_availability", tool.path("name").asText());
        JsonNode result = JSON.readTree(tool.path("result").asText());
        assertTrue(result.path("ok").asBoolean());
        assertEquals(17, result.path("pools").get(0).path("remaining").asInt());
        // 两次模型请求：第一次带 tools，第二次带 tool 结果
        assertEquals(2, fake.requests().size());
        assertNotNull(fake.lastRequest().path("messages").get(fake.lastRequest().path("messages").size() - 1));
        assertEquals("tool", fake.lastRequestRoles().get(fake.lastRequestRoles().size() - 1));
    }

    @Test
    void checkAvailabilityWithoutPoolIdQueriesAllPools() throws Exception {
        String date = LocalDate.now().plusDays(1).toString();
        when(bookingService.availabilityAll(date, "AFTERNOON")).thenReturn(List.of(
                new PoolAvailability(1L, 1, "标准池", 40, 0, date, "AFTERNOON", 2, 38, true),
                new PoolAvailability(2L, 2, "训练池", 20, 0, date, "AFTERNOON", 3, 17, true)));

        List<Event> events = chat("今天全部泳池余量怎么样");
        List<Event> tools = events(events, "tool");
        assertEquals(1, tools.size());
        JsonNode result = JSON.readTree(JSON.readTree(tools.get(0).data()).path("result").asText());
        assertEquals(2, result.path("pools").size());
    }

    @Test
    void listMyBookingsToolUsesSessionUser() throws Exception {
        when(bookingService.myBookings(2L)).thenReturn(List.of(
                new BookingView(1L, 2L, "演示用户", 2L, "训练池", LocalDate.now().plusDays(1).toString(),
                        "AFTERNOON", "BOOKED", "2026-12-29 10:00:00", true)));

        List<Event> events = chat("我预约了哪些？");
        List<Event> tools = events(events, "tool");
        assertEquals(1, tools.size());
        JsonNode result = JSON.readTree(JSON.readTree(tools.get(0).data()).path("result").asText());
        assertTrue(result.path("ok").asBoolean());
        assertEquals(1, result.path("bookings").size());
        assertEquals(1, result.path("bookings").get(0).path("id").asInt());
    }

    // ---------------------------------------------------------------- 写操作：待确认与确认执行

    @Test
    void createBookingGeneratesConfirmThenConfirmExecutes() throws Exception {
        String date = LocalDate.now().plusDays(1).toString();
        when(bookingService.availability(2L, date, "AFTERNOON"))
                .thenReturn(new PoolAvailability(2L, 2, "训练池", 20, 0, date, "AFTERNOON", 3, 17, true));
        when(bookingService.myBookings(2L)).thenReturn(List.of());
        when(bookingService.create(eq(2L), any(BookingRequest.class)))
                .thenReturn(new BookingView(102L, 2L, "演示用户", 2L, "训练池", date, "AFTERNOON", "BOOKED",
                        "2026-12-29 10:00:00", true));

        List<Event> events = chat("帮我预约明天下午 2 号池。");
        // 生成待确认卡片，但不写入预约
        List<Event> confirms = events(events, "confirm");
        assertEquals(1, confirms.size());
        JsonNode card = JSON.readTree(confirms.get(0).data());
        assertEquals("CREATE_BOOKING", card.path("type").asText());
        String confirmId = card.path("confirmId").asText();
        assertFalse(confirmId.isBlank());
        // 生成确认卡片时还没有调用 bookingService.create
        org.mockito.Mockito.verify(bookingService, org.mockito.Mockito.never()).create(anyLong(), any());

        // 用户确认后才执行
        BookingView done = service.confirm(session, user, confirmId);
        assertEquals(102L, done.id());
        org.mockito.Mockito.verify(bookingService).create(eq(2L), any(BookingRequest.class));

        // 同一张卡片不能再次确认
        BusinessException again = assertThrows(BusinessException.class,
                () -> service.confirm(session, user, confirmId));
        assertEquals(404, again.getCode());
    }

    @Test
    void cancelBookingGeneratesConfirmThenConfirmExecutes() throws Exception {
        String date = LocalDate.now().plusDays(1).toString();
        when(bookingService.myBookings(2L)).thenReturn(List.of(
                new BookingView(1L, 2L, "演示用户", 2L, "训练池", date, "AFTERNOON", "BOOKED", "2026-12-29 10:00:00", true)));
        when(bookingService.cancel(2L, 1L))
                .thenReturn(new BookingView(1L, 2L, "演示用户", 2L, "训练池", date, "AFTERNOON", "CANCELLED",
                        "2026-12-29 10:00:00", false));

        List<Event> events = chat("取消我明天的预约");
        List<Event> confirms = events(events, "confirm");
        assertEquals(1, confirms.size());
        JsonNode card = JSON.readTree(confirms.get(0).data());
        assertEquals("CANCEL_BOOKING", card.path("type").asText());
        org.mockito.Mockito.verify(bookingService, org.mockito.Mockito.never()).cancel(anyLong(), anyLong());

        BookingView done = service.confirm(session, user, card.path("confirmId").asText());
        assertEquals("CANCELLED", done.status());
        org.mockito.Mockito.verify(bookingService).cancel(2L, 1L);
    }

    @Test
    void confirmRejectsMissingOrOtherUsersAction() {
        // 不存在的 confirmId
        BusinessException missing = assertThrows(BusinessException.class,
                () -> service.confirm(session, user, "not-exist"));
        assertEquals(404, missing.getCode());

        // 别人生成的待确认操作不能被当前用户确认
        AiSessionStore.addPending(session, 99L, new AiDtos.PendingAction("abc", "CREATE_BOOKING", "确认预约",
                "summary", List.of(), java.util.Map.of("poolId", 2L, "date", "2030-01-01", "slot", "MORNING")));
        BusinessException forbidden = assertThrows(BusinessException.class,
                () -> service.confirm(session, user, "abc"));
        assertEquals(403, forbidden.getCode());
    }

    @Test
    void adminCleaningToolRequiresAdminRole() throws Exception {
        // 普通用户调用保洁查询：工具返回无权限，不查询 mapper
        List<Event> events = chat("3 号池有哪些待处理的保洁任务？");
        List<Event> tools = events(events, "tool");
        assertEquals(1, tools.size());
        JsonNode result = JSON.readTree(JSON.readTree(tools.get(0).data()).path("result").asText());
        assertFalse(result.path("ok").asBoolean());
        assertTrue(result.path("message").asText().contains("管理员"));
        org.mockito.Mockito.verifyNoInteractions(cleaningTaskMapper);
    }

    @Test
    void onDutyStaffToolReturnsBriefList() throws Exception {
        when(staffService.onDuty(1L)).thenReturn(List.of(
                new com.lidekai.smartpool.dto.StaffBrief(1L, "张教练", "COACH", 1L, 1, "标准池")));
        List<Event> events = chat("今天有哪些救生员在岗？");
        List<Event> tools = events(events, "tool");
        JsonNode result = JSON.readTree(JSON.readTree(tools.get(0).data()).path("result").asText());
        assertTrue(result.path("ok").asBoolean());
        assertEquals("张教练", result.path("staff").get(0).path("name").asText());
    }

    // ---------------------------------------------------------------- 失败与停止生成

    @Test
    void modelErrorProducesFaultAndDoesNotSaveHistory() {
        fake.failNextWith500();
        List<Event> events = chat("你好");
        assertEquals(1, events(events, "fault").size());
        assertEquals(0, events(events, "done").size());
        assertTrue(service.history(session).isEmpty());
        // 下一次提问可以正常回答
        List<Event> ok = chat("你好");
        assertEquals(1, events(ok, "done").size());
        assertEquals(2, service.history(session).size());
    }

    @Test
    void missingConfigurationProducesFault() {
        AiTools tools = new AiTools(bookingService, staffService, poolService, cleaningTaskMapper);
        AiChatService notConfigured = new AiChatService(AiModelHolder.notConfigured("缺少配置：后端环境变量 OPENAI_API_KEY 未设置"),
                tools, bookingService, new SseWriter(), "tools");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        notConfigured.chat(session, user, "你好", out);
        List<Event> events = parse(out.toString(StandardCharsets.UTF_8));
        assertEquals(1, events(events, "fault").size());
        assertTrue(events(events, "fault").get(0).data().contains("OPENAI_API_KEY"));
        assertTrue(notConfigured.history(session).isEmpty());
    }

    @Test
    void stoppedGenerationDoesNotSaveHistory() {
        // 模拟浏览器停止生成：第一次写出 delta 时抛 IOException
        OutputStream broken = new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw new IOException("client closed");
            }

            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                throw new IOException("client closed");
            }
        };
        service.chat(session, user, "你好", broken);
        assertTrue(service.history(session).isEmpty());
    }

    @Test
    void questionMustNotBeBlank() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        service.chat(session, user, "   ", out);
        List<Event> events = parse(out.toString(StandardCharsets.UTF_8));
        assertEquals(1, events(events, "fault").size());
    }

    // ---------------------------------------------------------------- JSON 意图模式

    @Test
    void jsonIntentModeParsesIntentAndCallsTool() throws Exception {
        String date = LocalDate.now().plusDays(1).toString();
        when(bookingService.availability(2L, date, "AFTERNOON"))
                .thenReturn(new PoolAvailability(2L, 2, "训练池", 20, 0, date, "AFTERNOON", 3, 17, true));
        AiTools tools = new AiTools(bookingService, staffService, poolService, cleaningTaskMapper);
        AiChatService jsonService = new AiChatService(
                AiModelHolder.configured(ChatClient.builder(testModel(fake)).build(), "fake-model"),
                tools, bookingService, new SseWriter(), "json");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        jsonService.chat(session, user, "JSON意图余量", out);
        List<Event> events = parse(out.toString(StandardCharsets.UTF_8));

        assertEquals(1, events(events, "tool").size());
        JsonNode tool = JSON.readTree(events(events, "tool").get(0).data());
        assertEquals("check_availability", tool.path("name").asText());
        assertEquals("根据工具结果整理完毕。", deltaText(events));
        assertEquals(1, events(events, "done").size());
        // 请求不带 tools（JSON 意图模式）
        assertFalse(fake.requests().get(0).has("tools"));
    }

    @Test
    void toolsUnsupportedFallsBackToJsonIntentMode() throws Exception {
        // 模型服务对带 tools 的请求返回 400 → 自动改用 JSON 意图模式
        try (FakeModelServer reject = new FakeModelServer(true)) {
            String date = LocalDate.now().plusDays(1).toString();
            when(bookingService.availability(2L, date, "AFTERNOON"))
                    .thenReturn(new PoolAvailability(2L, 2, "训练池", 20, 0, date, "AFTERNOON", 3, 17, true));
            AiTools tools = new AiTools(bookingService, staffService, poolService, cleaningTaskMapper);
            AiChatService fallbackService = new AiChatService(
                    AiModelHolder.configured(ChatClient.builder(testModel(reject)).build(), "fake-model"),
                    tools, bookingService, new SseWriter(), "tools");

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            fallbackService.chat(session, user, "JSON意图余量", out);
            List<Event> events = parse(out.toString(StandardCharsets.UTF_8));

            assertEquals(1, events(events, "tool").size());
            assertEquals("根据工具结果整理完毕。", deltaText(events));
            assertEquals(1, events(events, "done").size());
            // 第一次请求带 tools 被拒绝，之后的请求不带 tools
            assertTrue(reject.requests().get(0).has("tools"));
            assertFalse(reject.requests().get(reject.requests().size() - 1).has("tools"));
        }
    }

    // ---------------------------------------------------------------- auto 模式：普通聊天逐字流式

    private AiChatService autoService() {
        AiTools tools = new AiTools(bookingService, staffService, poolService, cleaningTaskMapper);
        return new AiChatService(
                AiModelHolder.configured(ChatClient.builder(testModel(fake)).build(), "fake-model"),
                tools, bookingService, new SseWriter(), "auto");
    }

    @Test
    void autoModePlainChatStreamsDeltasWithoutTools() throws Exception {
        AiChatService auto = autoService();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        auto.chat(session, user, "游泳前要注意什么？", out);
        List<Event> events = parse(out.toString(StandardCharsets.UTF_8));

        assertEquals("你好，我是智慧游泳馆的 AI 助手。", deltaText(events));
        assertEquals(1, events(events, "done").size());
        // 普通聊天走不带 tools 的流式通道，避免 Spring AI 聚合响应
        assertFalse(fake.requests().get(0).has("tools"));
        assertEquals(List.of("system", "user"), fake.lastRequestRoles());
        // 逐字：假模型把回答分两段返回，页面收到 2 个 delta 片段
        assertTrue(events(events, "delta").size() >= 2, "普通聊天应按片段逐段输出 delta");
        // 历史仍保存完整一问一答
        assertEquals(2, auto.history(session).size());
        assertEquals("游泳前要注意什么？", auto.history(session).get(0).content());
    }

    @Test
    void autoModeBusinessQuestionUsesTools() throws Exception {
        String date = LocalDate.now().plusDays(1).toString();
        when(bookingService.availability(2L, date, "AFTERNOON"))
                .thenReturn(new PoolAvailability(2L, 2, "训练池", 20, 0, date, "AFTERNOON", 3, 17, true));
        AiChatService auto = autoService();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        auto.chat(session, user, "明天下午 2 号池还有位置吗？", out);
        List<Event> events = parse(out.toString(StandardCharsets.UTF_8));

        // 命中业务关键词 → tools 模式（请求带 tools），调用 check_availability
        assertTrue(fake.requests().get(0).has("tools"));
        assertEquals(1, events(events, "tool").size());
        assertTrue(deltaText(events).startsWith("根据工具结果整理完毕"));
        assertEquals(1, events(events, "done").size());
    }

    @Test
    void autoModeMissedBusinessFallsBackToIntentJson() throws Exception {
        // 问题未命中关键词（走普通流式通道），但模型按提示词输出 JSON 意图 → 后端解析并调用工具
        String date = LocalDate.now().plusDays(1).toString();
        when(bookingService.availability(2L, date, "AFTERNOON"))
                .thenReturn(new PoolAvailability(2L, 2, "训练池", 20, 0, date, "AFTERNOON", 3, 17, true));
        AiChatService auto = autoService();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        auto.chat(session, user, "意图演示", out);
        List<Event> events = parse(out.toString(StandardCharsets.UTF_8));

        assertFalse(fake.requests().get(0).has("tools"));
        assertEquals(1, events(events, "tool").size());
        JsonNode tool = JSON.readTree(events(events, "tool").get(0).data());
        assertEquals("check_availability", tool.path("name").asText());
        assertEquals("根据工具结果整理完毕。", deltaText(events));
        assertEquals(1, events(events, "done").size());
        // JSON 意图本身没有作为文字显示给用户
        assertFalse(deltaText(events).contains("\"action\""));
    }

    @Test
    void looksLikeBusinessRouting() {
        assertTrue(AiChatService.looksLikeBusiness("明天下午 2 号池还有位置吗？"));
        assertTrue(AiChatService.looksLikeBusiness("帮我预约明天下午 2 号池。"));
        assertTrue(AiChatService.looksLikeBusiness("我预约了哪些？"));
        assertTrue(AiChatService.looksLikeBusiness("取消我明天的预约。"));
        assertTrue(AiChatService.looksLikeBusiness("今天有哪些救生员在岗？"));
        assertTrue(AiChatService.looksLikeBusiness("3 号池有哪些待处理的保洁任务？"));
        assertFalse(AiChatService.looksLikeBusiness("你好"));
        assertFalse(AiChatService.looksLikeBusiness("游泳前要注意什么？"));
        assertFalse(AiChatService.looksLikeBusiness("用一句话解释什么是自由泳。"));
        assertFalse(AiChatService.looksLikeBusiness("游泳馆开放时间是什么？"));
    }

    @Test
    void autoModePlainChatIsProgressiveNotAggregated() throws Exception {
        // 用每片延迟 300ms 的假模型服务，记录两次 delta 的实际写出时间：
        // 普通聊天走不带 tools 的流式通道，第二个片段应在第一个片段之后至少 ~300ms 到达（逐字流式），
        // 而不是等回答结束才一起写出（Spring AI 启用 tools 时才会聚合）。
        try (FakeModelServer slow = new FakeModelServer()) {
            slow.setSlowDelayMs(300);
            AiTools tools = new AiTools(bookingService, staffService, poolService, cleaningTaskMapper);
            AiChatService auto = new AiChatService(
                    AiModelHolder.configured(ChatClient.builder(testModel(slow)).build(), "fake-model"),
                    tools, bookingService, new SseWriter(), "auto");

            // 预热一次（首次调用包含 HTTP 客户端/类加载开销，不是聚合）；预热用独立会话，不影响下面的断言
            auto.chat(new MockHttpSession(), user, "预热", new ByteArrayOutputStream());

            List<Long> deltaTimes = java.util.Collections.synchronizedList(new ArrayList<>());
            ByteArrayOutputStream out = new ByteArrayOutputStream() {
                @Override
                public void write(byte[] b, int off, int len) {
                    String s = new String(b, off, len, StandardCharsets.UTF_8);
                    if (s.startsWith("event: delta")) {
                        deltaTimes.add(System.currentTimeMillis());
                    }
                    super.write(b, off, len);
                }
            };
            auto.chat(session, user, "游泳前要注意什么？", out);

            assertEquals("你好，我是智慧游泳馆的 AI 助手。", deltaText(parse(out.toString(StandardCharsets.UTF_8))));
            assertEquals(2, deltaTimes.size(), "应收到两个 delta 片段");
            long gap = deltaTimes.get(1) - deltaTimes.get(0);
            assertTrue(gap >= 200, "第二个片段应在第一个片段之后按模型节奏到达，实际间隔 " + gap + "ms");
        }
    }
}
