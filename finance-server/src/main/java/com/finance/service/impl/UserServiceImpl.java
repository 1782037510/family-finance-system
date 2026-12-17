package com.finance.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.finance.common.exception.BusinessException;
import com.finance.common.result.ResultCode;
import com.finance.dto.LoginDTO;
import com.finance.entity.Permission;
import com.finance.entity.Role;
import com.finance.entity.User;
import com.finance.mapper.PermissionMapper;
import com.finance.mapper.RoleMapper;
import com.finance.mapper.UserMapper;
import com.finance.service.UserService;
import com.finance.vo.MenuVO;
import com.finance.vo.UserInfoVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户服务实现
 * <p>
 * 已实现企业级要点：
 * 1. 密码 BCrypt 校验，不存明文；
 * 2. 连续 5 次登录失败锁定 15 分钟；
 * 3. 禁用账号拦截；
 * 4. 登录成功后签发 Sa-Token，并返回菜单与按钮权限。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final int MAX_FAIL_COUNT = 5;

    private static final int LOCK_MINUTES = 15;

    private final UserMapper userMapper;

    private final RoleMapper roleMapper;

    private final PermissionMapper permissionMapper;

    private final BCryptPasswordEncoder passwordEncoder;

    @Override
    public UserInfoVO login(LoginDTO dto) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, dto.getUsername()));

        if (user == null) {
            throw new BusinessException(ResultCode.LOGIN_FAIL);
        }

        if (user.getStatus() == null || user.getStatus() == 0) {
            throw new BusinessException(ResultCode.ACCOUNT_DISABLED);
        }

        if (user.getLockUntil() != null && user.getLockUntil().isAfter(LocalDateTime.now())) {
            throw new BusinessException(ResultCode.ACCOUNT_LOCKED);
        }

        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            recordLoginFail(user);
            throw new BusinessException(ResultCode.LOGIN_FAIL);
        }

        // 登录成功：清零失败次数与锁定时间
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, user.getId())
                .set(User::getLoginFailCount, 0)
                .set(User::getLockUntil, null));

        StpUtil.login(user.getId());
        // 把账号名写入会话，供审计日志等场景直接读取
        StpUtil.getSession().set("username", user.getUsername());

        UserInfoVO vo = buildUserInfo(user);
        vo.setToken(StpUtil.getTokenValue());
        log.info("用户登录成功: userId={}, username={}", user.getId(), user.getUsername());
        return vo;
    }

    @Override
    public UserInfoVO currentUser() {
        Long userId = StpUtil.getLoginIdAsLong();
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        UserInfoVO vo = buildUserInfo(user);
        vo.setToken(StpUtil.getTokenValue());
        return vo;
    }

    @Override
    public void logout() {
        StpUtil.logout();
    }

    /**
     * 记录登录失败次数，达到阈值锁定账号
     */
    private void recordLoginFail(User user) {
        int failCount = (user.getLoginFailCount() == null ? 0 : user.getLoginFailCount()) + 1;
        LambdaUpdateWrapper<User> wrapper = new LambdaUpdateWrapper<User>()
                .eq(User::getId, user.getId());

        if (failCount >= MAX_FAIL_COUNT) {
            wrapper.set(User::getLoginFailCount, 0)
                    .set(User::getLockUntil, LocalDateTime.now().plusMinutes(LOCK_MINUTES));
            log.warn("账号连续登录失败达到阈值，锁定 {} 分钟: username={}", LOCK_MINUTES, user.getUsername());
        } else {
            wrapper.set(User::getLoginFailCount, failCount);
        }
        userMapper.update(null, wrapper);
    }

    /**
     * 组装用户信息：角色、数据权限、按钮权限、菜单树
     */
    private UserInfoVO buildUserInfo(User user) {
        UserInfoVO vo = new UserInfoVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRoleId(user.getRoleId());

        Role role = user.getRoleId() == null ? null : roleMapper.selectById(user.getRoleId());
        if (role != null) {
            vo.setRoleName(role.getRoleName());
            vo.setRoleKey(role.getRoleKey());
            vo.setDataScope(role.getDataScope());
        }

        if (user.getRoleId() != null) {
            vo.setPermissions(permissionMapper.selectPermKeysByRoleId(user.getRoleId()));
            vo.setMenus(buildMenuTree(permissionMapper.selectMenusByRoleId(user.getRoleId())));
        } else {
            vo.setPermissions(List.of());
            vo.setMenus(List.of());
        }
        return vo;
    }

    /**
     * 把扁平菜单列表组装成树
     * <p>
     * 用 TreeMap 按 sort 排序：菜单顺序由 t_permission.sort 决定，
     * 之前遍历 HashMap.values() 等于顺序随机，前端看到的菜单每次可能不一样。
     */
    private List<MenuVO> buildMenuTree(List<Permission> permissions) {
        Map<Long, MenuVO> nodeMap = new LinkedHashMap<>();
        Map<Long, Integer> sortMap = new HashMap<>();
        for (Permission p : permissions) {
            MenuVO node = new MenuVO();
            node.setId(p.getId());
            node.setName(p.getPermName());
            node.setPath(p.getPath());
            node.setIcon(p.getIcon());
            node.setParentId(p.getParentId());
            node.setSort(p.getSort());
            node.setChildren(new ArrayList<>());
            nodeMap.put(p.getId(), node);
            sortMap.put(p.getId(), p.getSort() == null ? 0 : p.getSort());
        }

        List<MenuVO> roots = new ArrayList<>();
        for (MenuVO node : nodeMap.values()) {
            Long parentId = node.getParentId();
            if (parentId == null || parentId == 0L || !nodeMap.containsKey(parentId)) {
                roots.add(node);
            } else {
                nodeMap.get(parentId).getChildren().add(node);
            }
        }

        // 同级按 sort 升序，sort 相同再按 id 升序，保证顺序稳定
        Comparator<MenuVO> bySort = Comparator
                .comparingInt((MenuVO n) -> sortMap.getOrDefault(n.getId(), 0))
                .thenComparing(MenuVO::getId);
        roots.sort(bySort);
        roots.forEach(r -> r.getChildren().sort(bySort));
        return roots;
    }
}
