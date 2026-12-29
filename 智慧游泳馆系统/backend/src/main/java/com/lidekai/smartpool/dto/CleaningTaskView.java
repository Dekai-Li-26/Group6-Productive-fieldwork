package com.lidekai.smartpool.dto;

/**
 * 保洁任务列表展示对象，附带所属泳池的编号、名称和格式化后的时间。
 */
public record CleaningTaskView(
        Long id,
        Long poolId,
        Integer poolNo,
        String poolName,
        String area,
        String content,
        String status,
        String createdAt,
        String completedAt
) {
}
