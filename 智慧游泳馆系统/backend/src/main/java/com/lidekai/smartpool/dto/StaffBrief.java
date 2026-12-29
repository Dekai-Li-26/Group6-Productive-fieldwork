package com.lidekai.smartpool.dto;

/**
 * 在岗人员简要信息，供 AI 和普通用户查询使用。
 * 只保留姓名、类型和负责泳池，不返回电话、证书编号等敏感信息。
 */
public record StaffBrief(
        Long id,
        String name,
        String staffType,
        Long poolId,
        Integer poolNo,
        String poolName
) {
}
