package com.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 角色列表展示对象
 */
@Data
@Schema(description = "角色列表展示对象")
public class RoleVO implements Serializable {

    private Long id;

    private String roleName;

    private String roleKey;

    @Schema(description = "数据权限 1仅本人 2本账套 3全部账套")
    private Integer dataScope;

    @Schema(description = "已分配权限数量")
    private Long permCount;
}
