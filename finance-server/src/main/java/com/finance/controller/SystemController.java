package com.finance.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.finance.common.annotation.OperationLog;
import com.finance.common.result.R;
import com.finance.dto.RoleSaveDTO;
import com.finance.dto.UserSaveDTO;
import com.finance.entity.OperateLog;
import com.finance.service.SystemService;
import com.finance.vo.PermissionNodeVO;
import com.finance.vo.RoleVO;
import com.finance.vo.UserAdminVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统管理接口：用户 / 角色 / 权限分配 / 审计日志
 */
@Tag(name = "系统管理")
@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class SystemController {

    private final SystemService systemService;

    /* ------------------------ 用户管理 ------------------------ */

    @Operation(summary = "用户分页查询（账号或昵称模糊搜索）")
    @SaCheckPermission("menu:user")
    @GetMapping("/user/page")
    public R<IPage<UserAdminVO>> pageUsers(
            @Parameter(description = "账号/昵称关键字") @RequestParam(required = false) String keyword,
            @RequestParam(required = false, defaultValue = "1") Long pageNum,
            @RequestParam(required = false, defaultValue = "10") Long pageSize) {
        return R.ok(systemService.pageUsers(keyword, pageNum, pageSize));
    }

    @Operation(summary = "新增用户（不传密码默认 123456）")
    @SaCheckPermission("user:add")
    @OperationLog(businessType = "用户", operateType = "新增")
    @PostMapping("/user")
    public R<Long> addUser(@Valid @RequestBody UserSaveDTO dto) {
        return R.ok("用户新增成功", systemService.addUser(dto));
    }

    @Operation(summary = "修改用户（昵称 / 角色 / 状态）")
    @SaCheckPermission("user:edit")
    @OperationLog(businessType = "用户", operateType = "修改")
    @PutMapping("/user/{id}")
    public R<Void> updateUser(@PathVariable Long id, @Valid @RequestBody UserSaveDTO dto) {
        systemService.updateUser(id, dto);
        return R.ok();
    }

    @Operation(summary = "删除用户（逻辑删除，管理员与本人不可删）")
    @SaCheckPermission("user:delete")
    @OperationLog(businessType = "用户", operateType = "删除")
    @DeleteMapping("/user/{id}")
    public R<Void> deleteUser(@PathVariable Long id) {
        systemService.deleteUser(id);
        return R.ok();
    }

    @Operation(summary = "重置密码为 123456 并解除锁定")
    @SaCheckPermission("user:reset")
    @OperationLog(businessType = "用户", operateType = "重置密码")
    @PostMapping("/user/{id}/reset-password")
    public R<Void> resetPassword(@PathVariable Long id) {
        systemService.resetPassword(id);
        return R.ok("密码已重置为 123456", null);
    }

    /* ------------------------ 角色管理 ------------------------ */

    @Operation(summary = "角色列表（含已分配权限数量）")
    @SaCheckPermission("menu:role")
    @GetMapping("/role/list")
    public R<List<RoleVO>> listRoles() {
        return R.ok(systemService.listRoles());
    }

    @Operation(summary = "查询角色已分配的权限ID集合")
    @SaCheckPermission("role:assign")
    @GetMapping("/role/{roleId}/permissions")
    public R<List<Long>> rolePermissions(@PathVariable Long roleId) {
        return R.ok(systemService.rolePermissions(roleId));
    }

    @Operation(summary = "查询完整权限树（菜单 + 按钮）")
    @SaCheckPermission("role:assign")
    @GetMapping("/permission/tree")
    public R<List<PermissionNodeVO>> permissionTree() {
        return R.ok(systemService.permissionTree());
    }

    @Operation(summary = "分配权限（全量覆盖）")
    @SaCheckPermission("role:assign")
    @OperationLog(businessType = "角色", operateType = "分配权限")
    @PutMapping("/role/{roleId}/permissions")
    public R<Void> assignPermissions(@PathVariable Long roleId, @RequestBody List<Long> permIds) {
        systemService.assignPermissions(roleId, permIds);
        return R.ok("权限已更新，相关用户需重新登录生效", null);
    }

    @Operation(summary = "新增角色")
    @SaCheckPermission("role:add")
    @OperationLog(businessType = "角色", operateType = "新增")
    @PostMapping("/role")
    public R<Long> addRole(@Valid @RequestBody RoleSaveDTO dto) {
        return R.ok("角色新增成功", systemService.addRole(dto));
    }

    @Operation(summary = "修改角色")
    @SaCheckPermission("role:edit")
    @OperationLog(businessType = "角色", operateType = "修改")
    @PutMapping("/role/{id}")
    public R<Void> updateRole(@PathVariable Long id, @Valid @RequestBody RoleSaveDTO dto) {
        systemService.updateRole(id, dto);
        return R.ok();
    }

    /* ------------------------ 审计日志 ------------------------ */

    @Operation(summary = "审计日志分页查询")
    @SaCheckPermission("log:query")
    @GetMapping("/log/page")
    public R<IPage<OperateLog>> pageLogs(
            @Parameter(description = "操作人账号，模糊匹配") @RequestParam(required = false) String username,
            @Parameter(description = "业务模块，如 账单 / 报销") @RequestParam(required = false) String businessType,
            @Parameter(description = "开始时间") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @Parameter(description = "结束时间") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(required = false, defaultValue = "1") Long pageNum,
            @RequestParam(required = false, defaultValue = "10") Long pageSize) {
        return R.ok(systemService.pageLogs(username, businessType, startTime, endTime, pageNum, pageSize));
    }
}
