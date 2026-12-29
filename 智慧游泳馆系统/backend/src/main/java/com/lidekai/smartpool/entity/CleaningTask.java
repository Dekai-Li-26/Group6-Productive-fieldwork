package com.lidekai.smartpool.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后勤保洁任务。status：PENDING（待处理）/ DONE（已完成）。
 */
@Data
@TableName("cleaning_task")
public class CleaningTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long poolId;

    private String area;

    private String content;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime completedAt;
}
