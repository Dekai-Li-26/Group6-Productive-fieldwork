package com.lidekai.smartpool.dto;

/**
 * 某个泳池在指定日期和时段的余量信息。
 * bookable 为 false 时表示该时段已经开始，不能再预约。
 */
public record PoolAvailability(
        Long poolId,
        Integer poolNo,
        String name,
        Integer capacity,
        Integer lightOn,
        String date,
        String slot,
        long booked,
        long remaining,
        boolean bookable
) {
}
