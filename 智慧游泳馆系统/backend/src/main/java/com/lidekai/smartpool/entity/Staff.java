package com.lidekai.smartpool.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;

/**
 * 教练 / 救生员登记信息。
 * staffType：COACH / LIFEGUARD；onDuty：0 不在岗、1 在岗。
 */
@Data
@TableName("staff")
public class Staff {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String staffType;

    private String phone;

    private String certNo;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate certExpiry;

    private Long poolId;

    private Integer onDuty;
}
