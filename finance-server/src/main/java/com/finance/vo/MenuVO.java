package com.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 菜单树节点
 */
@Data
@Schema(description = "菜单树节点")
public class MenuVO implements Serializable {

    @Schema(description = "权限ID")
    private Long id;

    @Schema(description = "菜单名称")
    private String name;

    @Schema(description = "前端路由路径")
    private String path;

    @Schema(description = "图标")
    private String icon;

    @Schema(description = "父级ID")
    private Long parentId;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "子菜单")
    private List<MenuVO> children;
}
