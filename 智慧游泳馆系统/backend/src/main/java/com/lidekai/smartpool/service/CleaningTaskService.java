package com.lidekai.smartpool.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lidekai.smartpool.common.Constants;
import com.lidekai.smartpool.common.PageResult;
import com.lidekai.smartpool.dto.CleaningTaskRequest;
import com.lidekai.smartpool.dto.CleaningTaskView;
import com.lidekai.smartpool.entity.CleaningTask;
import com.lidekai.smartpool.entity.Pool;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.mapper.CleaningTaskMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 后勤保洁任务业务。
 * 状态只允许 PENDING（待处理）和 DONE（已完成）；接口权限由 Controller 的 @AdminOnly 控制。
 */
@Service
public class CleaningTaskService {

    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int MAX_AREA_LENGTH = 50;
    private static final int MAX_CONTENT_LENGTH = 255;

    private final CleaningTaskMapper cleaningTaskMapper;
    private final PoolService poolService;

    public CleaningTaskService(CleaningTaskMapper cleaningTaskMapper, PoolService poolService) {
        this.cleaningTaskMapper = cleaningTaskMapper;
        this.poolService = poolService;
    }

    public PageResult<CleaningTaskView> list(Long poolId, String statusText, long page, long size) {
        if (page < 1) {
            throw new BusinessException(400, "页码必须大于等于 1");
        }
        if (size < 1 || size > 100) {
            throw new BusinessException(400, "每页条数必须在 1 到 100 之间");
        }
        String status = normalizeStatus(statusText, false);
        LambdaQueryWrapper<CleaningTask> wrapper = new LambdaQueryWrapper<CleaningTask>()
                .eq(poolId != null, CleaningTask::getPoolId, poolId)
                .eq(status != null, CleaningTask::getStatus, status)
                // 待处理任务的 completedAt 为空，升序时排在前面；同组内按最新创建时间展示。
                .orderByAsc(CleaningTask::getCompletedAt)
                .orderByDesc(CleaningTask::getCreatedAt)
                .orderByDesc(CleaningTask::getId);
        Page<CleaningTask> result = cleaningTaskMapper.selectPage(new Page<>(page, size), wrapper);
        Map<Long, Pool> pools = poolMap();
        List<CleaningTaskView> records = result.getRecords().stream()
                .map(task -> toView(task, pools))
                .toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(),
                result.getSize(), result.getPages());
    }

    /**
     * 查询待处理任务，供 AI 助手或管理员概览复用。
     */
    public List<CleaningTaskView> pending(Long poolId) {
        List<CleaningTask> tasks = cleaningTaskMapper.selectList(new LambdaQueryWrapper<CleaningTask>()
                .eq(CleaningTask::getStatus, Constants.CLEANING_STATUS_PENDING)
                .eq(poolId != null, CleaningTask::getPoolId, poolId)
                .orderByAsc(CleaningTask::getId));
        Map<Long, Pool> pools = poolMap();
        return tasks.stream().map(task -> toView(task, pools)).toList();
    }

    public CleaningTaskView create(CleaningTaskRequest request) {
        if (request == null) {
            throw new BusinessException(400, "请求体不能为空");
        }
        String status = normalizeStatus(request.status(), false);
        if (status == null) {
            status = Constants.CLEANING_STATUS_PENDING;
        }
        CleaningTask task = new CleaningTask();
        LocalDateTime now = LocalDateTime.now();
        applyFields(task, request, status, now);
        task.setCreatedAt(now);
        cleaningTaskMapper.insert(task);
        return toView(task, poolMap());
    }

    public CleaningTaskView update(long id, CleaningTaskRequest request) {
        CleaningTask task = getRequired(id);
        if (request == null) {
            throw new BusinessException(400, "请求体不能为空");
        }
        String status = normalizeStatus(request.status(), false);
        if (status == null) {
            status = task.getStatus();
        }
        applyFields(task, request, status, LocalDateTime.now());
        cleaningTaskMapper.updateById(task);
        return toView(task, poolMap());
    }

    public CleaningTaskView complete(long id) {
        CleaningTask task = getRequired(id);
        if (Constants.CLEANING_STATUS_DONE.equals(task.getStatus())) {
            return toView(task, poolMap());
        }
        task.setStatus(Constants.CLEANING_STATUS_DONE);
        task.setCompletedAt(LocalDateTime.now());
        cleaningTaskMapper.updateById(task);
        return toView(task, poolMap());
    }

    public void delete(long id) {
        CleaningTask task = getRequired(id);
        cleaningTaskMapper.deleteById(task.getId());
    }

    private CleaningTask getRequired(long id) {
        CleaningTask task = cleaningTaskMapper.selectById(id);
        if (task == null) {
            throw new BusinessException(404, "保洁任务不存在");
        }
        return task;
    }

    private void applyFields(CleaningTask task, CleaningTaskRequest request,
                             String status, LocalDateTime now) {
        if (request.poolId() == null) {
            throw new BusinessException(400, "请选择泳池");
        }
        poolService.getRequired(request.poolId());

        String area = requiredText(request.area(), "保洁区域不能为空", MAX_AREA_LENGTH, "保洁区域不能超过 50 个字符");
        String content = requiredText(request.content(), "保洁内容不能为空", MAX_CONTENT_LENGTH,
                "保洁内容不能超过 255 个字符");

        task.setPoolId(request.poolId());
        task.setArea(area);
        task.setContent(content);
        task.setStatus(status);
        if (Constants.CLEANING_STATUS_DONE.equals(status)) {
            if (task.getCompletedAt() == null) {
                task.setCompletedAt(now);
            }
        } else {
            task.setCompletedAt(null);
        }
    }

    private String requiredText(String value, String emptyMessage, int maxLength, String tooLongMessage) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            throw new BusinessException(400, emptyMessage);
        }
        if (text.length() > maxLength) {
            throw new BusinessException(400, tooLongMessage);
        }
        return text;
    }

    private String normalizeStatus(String value, boolean required) {
        String status = value == null ? "" : value.trim();
        if (status.isEmpty()) {
            if (required) {
                throw new BusinessException(400, "保洁状态不能为空");
            }
            return null;
        }
        if (!Constants.CLEANING_STATUS_PENDING.equals(status)
                && !Constants.CLEANING_STATUS_DONE.equals(status)) {
            throw new BusinessException(400, "保洁状态只能是 PENDING 或 DONE");
        }
        return status;
    }

    private Map<Long, Pool> poolMap() {
        return poolService.list().stream()
                .collect(Collectors.toMap(Pool::getId, Function.identity()));
    }

    private CleaningTaskView toView(CleaningTask task, Map<Long, Pool> pools) {
        Pool pool = pools.get(task.getPoolId());
        return new CleaningTaskView(
                task.getId(),
                task.getPoolId(),
                pool == null ? null : pool.getPoolNo(),
                pool == null ? null : pool.getName(),
                task.getArea(),
                task.getContent(),
                task.getStatus(),
                task.getCreatedAt() == null ? null : task.getCreatedAt().format(DATE_TIME_FORMAT),
                task.getCompletedAt() == null ? null : task.getCompletedAt().format(DATE_TIME_FORMAT)
        );
    }
}
