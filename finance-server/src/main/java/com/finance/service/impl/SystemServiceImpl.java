package com.finance.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.finance.common.exception.BusinessException;
import com.finance.common.result.ResultCode;
import com.finance.dto.RoleSaveDTO;
import com.finance.dto.UserSaveDTO;
import com.finance.entity.OperateLog;
import com.finance.entity.Permission;
import com.finance.entity.Role;
import com.finance.entity.RolePermission;
import com.finance.entity.User;
import com.finance.mapper.OperateLogMapper;
import com.finance.mapper.PermissionMapper;
import com.finance.mapper.RoleMapper;
import com.finance.mapper.RolePermissionMapper;
import com.finance.mapper.UserMapper;
import com.finance.service.SystemService;
import com.finance.vo.PermissionNodeVO;
import com.finance.vo.RoleVO;
import com.finance.vo.UserAdminVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 系统管理实现
 * <p>
 * 企业级要点：
 * 1. 用户列表一次查询 + 批量填角色名，避免 N+1；
 * 2. 禁止删除管理员账号与自己；
 * 3. 权限分配采用「先校验、再全量覆盖」，放在同一事务；
 * 4. 审计日志只读，不提供修改与删除接口（可追溯）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemServiceImpl implements SystemService {

    private static final String DEFAULT_PASSWORD = "123456";

    private static final String PROTECTED_USERNAME = "admin";

    private final UserMapper userMapper;

    private final RoleMapper roleMapper;

    private final PermissionMapper permissionMapper;

    private final RolePermissionMapper rolePermissionMapper;

    private final OperateLogMapper operateLogMapper;

    private final BCryptPasswordEncoder passwordEncoder;

    /* ------------------------ 用户管理 ------------------------ */

    @Override
    public IPage<UserAdminVO> pageUsers(String keyword, Long pageNum, Long pageSize) {
        long current = pageNum == null || pageNum < 1 ? 1L : pageNum;
        long size = pageSize == null || pageSize < 1 ? 10L : Math.min(pageSize, 100L);

        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>()
                .and(keyword != null && !keyword.isBlank(),
                        q -> q.like(User::getUsername, keyword).or().like(User::getNickname, keyword))
                .orderByAsc(User::getId);

        IPage<User> page = userMapper.selectPage(new Page<>(current, size), wrapper);

        Map<Long, String> roleNameMap = new HashMap<>();
        for (Role role : roleMapper.selectList(null)) {
            roleNameMap.put(role.getId(), role.getRoleName());
        }

        return page.convert(user -> {
            UserAdminVO vo = new UserAdminVO();
            vo.setId(user.getId());
            vo.setUsername(user.getUsername());
            vo.setNickname(user.getNickname());
            vo.setRoleId(user.getRoleId());
            vo.setRoleName(user.getRoleId() == null ? "" : roleNameMap.getOrDefault(user.getRoleId(), ""));
            vo.setStatus(user.getStatus());
            vo.setLoginFailCount(user.getLoginFailCount());
            vo.setLockUntil(user.getLockUntil());
            vo.setCreateTime(user.getCreateTime());
            return vo;
        });
    }

    @Override
    public Long addUser(UserSaveDTO dto) {
        if (dto.getUsername() == null || dto.getUsername().isBlank()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "新增用户时账号不能为空");
        }
        Long exist = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, dto.getUsername()));
        if (exist != null && exist > 0) {
            throw new BusinessException("账号已存在：" + dto.getUsername());
        }
        if (roleMapper.selectById(dto.getRoleId()) == null) {
            throw new BusinessException("角色不存在");
        }

        String rawPassword = (dto.getPassword() == null || dto.getPassword().isBlank())
                ? DEFAULT_PASSWORD : dto.getPassword();

        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setNickname(dto.getNickname().trim());
        user.setRoleId(dto.getRoleId());
        user.setStatus(dto.getStatus());
        user.setLoginFailCount(0);
        // 资金操作密码同样初始化，后续可在个人中心修改
        user.setSecondPwd(passwordEncoder.encode(rawPassword));
        userMapper.insert(user);
        log.info("新增用户: username={}, roleId={}", user.getUsername(), user.getRoleId());
        return user.getId();
    }

    @Override
    public void updateUser(Long id, UserSaveDTO dto) {
        User exist = userMapper.selectById(id);
        if (exist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "用户不存在");
        }
        if (roleMapper.selectById(dto.getRoleId()) == null) {
            throw new BusinessException("角色不存在");
        }
        // 账号不允许修改，避免登录凭据变化导致无法追溯
        User update = new User();
        update.setId(id);
        update.setNickname(dto.getNickname().trim());
        update.setRoleId(dto.getRoleId());
        update.setStatus(dto.getStatus());
        userMapper.updateById(update);
    }

    @Override
    public void deleteUser(Long id) {
        User exist = userMapper.selectById(id);
        if (exist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "用户不存在");
        }
        if (PROTECTED_USERNAME.equals(exist.getUsername())) {
            throw new BusinessException("管理员账号不允许删除");
        }
        if (id.equals(StpUtil.getLoginIdAsLong())) {
            throw new BusinessException("不能删除当前登录账号");
        }
        // 逻辑删除不会真正删行，username 上的唯一索引仍被这条"已删除"记录占着，
        // 结果同名账号永远无法再创建（新增会直接抛 DuplicateKeyException 变成 500）。
        // 这里把账号名改成墓碑值，既保留审计痕迹，又把原名释放出来。
        String tombstone = exist.getUsername() + "#del" + id;
        if (tombstone.length() > 50) {
            tombstone = tombstone.substring(0, 50);
        }
        User rename = new User();
        rename.setId(id);
        rename.setUsername(tombstone);
        userMapper.updateById(rename);
        userMapper.deleteById(id);
    }

    @Override
    public void resetPassword(Long id) {
        User exist = userMapper.selectById(id);
        if (exist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "用户不存在");
        }
        // 用 UpdateWrapper 显式 set(null)：updateById 走的是 NOT_NULL 策略，
        // lockUntil=null 不会进 SET 语句，被锁的用户重置密码后还得继续等锁到期
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, id)
                .set(User::getPassword, passwordEncoder.encode(DEFAULT_PASSWORD))
                .set(User::getLoginFailCount, 0)
                .set(User::getLockUntil, null));
        // 让该用户当前登录态立即失效，必须重新登录
        StpUtil.logout(id);
        log.info("重置用户密码: userId={}", id);
    }

    /* ------------------------ 角色管理 ------------------------ */

    /**
     * 数据范围只保留两档：1 仅本人 / 3 全部账套。
     * 历史值 2（本账套）在库里已经没有对应实现，写进来时统一归到 3，
     * 避免界面上选了一个实际不生效的值。
     */
    private Integer normalizeDataScope(Integer dataScope) {
        return dataScope != null && dataScope == 2 ? 3 : dataScope;
    }

    @Override
    public List<RoleVO> listRoles() {
        List<Role> roles = roleMapper.selectList(new LambdaQueryWrapper<Role>().orderByAsc(Role::getId));
        List<RolePermission> all = rolePermissionMapper.selectList(null);
        Map<Long, Long> countMap = all.stream()
                .collect(Collectors.groupingBy(RolePermission::getRoleId, Collectors.counting()));

        return roles.stream().map(role -> {
            RoleVO vo = new RoleVO();
            vo.setId(role.getId());
            vo.setRoleName(role.getRoleName());
            vo.setRoleKey(role.getRoleKey());
            vo.setDataScope(role.getDataScope());
            vo.setPermCount(countMap.getOrDefault(role.getId(), 0L));
            return vo;
        }).toList();
    }

    @Override
    public List<Long> rolePermissions(Long roleId) {
        if (roleMapper.selectById(roleId) == null) {
            throw new BusinessException("角色不存在");
        }
        return rolePermissionMapper.selectList(new LambdaQueryWrapper<RolePermission>()
                        .eq(RolePermission::getRoleId, roleId))
                .stream().map(RolePermission::getPermId).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignPermissions(Long roleId, List<Long> permIds) {
        if (roleMapper.selectById(roleId) == null) {
            throw new BusinessException("角色不存在");
        }

        List<Long> distinctIds = permIds == null ? List.of()
                : permIds.stream().filter(java.util.Objects::nonNull).distinct().toList();

        if (!distinctIds.isEmpty()) {
            Long valid = permissionMapper.selectCount(new LambdaQueryWrapper<Permission>()
                    .in(Permission::getId, distinctIds));
            if (valid == null || valid != distinctIds.size()) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "存在非法的权限ID");
            }
        }

        // 全量覆盖：先清空旧关联，再写入新关联
        rolePermissionMapper.delete(new LambdaQueryWrapper<RolePermission>()
                .eq(RolePermission::getRoleId, roleId));
        for (Long permId : distinctIds) {
            RolePermission rp = new RolePermission();
            rp.setRoleId(roleId);
            rp.setPermId(permId);
            rolePermissionMapper.insert(rp);
        }
        log.info("角色权限分配完成: roleId={}, count={}", roleId, distinctIds.size());
    }

    @Override
    public List<PermissionNodeVO> permissionTree() {
        List<Permission> all = permissionMapper.selectList(new LambdaQueryWrapper<Permission>()
                .orderByAsc(Permission::getParentId)
                .orderByAsc(Permission::getSort)
                .orderByAsc(Permission::getId));

        Map<Long, PermissionNodeVO> nodeMap = new HashMap<>();
        for (Permission p : all) {
            PermissionNodeVO node = new PermissionNodeVO();
            node.setId(p.getId());
            node.setPermName(p.getPermName());
            node.setPermKey(p.getPermKey());
            node.setType(p.getType());
            node.setParentId(p.getParentId());
            node.setSort(p.getSort());
            nodeMap.put(p.getId(), node);
        }

        List<PermissionNodeVO> roots = new ArrayList<>();
        for (Permission p : all) {
            PermissionNodeVO node = nodeMap.get(p.getId());
            Long parentId = p.getParentId();
            if (parentId == null || parentId == 0L || !nodeMap.containsKey(parentId)) {
                roots.add(node);
            } else {
                nodeMap.get(parentId).getChildren().add(node);
            }
        }
        return roots;
    }

    @Override
    public Long addRole(RoleSaveDTO dto) {
        Long exist = roleMapper.selectCount(new LambdaQueryWrapper<Role>()
                .eq(Role::getRoleKey, dto.getRoleKey()));
        if (exist != null && exist > 0) {
            throw new BusinessException("角色标识已存在：" + dto.getRoleKey());
        }
        Role role = new Role();
        role.setRoleName(dto.getRoleName().trim());
        role.setRoleKey(dto.getRoleKey());
        role.setDataScope(normalizeDataScope(dto.getDataScope()));
        roleMapper.insert(role);
        return role.getId();
    }

    @Override
    public void updateRole(Long id, RoleSaveDTO dto) {
        Role exist = roleMapper.selectById(id);
        if (exist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "角色不存在");
        }
        Long dup = roleMapper.selectCount(new LambdaQueryWrapper<Role>()
                .eq(Role::getRoleKey, dto.getRoleKey())
                .ne(Role::getId, id));
        if (dup != null && dup > 0) {
            throw new BusinessException("角色标识已存在：" + dto.getRoleKey());
        }
        Role update = new Role();
        update.setId(id);
        update.setRoleName(dto.getRoleName().trim());
        update.setRoleKey(dto.getRoleKey());
        update.setDataScope(normalizeDataScope(dto.getDataScope()));
        roleMapper.updateById(update);
    }

    /* ------------------------ 审计日志 ------------------------ */

    @Override
    public IPage<OperateLog> pageLogs(String username, String businessType,
                                      LocalDateTime startTime, LocalDateTime endTime,
                                      Long pageNum, Long pageSize) {
        long current = pageNum == null || pageNum < 1 ? 1L : pageNum;
        long size = pageSize == null || pageSize < 1 ? 10L : Math.min(pageSize, 100L);

        LambdaQueryWrapper<OperateLog> wrapper = new LambdaQueryWrapper<OperateLog>()
                .like(username != null && !username.isBlank(), OperateLog::getUsername, username)
                .eq(businessType != null && !businessType.isBlank(), OperateLog::getBusinessType, businessType)
                .ge(startTime != null, OperateLog::getOperateTime, startTime)
                .le(endTime != null, OperateLog::getOperateTime, endTime)
                .orderByDesc(OperateLog::getId);

        return operateLogMapper.selectPage(new Page<>(current, size), wrapper);
    }
}
