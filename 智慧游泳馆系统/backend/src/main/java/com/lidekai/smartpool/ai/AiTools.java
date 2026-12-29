package com.lidekai.smartpool.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lidekai.smartpool.common.Constants;
import com.lidekai.smartpool.common.LoginUser;
import com.lidekai.smartpool.dto.BookingView;
import com.lidekai.smartpool.dto.PoolAvailability;
import com.lidekai.smartpool.dto.StaffBrief;
import com.lidekai.smartpool.entity.CleaningTask;
import com.lidekai.smartpool.entity.Pool;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.mapper.CleaningTaskMapper;
import com.lidekai.smartpool.service.BookingService;
import com.lidekai.smartpool.service.PoolService;
import com.lidekai.smartpool.service.StaffService;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 智慧游泳馆 AI 助手的业务工具（@Tool 注册给模型）。
 *
 * 约定：
 * - 用户身份从本次请求的 {@link AiTurnContext}（来自登录 Session）取得，不接受模型或前端传入的用户 ID / 角色；
 * - 查询类工具直接调用现有业务 Service 返回真实数据（BookingService、StaffService、PoolService）；
 * - 写操作（create_booking / cancel_booking）只生成“待确认操作” PendingAction，
 *   不会直接写数据库；用户在前端点击确认后由 AiChatService.confirm 重新校验身份并调用业务 Service 执行；
 * - 所有工具不向外抛异常，失败时返回 {ok:false, message:"..."}，让模型如实告诉用户原因；
 * - 每次调用记录一条 ToolEvent（参数和结果），随 SSE tool 事件发给页面。
 */
@Component
public class AiTools {

    private final BookingService bookingService;
    private final StaffService staffService;
    private final PoolService poolService;
    private final CleaningTaskMapper cleaningTaskMapper;
    /** 使用 Jackson 2 的 ObjectMapper 自行创建（Spring Boot 4 默认 JSON 是 Jackson 3，不提供这个 bean）。 */
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AiTools(BookingService bookingService, StaffService staffService, PoolService poolService,
                   CleaningTaskMapper cleaningTaskMapper) {
        this.bookingService = bookingService;
        this.staffService = staffService;
        this.poolService = poolService;
        this.cleaningTaskMapper = cleaningTaskMapper;
    }

    // ---------------- 查询类 ----------------

