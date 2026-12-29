package com.lidekai.smartpool.dto;

/**
 * 新增或修改保洁任务时的请求体。
 * status 可空：新增时默认 PENDING，修改时保留原状态；非空时只能是 PENDING 或 DONE。
 */
public record CleaningTaskRequest(
        Long poolId,
        String area,
        String content,
        String status
) {
}
