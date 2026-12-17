package com.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.finance.entity.Permission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PermissionMapper extends BaseMapper<Permission> {

    /**
     * 查询某角色拥有的全部权限标识（功能权限校验用）
     */
    @Select("""
            SELECT p.perm_key
            FROM t_permission p
            JOIN t_role_permission rp ON p.id = rp.perm_id
            WHERE rp.role_id = #{roleId}
            """)
    List<String> selectPermKeysByRoleId(@Param("roleId") Long roleId);

    /**
     * 查询某角色拥有的菜单（type = 1），按 parent_id、sort 排序，供前端动态菜单使用
     */
    @Select("""
            SELECT p.*
            FROM t_permission p
            JOIN t_role_permission rp ON p.id = rp.perm_id
            WHERE rp.role_id = #{roleId} AND p.type = 1
            ORDER BY p.parent_id ASC, p.sort ASC
            """)
    List<Permission> selectMenusByRoleId(@Param("roleId") Long roleId);
}
