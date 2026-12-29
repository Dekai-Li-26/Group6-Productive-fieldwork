package com.lidekai.smartpool.dto;

/**
 * 教练/救生员列表展示对象，附带泳池编号、泳池名称和证书状态。
 * certStatus：VALID（有效）/ EXPIRING_SOON（30 天内到期）/ EXPIRED（已过期）/ NONE（无证书）。
 */
public record StaffView(
        Long id,
        String name,
        String staffType,
        String phone,
        String certNo,
        String certExpiry,
        Long poolId,
        Integer poolNo,
        String poolName,
        Integer onDuty,
        String certStatus
) {
}
