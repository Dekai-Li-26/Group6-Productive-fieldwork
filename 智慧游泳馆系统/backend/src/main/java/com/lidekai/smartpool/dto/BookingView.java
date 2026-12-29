package com.lidekai.smartpool.dto;

/**
 * 预约展示对象，附带泳池名称、用户姓名以及当前是否可取消。
 */
public record BookingView(
        Long id,
        Long userId,
        String userName,
        Long poolId,
        String poolName,
        String bookingDate,
        String slot,
        String status,
        String createdAt,
        boolean cancellable
) {
}
