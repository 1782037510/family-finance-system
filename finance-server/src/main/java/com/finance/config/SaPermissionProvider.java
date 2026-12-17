package com.finance.config;

import cn.dev33.satoken.stp.StpInterface;
import com.finance.entity.Role;
import com.finance.entity.User;
import com.finance.mapper.PermissionMapper;
import com.finance.mapper.RoleMapper;
import com.finance.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * Sa-Token 权限数据源
 * <p>
 * @SaCheckPermission 校验时会调用这里拿权限码。
 * 当前直接查库（权限表仅几十行、走索引，开销很小）；
 * 若后续权限量大，可在此加 Redis 缓存，30 分钟过期。
 */
@Component
@RequiredArgsConstructor
public class SaPermissionProvider implements StpInterface {

    private final UserMapper userMapper;

    private final RoleMapper roleMapper;

    private final PermissionMapper permissionMapper;

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        Long userId = Long.valueOf(String.valueOf(loginId));
        User user = userMapper.selectById(userId);
        if (user == null || user.getRoleId() == null) {
            return Collections.emptyList();
        }
        List<String> perms = permissionMapper.selectPermKeysByRoleId(user.getRoleId());
        return perms == null ? Collections.emptyList() : perms;
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        Long userId = Long.valueOf(String.valueOf(loginId));
        User user = userMapper.selectById(userId);
        if (user == null || user.getRoleId() == null) {
            return Collections.emptyList();
        }
        Role role = roleMapper.selectById(user.getRoleId());
        return role == null ? Collections.emptyList() : List.of(role.getRoleKey());
    }
}
