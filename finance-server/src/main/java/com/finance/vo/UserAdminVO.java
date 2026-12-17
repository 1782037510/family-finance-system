package com.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户管理列表展示对象
 */
@Data
@Schema(description = "用户管理列表展示对象")
public class UserAdminVO implements Serializable {

    private Long id;

    private String username;

    private String nickname;

    private Long roleId;

    private String roleName;

    @Schema(description = "状态 1启用 0禁用")
    private Integer status;

    @Schema(description = "连续登录失败次数")
    private Integer loginFailCount;

    @Schema(description = "锁定截止时间")
    private LocalDateTime lockUntil;

    private LocalDateTime createTime;
}
