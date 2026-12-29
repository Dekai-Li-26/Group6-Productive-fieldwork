package com.lidekai.smartpool.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lidekai.smartpool.entity.Pool;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface PoolMapper extends BaseMapper<Pool> {

    /**
     * 预约写入前锁定泳池行，用于同一泳池同一时段的并发容量校验。
     */
    @Select("SELECT id, pool_no, name, capacity, light_on FROM pool WHERE id = #{id} FOR UPDATE")
    Pool selectByIdForUpdate(@Param("id") Long id);
}
