package com.finance.service;

import com.finance.dto.LoginDTO;
import com.finance.vo.UserInfoVO;

/**
 * 用户服务
 */
public interface UserService {

    /**
     * 登录：校验账号密码、处理失败锁定，成功后签发 token 并返回用户信息
     */
    UserInfoVO login(LoginDTO dto);

    /**
     * 获取当前登录用户信息（含菜单与权限）
     */
    UserInfoVO currentUser();

    /**
     * 退出登录
     */
    void logout();
}
