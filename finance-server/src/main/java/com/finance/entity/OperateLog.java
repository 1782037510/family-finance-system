package com.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 操作审计日志实体，对应 t_operate_log（只增不删）
 */
@Data
@TableName("t_operate_log")
public class OperateLog implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String username;

    private String ip;

    private String businessType;

    private String operateType;

    /** 修改前 JSON */
    private String beforeData;

    /** 修改后 JSON */
    private String afterData;

    private String traceId;

    private LocalDateTime operateTime;
}