    @Tool(name = "check_availability",
            description = "查询某泳池某日期某时段的剩余名额。poolId 为泳池编号 1-5（可不传，表示查询该时段所有泳池）；"
                    + "date 格式 yyyy-MM-dd；slot 为 MORNING（上午 09:00-12:00）、AFTERNOON（下午 14:00-17:00）、"
                    + "EVENING（晚上 18:00-21:00）。返回每个泳池的容量、已预约数、剩余名额和是否可预约。")
    public Map<String, Object> checkAvailability(
            @ToolParam(description = "泳池编号 1-5；不传则查询该时段全部 5 个泳池", required = false) Long poolId,
            @ToolParam(description = "日期，格式 yyyy-MM-dd") String date,
            @ToolParam(description = "时段：MORNING 上午、AFTERNOON 下午、EVENING 晚上") String slot,
            ToolContext context) {
        AiTurnContext turn = turn(context);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("poolId", poolId);
        params.put("date", date);
        params.put("slot", slot);
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            String missing = missing(date, "date", slot, "slot");
            if (missing != null) {
                return fail(turn, "check_availability", params, result, missing);
            }
            List<PoolAvailability> list;
            if (poolId == null) {
                list = bookingService.availabilityAll(date, slot);
            } else {
                list = List.of(bookingService.availability(poolId, date, slot));
            }
            result.put("ok", true);
            result.put("date", date);
            result.put("slot", slot);
            result.put("pools", list.stream().map(this::availabilityMap).toList());
        } catch (BusinessException e) {
            result.put("ok", false);
            result.put("message", e.getMessage());
        } catch (RuntimeException e) {
            result.put("ok", false);
            result.put("message", "查询余量失败，请稍后重试");
        }
        record(turn, "check_availability", params, result);
        return result;
    }

    @Tool(name = "list_my_bookings",
            description = "查询当前登录用户自己的预约记录，返回编号 id、泳池名称、日期、时段、状态（BOOKED 已预约 / CANCELLED 已取消）"
                    + "以及是否还能取消（cancellable）。")
    public Map<String, Object> listMyBookings(ToolContext context) {
        AiTurnContext turn = turn(context);
        Map<String, Object> params = Map.of();
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            LoginUser user = turn == null ? null : turn.loginUser();
            if (user == null) {
                result.put("ok", false);
                result.put("message", "未登录，无法查询预约");
            } else {
                List<BookingView> bookings = bookingService.myBookings(user.id());
                result.put("ok", true);
                result.put("count", bookings.size());
                result.put("bookings", bookings.stream().map(this::bookingMap).toList());
            }
        } catch (RuntimeException e) {
            result.put("ok", false);
            result.put("message", "查询预约失败，请稍后重试");
        }
        record(turn, "list_my_bookings", params, result);
        return result;
    }

    @Tool(name = "list_on_duty_staff",
            description = "查询当前在岗的教练或救生员（只返回姓名、类型和负责泳池）。poolId 可选，传入 1-5 时只查该泳池。")
    public Map<String, Object> listOnDutyStaff(
            @ToolParam(description = "泳池编号 1-5；不传则查询全部泳池", required = false) Long poolId,
            ToolContext context) {
        AiTurnContext turn = turn(context);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("poolId", poolId);
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            List<StaffBrief> staff = staffService.onDuty(poolId);
            result.put("ok", true);
            result.put("count", staff.size());
            result.put("staff", staff.stream().map(s -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("name", s.name());
                m.put("staffType", s.staffType());
                m.put("poolNo", s.poolNo());
                m.put("poolName", s.poolName());
                return m;
            }).toList());
        } catch (RuntimeException e) {
            result.put("ok", false);
            result.put("message", "查询在岗人员失败，请稍后重试");
        }
        record(turn, "list_on_duty_staff", params, result);
        return result;
    }

    @Tool(name = "list_pending_cleaning_tasks",
            description = "查询待处理的保洁任务（仅管理员可用）。返回任务编号、泳池、区域、内容。poolId 可选，传入 1-5 时只查该泳池。")
    public Map<String, Object> listPendingCleaningTasks(
            @ToolParam(description = "泳池编号 1-5；不传则查询全部泳池", required = false) Long poolId,
            ToolContext context) {
        AiTurnContext turn = turn(context);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("poolId", poolId);
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            LoginUser user = turn == null ? null : turn.loginUser();
            if (user == null || !user.hasAdminRole()) {
                result.put("ok", false);
                result.put("message", "只有管理员可以查询保洁任务");
            } else {
                List<CleaningTask> tasks = cleaningTaskMapper.selectList(new LambdaQueryWrapper<CleaningTask>()
                        .eq(CleaningTask::getStatus, Constants.CLEANING_STATUS_PENDING)
                        .eq(poolId != null, CleaningTask::getPoolId, poolId)
                        .orderByAsc(CleaningTask::getId));
                Map<Long, Pool> pools = new LinkedHashMap<>();
                for (Pool p : poolService.list()) {
                    pools.put(p.getId(), p);
                }
                List<Map<String, Object>> list = new ArrayList<>();
                for (CleaningTask t : tasks) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    Pool p = pools.get(t.getPoolId());
                    m.put("id", t.getId());
                    m.put("poolId", t.getPoolId());
                    m.put("poolName", p == null ? "未知泳池" : p.getName());
                    m.put("area", t.getArea());
                    m.put("content", t.getContent());
                    m.put("status", t.getStatus());
                    list.add(m);
                }
                result.put("ok", true);
                result.put("count", list.size());
                result.put("tasks", list);
            }
        } catch (RuntimeException e) {
            result.put("ok", false);
            result.put("message", "查询保洁任务失败，请稍后重试");
        }
        record(turn, "list_pending_cleaning_tasks", params, result);
        return result;
    }

    // ---------------- 写操作（生成待确认操作，不直接落库） ----------------

    @Tool(name = "create_booking",
            description = "发起一笔泳池预约。此动作只会生成一个“待用户确认”的预约操作并返回 confirmId，不会直接提交；"
                    + "在用户点击页面上的确认卡片并由后端执行成功之前，不能告诉用户已经预约成功。"
                    + "缺少 poolId、date 或 slot 时不要调用，先向用户询问。")
    public Map<String, Object> createBooking(
            @ToolParam(description = "泳池编号 1-5") Long poolId,
            @ToolParam(description = "日期，格式 yyyy-MM-dd") String date,
            @ToolParam(description = "时段：MORNING 上午、AFTERNOON 下午、EVENING 晚上") String slot,
            ToolContext context) {
        AiTurnContext turn = turn(context);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("poolId", poolId);
        params.put("date", date);
        params.put("slot", slot);
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            LoginUser user = turn == null ? null : turn.loginUser();
            if (user == null) {
                return fail(turn, "create_booking", params, result, "未登录，无法预约");
            }
            String missing = missing(poolId, "poolId", date, "date", slot, "slot");
            if (missing != null) {
                return needInfo(turn, "create_booking", params, result, "缺少预约信息：" + missing + "，请先向用户询问");
            }
            String dateText = date.trim();
            String slotText = slot.trim();
            if (!isValidDate(dateText)) {
                return needInfo(turn, "create_booking", params, result, "日期格式应为 yyyy-MM-dd");
            }
            if (!isValidSlot(slotText)) {
                return needInfo(turn, "create_booking", params, result,
                        "时段只能是 MORNING（上午，09:00-12:00）、AFTERNOON（下午，14:00-17:00）或 EVENING（晚上，18:00-21:00）");
            }
            // 预检查：余量、重复预约、过去日期等。真正执行时 AiChatService.confirm 会重新校验
            PoolAvailability availability = bookingService.availability(poolId, dateText, slotText);
            if (!availability.bookable()) {
                return fail(turn, "create_booking", params, result, "该日期时段已经开始，不能预约");
            }
            if (availability.remaining() <= 0) {
                return fail(turn, "create_booking", params, result, "该时段名额已满，请选择其他时段或泳池");
            }
            for (BookingView b : bookingService.myBookings(user.id())) {
                if (Constants.BOOKING_STATUS_BOOKED.equals(b.status())
                        && b.poolId().equals(poolId)
                        && dateText.equals(b.bookingDate())
                        && slotText.equals(b.slot())) {
                    return fail(turn, "create_booking", params, result, "您已预约该时段，不能重复预约");
                }
            }
            String confirmId = newConfirmId();
            String summary = "预约 " + availability.poolNo() + " 号池 " + availability.name() + " · "
                    + dateText + " " + slotLabel(slotText);
            List<AiDtos.Detail> details = List.of(
                    new AiDtos.Detail("泳池", availability.poolNo() + " 号池 · " + availability.name()),
                    new AiDtos.Detail("日期", dateText),
                    new AiDtos.Detail("时段", slotLabel(slotText)),
                    new AiDtos.Detail("当前余量", availability.remaining() + " / " + availability.capacity())
            );
            Map<String, Object> pendingParams = new LinkedHashMap<>();
            pendingParams.put("poolId", poolId);
            pendingParams.put("date", dateText);
            pendingParams.put("slot", slotText);
            AiDtos.PendingAction action = new AiDtos.PendingAction(confirmId, "CREATE_BOOKING",
                    "确认预约", summary, details, pendingParams);
            turn.addPendingAction(action);

            result.put("ok", true);
            result.put("status", "PENDING_CONFIRMATION");
            result.put("confirmId", confirmId);
            result.put("summary", summary);
            result.put("message", "已生成待确认的预约操作，请告诉用户点击页面上的确认卡片完成确认；用户确认之前不要说已经预约成功");
        } catch (BusinessException e) {
            result.put("ok", false);
            result.put("message", e.getMessage());
        } catch (RuntimeException e) {
            result.put("ok", false);
            result.put("message", "生成预约操作失败，请稍后重试");
        }
        record(turn, "create_booking", params, result);
        return result;
    }

    @Tool(name = "cancel_booking",
            description = "发起取消预约。bookingId 为当前用户自己的预约编号（来自 list_my_bookings 或 my bookings 数据）；"
                    + "此动作只会生成一个“待用户确认”的取消操作，不会直接取消；在用户确认并由后端执行成功前，"
                    + "不能告诉用户已经取消成功。")
    public Map<String, Object> cancelBooking(
            @ToolParam(description = "要取消的预约编号 id（必须是当前用户自己的预约）") Long bookingId,
            ToolContext context) {
        AiTurnContext turn = turn(context);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("bookingId", bookingId);
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            LoginUser user = turn == null ? null : turn.loginUser();
            if (user == null) {
                return fail(turn, "cancel_booking", params, result, "未登录，无法取消预约");
            }
            if (bookingId == null) {
                return needInfo(turn, "cancel_booking", params, result, "缺少预约编号 bookingId，请先向用户确认要取消哪一条预约");
            }
            BookingView target = null;
            for (BookingView b : bookingService.myBookings(user.id())) {
                if (bookingId.equals(b.id())) {
                    target = b;
                    break;
                }
            }
            if (target == null) {
                return fail(turn, "cancel_booking", params, result, "找不到该预约记录，只能取消自己的预约");
            }
            if (!Constants.BOOKING_STATUS_BOOKED.equals(target.status())) {
                return fail(turn, "cancel_booking", params, result, "该预约已取消，无需再次取消");
            }
            if (!target.cancellable()) {
                return fail(turn, "cancel_booking", params, result, "该时段已经开始，不能取消");
            }
            String confirmId = newConfirmId();
            String summary = "取消预约 " + target.poolName() + " · " + target.bookingDate() + " " + slotLabel(target.slot());
            List<AiDtos.Detail> details = List.of(
                    new AiDtos.Detail("预约编号", String.valueOf(target.id())),
                    new AiDtos.Detail("泳池", target.poolName()),
                    new AiDtos.Detail("日期", target.bookingDate()),
                    new AiDtos.Detail("时段", slotLabel(target.slot()))
            );
            Map<String, Object> pendingParams = new LinkedHashMap<>();
            pendingParams.put("bookingId", bookingId);
            AiDtos.PendingAction action = new AiDtos.PendingAction(confirmId, "CANCEL_BOOKING",
                    "确认取消预约", summary, details, pendingParams);
            turn.addPendingAction(action);

            result.put("ok", true);
            result.put("status", "PENDING_CONFIRMATION");
            result.put("confirmId", confirmId);
            result.put("summary", summary);
            result.put("message", "已生成待确认的取消操作，请告诉用户点击页面上的确认卡片完成确认；用户确认之前不要说已经取消成功");
        } catch (BusinessException e) {
            result.put("ok", false);
            result.put("message", e.getMessage());
        } catch (RuntimeException e) {
            result.put("ok", false);
            result.put("message", "生成取消操作失败，请稍后重试");
        }
        record(turn, "cancel_booking", params, result);
        return result;
    }

    // ---------------- 辅助 ----------------

    private AiTurnContext turn(ToolContext context) {
        if (context == null || context.getContext() == null) {
            return null;
        }
        Object value = context.getContext().get(AiTurnContext.TOOL_CONTEXT_KEY);
        return value instanceof AiTurnContext turn ? turn : null;
    }

    private Map<String, Object> availabilityMap(PoolAvailability a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("poolId", a.poolId());
        m.put("poolNo", a.poolNo());
        m.put("name", a.name());
        m.put("capacity", a.capacity());
        m.put("booked", a.booked());
        m.put("remaining", a.remaining());
        m.put("bookable", a.bookable());
        m.put("lightOn", a.lightOn());
        return m;
    }

    private Map<String, Object> bookingMap(BookingView b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.id());
        m.put("poolId", b.poolId());
        m.put("poolName", b.poolName());
        m.put("bookingDate", b.bookingDate());
        m.put("slot", b.slot());
        m.put("status", b.status());
        m.put("cancellable", b.cancellable());
        return m;
    }

    private Map<String, Object> fail(AiTurnContext turn, String tool, Map<String, Object> params,
                                     Map<String, Object> result, String message) {
        result.put("ok", false);
        result.put("message", message);
        record(turn, tool, params, result);
        return result;
    }

    private Map<String, Object> needInfo(AiTurnContext turn, String tool, Map<String, Object> params,
                                         Map<String, Object> result, String message) {
        result.clear();
        result.put("ok", false);
        result.put("status", "NEED_INFO");
        result.put("message", message);
        record(turn, tool, params, result);
        return result;
    }

    private void record(AiTurnContext turn, String name, Map<String, Object> params, Map<String, Object> result) {
        if (turn == null) {
            return;
        }
        turn.addToolEvent(new AiDtos.ToolEvent(name, toJson(params), toJson(result)));
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return String.valueOf(value);
        }
    }

    private static String missing(Object first, String firstName, Object second, String secondName) {
        if (first == null) {
            return firstName + " 未提供";
        }
        if (second == null || second.toString().isBlank()) {
            return secondName + " 未提供";
        }
        return null;
    }

    private static String missing(Object a, String an, Object b, String bn, Object c, String cn) {
        String m = missing(a, an, b, bn);
        if (m != null) {
            return m;
        }
        if (c == null || c.toString().isBlank()) {
            return cn + " 未提供";
        }
        return null;
    }

    private static boolean isValidDate(String text) {
        try {
            LocalDate.parse(text);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    private static boolean isValidSlot(String slot) {
        return Constants.SLOT_MORNING.equals(slot) || Constants.SLOT_AFTERNOON.equals(slot)
                || Constants.SLOT_EVENING.equals(slot);
    }

    public static String slotLabel(String slot) {
        if (slot == null) {
            return "";
        }
        return switch (slot) {
            case Constants.SLOT_MORNING -> "上午 09:00—12:00";
            case Constants.SLOT_AFTERNOON -> "下午 14:00—17:00";
            case Constants.SLOT_EVENING -> "晚上 18:00—21:00";
            default -> slot;
        };
    }

    private static String newConfirmId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
