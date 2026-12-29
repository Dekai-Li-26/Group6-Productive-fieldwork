package com.lidekai.smartpool.service;

import com.lidekai.smartpool.dto.CleaningTaskRequest;
import com.lidekai.smartpool.dto.CleaningTaskView;
import com.lidekai.smartpool.entity.CleaningTask;
import com.lidekai.smartpool.entity.Pool;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.mapper.CleaningTaskMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CleaningTaskServiceTest {

    private CleaningTaskMapper cleaningTaskMapper;
    private PoolService poolService;
    private CleaningTaskService cleaningTaskService;
    private Pool pool;

    @BeforeEach
    void setUp() {
        cleaningTaskMapper = mock(CleaningTaskMapper.class);
        poolService = mock(PoolService.class);
        cleaningTaskService = new CleaningTaskService(cleaningTaskMapper, poolService);
        pool = new Pool();
        pool.setId(1L);
        pool.setPoolNo(1);
        pool.setName("标准池");
        pool.setCapacity(40);
        pool.setLightOn(0);
        when(poolService.getRequired(1L)).thenReturn(pool);
        when(poolService.list()).thenReturn(List.of(pool));
    }

    @Test
    void createDefaultsToPendingAndTrimsFields() {
        doAnswer(invocation -> {
            CleaningTask task = invocation.getArgument(0);
            task.setId(10L);
            return 1;
        }).when(cleaningTaskMapper).insert(any(CleaningTask.class));

        CleaningTaskView view = cleaningTaskService.create(
                new CleaningTaskRequest(1L, "  更衣室  ", "  地面清洁与消毒  ", null));

        assertEquals(10L, view.id());
        assertEquals(1L, view.poolId());
        assertEquals(1, view.poolNo());
        assertEquals("标准池", view.poolName());
        assertEquals("更衣室", view.area());
        assertEquals("地面清洁与消毒", view.content());
        assertEquals("PENDING", view.status());
        assertNotNull(view.createdAt());
        assertNull(view.completedAt());
        verify(cleaningTaskMapper).insert(any(CleaningTask.class));
    }

    @Test
    void createRejectsInvalidStatus() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> cleaningTaskService.create(new CleaningTaskRequest(1L, "更衣室", "地面消毒", "INVALID")));
        assertEquals(400, error.getCode());
        assertEquals("保洁状态只能是 PENDING 或 DONE", error.getMessage());
        verify(cleaningTaskMapper, never()).insert(any(CleaningTask.class));
    }

    @Test
    void createRejectsMissingContent() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> cleaningTaskService.create(new CleaningTaskRequest(1L, "更衣室", "   ", null)));
        assertEquals(400, error.getCode());
        assertEquals("保洁内容不能为空", error.getMessage());
    }

    @Test
    void updateToDoneSetsCompletedAt() {
        CleaningTask task = pendingTask(3L);
        when(cleaningTaskMapper.selectById(3L)).thenReturn(task);

        CleaningTaskView view = cleaningTaskService.update(
                3L, new CleaningTaskRequest(1L, "更衣室", "地面清洁并消毒", "DONE"));

        assertEquals("DONE", task.getStatus());
        assertNotNull(task.getCompletedAt());
        assertNotNull(view.completedAt());
        verify(cleaningTaskMapper).updateById(task);
    }

    @Test
    void completeIsIdempotentForDoneTask() {
        CleaningTask task = pendingTask(4L);
        LocalDateTime completedAt = LocalDateTime.of(2026, 12, 29, 10, 30);
        task.setStatus("DONE");
        task.setCompletedAt(completedAt);
        when(cleaningTaskMapper.selectById(4L)).thenReturn(task);

        CleaningTaskView view = cleaningTaskService.complete(4L);

        assertEquals("DONE", view.status());
        assertEquals(completedAt, task.getCompletedAt());
        verify(cleaningTaskMapper, never()).updateById(any(CleaningTask.class));
    }

    @Test
    void deleteMissingTaskReturns404() {
        when(cleaningTaskMapper.selectById(99L)).thenReturn(null);
        BusinessException error = assertThrows(BusinessException.class,
                () -> cleaningTaskService.delete(99L));
        assertEquals(404, error.getCode());
        assertEquals("保洁任务不存在", error.getMessage());
    }

    @Test
    void pendingReturnsOnlyPendingTasksWithPoolInfo() {
        CleaningTask task = pendingTask(5L);
        when(cleaningTaskMapper.selectList(any())).thenReturn(List.of(task));

        List<CleaningTaskView> tasks = cleaningTaskService.pending(1L);

        assertEquals(1, tasks.size());
        assertEquals("PENDING", tasks.get(0).status());
        assertEquals("标准池", tasks.get(0).poolName());
        assertEquals("更衣室", tasks.get(0).area());
    }

    @Test
    void listRejectsInvalidPageSize() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> cleaningTaskService.list(null, null, 1, 101));
        assertEquals(400, error.getCode());
        assertEquals("每页条数必须在 1 到 100 之间", error.getMessage());
    }

    private CleaningTask pendingTask(long id) {
        CleaningTask task = new CleaningTask();
        task.setId(id);
        task.setPoolId(1L);
        task.setArea("更衣室");
        task.setContent("地面清洁与消毒");
        task.setStatus("PENDING");
        task.setCreatedAt(LocalDateTime.of(2026, 12, 29, 9, 0));
        return task;
    }
}
