package com.lidekai.smartpool.dto;

/**
 * 新增/修改教练、救生员时的请求体。
 * staffType：COACH / LIFEGUARD；onDuty：0 不在岗、1 在岗。
 */
public record StaffRequest(
        String name,
        String staffType,
        String phone,
        String certNo,
        String certExpiry,
        Long poolId,
        Integer onDuty
) {
}
