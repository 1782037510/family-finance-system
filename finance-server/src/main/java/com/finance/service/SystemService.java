package com.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.finance.dto.RoleSaveDTO;
import com.finance.dto.UserSaveDTO;
import com.finance.entity.OperateLog;
import com.finance.vo.PermissionNodeVO;
import com.finance.vo.RoleVO;
import com.finance.vo.UserAdminVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统管理服务（用户 / 角色 / 权限分配 / 审计日志）
 */
public interface SystemService {

    /* ------------------------ 用户管理 ------------------------ */

    IPage<UserAdminVO> pageUsers(String keyword, Long pageNum, Long pageSize);

    Long addUser(UserSaveDTO dto);

    void updateUser(Long id, UserSaveDTO dto);

    void deleteUser(Long id);

    /**
     * 重置密码为默认值，并解除账号锁定
     */
    void resetPassword(Long id);

    /* ------------------------ 角色管理 ------------------------ */

    List<RoleVO> listRoles();

    /**
     * 查询某角色已分配的权限ID集合（前端回显勾选）
     */
    List<Long> rolePermissions(Long roleId);

    /**
     * 全量覆盖式分配权限
     */
    void assignPermissions(Long roleId, List<Long> permIds);

    /**
     * 查询完整权限树（菜单 + 按钮），角色分配权限页面用
     */
    List<PermissionNodeVO> permissionTree();

    Long addRole(RoleSaveDTO dto);

    void updateRole(Long id, RoleSaveDTO dto);

    /* ------------------------ 审计日志 ------------------------ */

    IPage<OperateLog> pageLogs(String username, String businessType,
                               LocalDateTime startTime, LocalDateTime endTime,
                               Long pageNum, Long pageSize);
}
