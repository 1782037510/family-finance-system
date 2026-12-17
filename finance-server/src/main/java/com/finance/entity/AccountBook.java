package com.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 账套实体，对应 t_account_book
 */
@Data
@TableName("t_account_book")
public class AccountBook implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String bookName;

    private String remark;

    private Integer status;

    private Long createUser;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
