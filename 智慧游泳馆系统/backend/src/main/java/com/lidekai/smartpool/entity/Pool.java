package com.lidekai.smartpool.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 泳池基础信息，lightOn：0 关闭、1 开启。
 */
@Data
@TableName("pool")
public class Pool {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Integer poolNo;

    private String name;

    private Integer capacity;

    private Integer lightOn;
}
