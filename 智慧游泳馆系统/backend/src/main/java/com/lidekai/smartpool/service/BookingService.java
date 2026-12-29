package com.lidekai.smartpool.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lidekai.smartpool.common.Constants;
import com.lidekai.smartpool.dto.BookingRequest;
import com.lidekai.smartpool.dto.BookingView;
import com.lidekai.smartpool.dto.PoolAvailability;
import com.lidekai.smartpool.entity.Booking;
import com.lidekai.smartpool.entity.Pool;
import com.lidekai.smartpool.entity.SysUser;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.mapper.BookingMapper;
import com.lidekai.smartpool.mapper.PoolMapper;
import com.lidekai.smartpool.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 泳池预约核心业务。
 * 容量统计只计算 BOOKED 状态；同一用户在同一泳池、日期、时段不能重复预约。
 * 预约写入使用事务并通过锁定泳池行串行化同一泳池的容量校验。
 */
@Service
public class BookingService {

    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Map<String, LocalTime> SLOT_START = Map.of(
            Constants.SLOT_MORNING, LocalTime.of(9, 0),
            Constants.SLOT_AFTERNOON, LocalTime.of(14, 0),
            Constants.SLOT_EVENING, LocalTime.of(18, 0)
    );

    private final BookingMapper bookingMapper;
    private final PoolMapper poolMapper;
    private final SysUserMapper userMapper;
    private final PoolService poolService;

    public BookingService(BookingMapper bookingMapper,
                          PoolMapper poolMapper,
                          SysUserMapper userMapper,
                          PoolService poolService) {
        this.bookingMapper = bookingMapper;
        this.poolMapper = poolMapper;
        this.userMapper = userMapper;
        this.poolService = poolService;
    }

    public List<PoolAvailability> availabilityAll(String dateText, String slotText) {
        LocalDate date = parseDate(dateText);
        String slot = checkSlot(slotText);
        checkNotPast(date);
        return poolService.list().stream()
                .map(pool -> buildAvailability(pool, date, slot))
                .toList();
    }

    public PoolAvailability availability(long poolId, String dateText, String slotText) {
        LocalDate date = parseDate(dateText);
        String slot = checkSlot(slotText);
        checkNotPast(date);
        return buildAvailability(poolService.getRequired(poolId), date, slot);
    }

    public List<BookingView> myBookings(long userId) {
        List<Booking> bookings = bookingMapper.selectList(new LambdaQueryWrapper<Booking>()
                .eq(Booking::getUserId, userId)
                .orderByDesc(Booking::getBookingDate)
                .orderByDesc(Booking::getId));
        return toViews(bookings);
    }

    public List<BookingView> allBookings() {
        List<Booking> bookings = bookingMapper.selectList(new LambdaQueryWrapper<Booking>()
                .orderByDesc(Booking::getBookingDate)
                .orderByDesc(Booking::getId));
        return toViews(bookings);
    }

    @Transactional
    public BookingView create(long userId, BookingRequest request) {
        if (request == null || request.poolId() == null) {
            throw new BusinessException(400, "请选择泳池");
        }
        LocalDate date = parseDate(request.date());
        String slot = checkSlot(request.slot());
        checkNotPast(date);
        if (hasStarted(date, slot)) {
            throw new BusinessException(400, "该时段已经开始，不能再预约");
        }

        Pool pool = poolMapper.selectByIdForUpdate(request.poolId());
        if (pool == null) {
            throw new BusinessException(404, "泳池不存在");
        }

        long booked = countBooked(pool.getId(), date, slot);
        if (booked >= pool.getCapacity()) {
            throw new BusinessException(400, "该时段名额已满，请选择其他时段");
        }
        long duplicate = bookingMapper.selectCount(new LambdaQueryWrapper<Booking>()
                .eq(Booking::getUserId, userId)
                .eq(Booking::getPoolId, pool.getId())
                .eq(Booking::getBookingDate, date)
                .eq(Booking::getSlot, slot)
                .eq(Booking::getStatus, Constants.BOOKING_STATUS_BOOKED));
        if (duplicate > 0) {
            throw new BusinessException(400, "您已预约该时段，不能重复预约");
        }

        Booking booking = new Booking();
        booking.setUserId(userId);
        booking.setPoolId(pool.getId());
        booking.setBookingDate(date);
        booking.setSlot(slot);
        booking.setStatus(Constants.BOOKING_STATUS_BOOKED);
        booking.setCreatedAt(LocalDateTime.now());
        bookingMapper.insert(booking);
        return toView(booking, Map.of(pool.getId(), pool), Map.of(userId, userMapper.selectById(userId)));
    }

