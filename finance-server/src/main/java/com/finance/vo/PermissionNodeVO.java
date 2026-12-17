package com.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 权限树节点（角色分配权限页面用）
 */
@Data
@Schema(description = "权限树节点")
public class PermissionNodeVO implements Serializable {

    private Long id;

    @Schema(description = "权限名称")
    private String permName;

    @Schema(description = "权限标识，按钮权限如 bill:add")
    private String permKey;

    @Schema(description = "类型 1菜单 2按钮")
    private Integer type;

    private Long parentId;

    private Integer sort;

    private List<PermissionNodeVO> children = new ArrayList<>();
}
