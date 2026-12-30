package com.lidekai.smartpool.service;

import com.lidekai.smartpool.entity.Pool;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.mapper.PoolMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PoolServiceTest {

    private PoolMapper poolMapper;
    private PoolService poolService;

    @BeforeEach
    void setUp() {
        poolMapper = mock(PoolMapper.class);
        poolService = new PoolService(poolMapper);
    }

    @Test
    void setLightUpdatesPoolState() {
        Pool pool = pool(3L, 0);
        when(poolMapper.selectById(3L)).thenReturn(pool);

        Pool updated = poolService.setLight(3L, true);

        assertEquals(1, updated.getLightOn());
        verify(poolMapper).updateById(pool);
    }

    @Test
    void setLightSkipsUpdateWhenStateAlreadyMatches() {
        Pool pool = pool(2L, 0);
        when(poolMapper.selectById(2L)).thenReturn(pool);

        Pool unchanged = poolService.setLight(2L, false);

        assertEquals(0, unchanged.getLightOn());
        verify(poolMapper, never()).updateById(pool);
    }

    @Test
    void setLightRejectsMissingValue() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> poolService.setLight(1L, null));
        assertEquals(400, error.getCode());
        assertEquals("请指定开灯或关灯", error.getMessage());
    }

    @Test
    void setLightReturns404ForMissingPool() {
        when(poolMapper.selectById(9L)).thenReturn(null);
        BusinessException error = assertThrows(BusinessException.class,
                () -> poolService.setLight(9L, true));
        assertEquals(404, error.getCode());
        assertEquals("泳池不存在", error.getMessage());
    }

    private Pool pool(long id, int lightOn) {
        Pool pool = new Pool();
        pool.setId(id);
        pool.setPoolNo((int) id);
        pool.setName("测试池");
        pool.setCapacity(20);
        pool.setLightOn(lightOn);
        return pool;
    }
}