    @Transactional
    public BookingView cancel(long userId, long bookingId) {
        Booking booking = bookingMapper.selectById(bookingId);
        if (booking == null) {
            throw new BusinessException(404, "预约记录不存在");
        }
        if (!Objects.equals(booking.getUserId(), userId)) {
            throw new BusinessException(403, "只能取消自己的预约");
        }
        if (!Constants.BOOKING_STATUS_BOOKED.equals(booking.getStatus())) {
            throw new BusinessException(400, "该预约已取消");
        }
        if (hasStarted(booking.getBookingDate(), booking.getSlot())) {
            throw new BusinessException(400, "该时段已经开始，不能取消");
        }
        booking.setStatus(Constants.BOOKING_STATUS_CANCELLED);
        bookingMapper.updateById(booking);
        Pool pool = poolMapper.selectById(booking.getPoolId());
        SysUser user = userMapper.selectById(booking.getUserId());
        return toView(booking, pool == null ? Map.of() : Map.of(pool.getId(), pool),
                user == null ? Map.of() : Map.of(user.getId(), user));
    }

    private PoolAvailability buildAvailability(Pool pool, LocalDate date, String slot) {
        long booked = countBooked(pool.getId(), date, slot);
        long remaining = Math.max(0, pool.getCapacity() - booked);
        return new PoolAvailability(
                pool.getId(),
                pool.getPoolNo(),
                pool.getName(),
                pool.getCapacity(),
                pool.getLightOn(),
                date.toString(),
                slot,
                booked,
                remaining,
                !hasStarted(date, slot)
        );
    }

    private long countBooked(long poolId, LocalDate date, String slot) {
        return bookingMapper.selectCount(new LambdaQueryWrapper<Booking>()
                .eq(Booking::getPoolId, poolId)
                .eq(Booking::getBookingDate, date)
                .eq(Booking::getSlot, slot)
                .eq(Booking::getStatus, Constants.BOOKING_STATUS_BOOKED));
    }

    private List<BookingView> toViews(List<Booking> bookings) {
        if (bookings.isEmpty()) {
            return List.of();
        }
        Map<Long, Pool> pools = poolService.list().stream()
                .collect(Collectors.toMap(Pool::getId, Function.identity()));
        Map<Long, SysUser> users = userMapper.selectList(null).stream()
                .collect(Collectors.toMap(SysUser::getId, Function.identity()));
        return bookings.stream().map(booking -> toView(booking, pools, users)).toList();
    }

    private BookingView toView(Booking booking, Map<Long, Pool> pools, Map<Long, SysUser> users) {
        Pool pool = pools.get(booking.getPoolId());
        SysUser user = users.get(booking.getUserId());
        String userName = user == null ? "未知用户" : user.getRealName();
        return new BookingView(
                booking.getId(),
                booking.getUserId(),
                userName,
                booking.getPoolId(),
                pool == null ? "未知泳池" : pool.getName(),
                booking.getBookingDate() == null ? null : booking.getBookingDate().toString(),
                booking.getSlot(),
                booking.getStatus(),
                booking.getCreatedAt() == null ? null : booking.getCreatedAt().format(DATE_TIME_FORMAT),
                Constants.BOOKING_STATUS_BOOKED.equals(booking.getStatus())
                        && !hasStarted(booking.getBookingDate(), booking.getSlot())
        );
    }

    private void checkNotPast(LocalDate date) {
        if (date.isBefore(LocalDate.now())) {
            throw new BusinessException(400, "不能选择已经过去的日期");
        }
    }

    private boolean hasStarted(LocalDate date, String slot) {
        LocalTime start = SLOT_START.get(slot);
        if (date == null || start == null) {
            return true;
        }
        return !LocalDateTime.now().isBefore(LocalDateTime.of(date, start));
    }

    private LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessException(400, "日期不能为空");
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException ex) {
            throw new BusinessException(400, "日期格式应为 yyyy-MM-dd");
        }
    }

    private String checkSlot(String slot) {
        if (slot == null || slot.isBlank() || !SLOT_START.containsKey(slot.trim())) {
            throw new BusinessException(400, "时段不合法");
        }
        return slot.trim();
    }
}
