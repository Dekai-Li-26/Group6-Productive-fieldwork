package com.lidekai.smartpool.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lidekai.smartpool.entity.Pool;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.mapper.PoolMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PoolService {

    private final PoolMapper poolMapper;

    public PoolService(PoolMapper poolMapper) {
        this.poolMapper = poolMapper;
    }

    public List<Pool> list() {
        return poolMapper.selectList(new LambdaQueryWrapper<Pool>()
                .orderByAsc(Pool::getPoolNo));
    }

    public Pool getRequired(long id) {
        Pool pool = poolMapper.selectById(id);
        if (pool == null) {
            throw new BusinessException(404, "泳池不存在");
        }
        return pool;
    }

    /**
     * 管理员切换泳池灯源状态。只修改 pool.light_on，不连接任何真实设备。
     */
    public Pool setLight(long id, Boolean lightOn) {
        if (lightOn == null) {
            throw new BusinessException(400, "请指定开灯或关灯");
        }
        Pool pool = getRequired(id);
        int target = lightOn ? 1 : 0;
        if (pool.getLightOn() == null || pool.getLightOn() != target) {
            pool.setLightOn(target);
            poolMapper.updateById(pool);
        }
        return pool;
    }
}
