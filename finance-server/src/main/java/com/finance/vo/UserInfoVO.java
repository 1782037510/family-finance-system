package com.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 当前登录用户信息（登录接口与 /auth/me 共用）
 */
@Data
@Schema(description = "当前登录用户信息")
public class UserInfoVO implements Serializable {

    @Schema(description = "令牌，仅登录接口返回")
    private String token;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "登录账号")
    private String username;

    @Schema(description = "姓名/昵称")
    private String nickname;

    @Schema(description = "角色ID")
    private Long roleId;

    @Schema(description = "角色名称")
    private String roleName;

    @Schema(description = "角色标识")
    private String roleKey;

    @Schema(description = "数据权限 1仅本人 2本账套 3全部账套")
    private Integer dataScope;

    @Schema(description = "权限标识集合（按钮级）")
    private List<String> permissions;

    @Schema(description = "菜单树")
    private List<MenuVO> menus;
}
