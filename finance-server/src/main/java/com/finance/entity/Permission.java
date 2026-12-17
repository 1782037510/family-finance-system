package com.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 权限实体（菜单 / 按钮），对应 t_permission
 */
@Data
@TableName("t_permission")
public class Permission implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String permName;

    private String permKey;

    /** 1 菜单，2 按钮 */
    private Integer type;

    private Long parentId;

    private String path;

    private String icon;

    private Integer sort;

    private LocalDateTime createTime;
}
