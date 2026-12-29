package com.lidekai.smartpool.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lidekai.smartpool.common.LoginUser;
import com.lidekai.smartpool.dto.BookingView;
import com.lidekai.smartpool.dto.PoolAvailability;
import com.lidekai.smartpool.entity.CleaningTask;
import com.lidekai.smartpool.entity.Pool;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.mapper.CleaningTaskMapper;
import com.lidekai.smartpool.service.BookingService;
import com.lidekai.smartpool.service.PoolService;
import com.lidekai.smartpool.service.StaffService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * AI 工具单元测试：工具只调用业务 Service（Mock），写操作只生成待确认操作，不写数据库；
 * 参数缺失、权限、重复预约、名额已满等情况返回 ok=false 和明确原因。
 */
class AiToolsTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String DATE = "2030-01-01";

    private BookingService bookingService;
    private StaffService staffService;
    private PoolService poolService;
    private CleaningTaskMapper cleaningTaskMapper;
    private AiTools tools;
    private LoginUser user;
    private AiTurnContext turn;
    private ToolContext ctx;

    @BeforeEach
    void setUp() {
        bookingService = mock(BookingService.class);
        staffService = mock(StaffService.class);
        poolService = mock(PoolService.class);
        cleaningTaskMapper = mock(CleaningTaskMapper.class);
        tools = new AiTools(bookingService, staffService, poolService, cleaningTaskMapper);
        user = new LoginUser(2L, "user", "演示用户", "USER");
        turn = new AiTurnContext(user);
        ctx = new ToolContext(Map.of(AiTurnContext.TOOL_CONTEXT_KEY, turn));
    }

    private static JsonNode toJson(Object value) throws Exception {
        return JSON.valueToTree(value);
    }

    private PoolAvailability availability(long remaining, boolean bookable) {
        return new PoolAvailability(2L, 2, "训练池", 20, 0, DATE, "MORNING", 20 - remaining, remaining, bookable);
    }

    @Test
    void createBookingNeedsPoolDateAndSlot() {
        Map<String, Object> result = tools.createBooking(null, DATE, "MORNING", ctx);
        assertEquals(false, result.get("ok"));
        assertEquals("NEED_INFO", result.get("status"));
        assertTrue(String.valueOf(result.get("message")).contains("poolId"));
        assertTrue(turn.pendingActions().isEmpty());
        // 记录了一条工具调用
        assertEquals(1, turn.toolEvents().size());
    }

    @Test
    void createBookingRejectsBadDateAndSlot() {
        Map<String, Object> badDate = tools.createBooking(2L, "2030/01/01", "MORNING", ctx);
        assertEquals(false, badDate.get("ok"));
        Map<String, Object> badSlot = tools.createBooking(2L, DATE, "NOON", ctx);
        assertEquals(false, badSlot.get("ok"));
        assertTrue(turn.pendingActions().isEmpty());
    }

    @Test
    void createBookingRejectsFullSlotDuplicateAndStarted() {
        when(bookingService.availability(2L, DATE, "MORNING")).thenReturn(availability(0, true));
        assertEquals(false, tools.createBooking(2L, DATE, "MORNING", ctx).get("ok"));

        when(bookingService.availability(2L, DATE, "MORNING")).thenReturn(availability(5, false));
        assertEquals(false, tools.createBooking(2L, DATE, "MORNING", ctx).get("ok"));

        when(bookingService.availability(2L, DATE, "MORNING")).thenReturn(availability(5, true));
        when(bookingService.myBookings(2L)).thenReturn(List.of(
                new BookingView(1L, 2L, "演示用户", 2L, "训练池", DATE, "MORNING", "BOOKED", "", true)));
        Map<String, Object> duplicate = tools.createBooking(2L, DATE, "MORNING", ctx);
        assertEquals(false, duplicate.get("ok"));
        assertTrue(String.valueOf(duplicate.get("message")).contains("重复预约"));
        assertTrue(turn.pendingActions().isEmpty());
    }

    @Test
    void createBookingGeneratesPendingActionOnly() {
        when(bookingService.availability(2L, DATE, "MORNING")).thenReturn(availability(5, true));
        when(bookingService.myBookings(2L)).thenReturn(List.of());

        Map<String, Object> result = tools.createBooking(2L, DATE, "MORNING", ctx);
        assertEquals(true, result.get("ok"));
        assertEquals("PENDING_CONFIRMATION", result.get("status"));
        assertEquals(1, turn.pendingActions().size());
        AiDtos.PendingAction action = turn.pendingActions().get(0);
        assertEquals("CREATE_BOOKING", action.type());
        assertEquals(2L, action.params().get("poolId"));
        assertEquals(DATE, action.params().get("date"));
        assertEquals("MORNING", action.params().get("slot"));
        assertTrue(action.summary().contains("2 号池"));
        // 生成待确认操作时没有调用 create，只有用户确认后 AiChatService.confirm 才会调用
        verify(bookingService, never()).create(anyLong(), any());
    }

    @Test
    void createBookingReturnsBusinessError() {
        when(bookingService.availability(2L, DATE, "MORNING"))
                .thenThrow(new BusinessException(400, "不能选择已经过去的日期"));
        Map<String, Object> result = tools.createBooking(2L, DATE, "MORNING", ctx);
        assertEquals(false, result.get("ok"));
        assertEquals("不能选择已经过去的日期", result.get("message"));
    }

    @Test
    void cancelBookingValidatesOwnershipAndStatus() {
        // 缺少编号
        assertEquals(false, tools.cancelBooking(null, ctx).get("ok"));
        // 不属于自己的预约：myBookings(当前用户) 里找不到这个编号
        when(bookingService.myBookings(2L)).thenReturn(List.of());
        Map<String, Object> notOwn = tools.cancelBooking(5L, ctx);
        assertEquals(false, notOwn.get("ok"));
        assertTrue(String.valueOf(notOwn.get("message")).contains("自己的预约"));
        // 已取消
        when(bookingService.myBookings(2L)).thenReturn(List.of(
                new BookingView(6L, 2L, "演示用户", 2L, "训练池", DATE, "MORNING", "CANCELLED", "", false)));
        assertEquals(false, tools.cancelBooking(6L, ctx).get("ok"));
        // 已开始不可取消
        when(bookingService.myBookings(2L)).thenReturn(List.of(
                new BookingView(7L, 2L, "演示用户", 2L, "训练池", DATE, "MORNING", "BOOKED", "", false)));
        assertEquals(false, tools.cancelBooking(7L, ctx).get("ok"));
        // 正常生成待确认操作
        when(bookingService.myBookings(2L)).thenReturn(List.of(
                new BookingView(8L, 2L, "演示用户", 2L, "训练池", DATE, "MORNING", "BOOKED", "", true)));
        Map<String, Object> ok = tools.cancelBooking(8L, ctx);
        assertEquals(true, ok.get("ok"));
        assertEquals(1, turn.pendingActions().size());
        assertEquals("CANCEL_BOOKING", turn.pendingActions().get(0).type());
        assertEquals(8L, turn.pendingActions().get(0).params().get("bookingId"));
        verify(bookingService, never()).cancel(anyLong(), anyLong());
    }

    @Test
    void checkAvailabilityReportsBusinessError() {
        when(bookingService.availability(eq(99L), eq(DATE), eq("MORNING")))
                .thenThrow(new BusinessException(404, "泳池不存在"));
        Map<String, Object> result = tools.checkAvailability(99L, DATE, "MORNING", ctx);
        assertEquals(false, result.get("ok"));
        assertEquals("泳池不存在", result.get("message"));
        // 缺少日期
        assertEquals(false, tools.checkAvailability(2L, null, "MORNING", ctx).get("ok"));
    }

    @Test
    void pendingCleaningTasksOnlyForAdmin() throws Exception {
        // 普通用户
        Map<String, Object> denied = tools.listPendingCleaningTasks(1L, ctx);
        assertEquals(false, denied.get("ok"));
        verifyNoInteractions(cleaningTaskMapper);

        // 管理员
        AiTurnContext adminTurn = new AiTurnContext(new LoginUser(1L, "admin", "系统管理员", "ADMIN"));
        ToolContext adminCtx = new ToolContext(Map.of(AiTurnContext.TOOL_CONTEXT_KEY, adminTurn));
        CleaningTask task = new CleaningTask();
        task.setId(3L);
        task.setPoolId(1L);
        task.setArea("更衣室");
        task.setContent("地面消毒");
        task.setStatus("PENDING");
        when(cleaningTaskMapper.selectList(any())).thenReturn(List.of(task));
        Pool pool = new Pool();
        pool.setId(1L);
        pool.setPoolNo(1);
        pool.setName("标准池");
        when(poolService.list()).thenReturn(List.of(pool));

        Map<String, Object> ok = tools.listPendingCleaningTasks(1L, adminCtx);
        assertEquals(true, ok.get("ok"));
        JsonNode tasks = toJson(ok.get("tasks"));
        assertEquals(1, tasks.size());
        assertEquals("更衣室", tasks.get(0).path("area").asText());
        assertEquals("标准池", tasks.get(0).path("poolName").asText());
    }
}
