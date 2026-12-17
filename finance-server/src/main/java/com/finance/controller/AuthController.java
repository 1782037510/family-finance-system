package com.finance.controller;

import com.finance.common.result.R;
import com.finance.dto.LoginDTO;
import com.finance.service.UserService;
import com.finance.vo.UserInfoVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：登录、当前用户、退出
 */
@Tag(name = "认证管理")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    @Operation(summary = "登录")
    @PostMapping("/login")
    public R<UserInfoVO> login(@Valid @RequestBody LoginDTO dto) {
        return R.ok("登录成功", userService.login(dto));
    }

    @Operation(summary = "获取当前登录用户信息（含菜单与权限）")
    @GetMapping("/me")
    public R<UserInfoVO> me() {
        return R.ok(userService.currentUser());
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public R<Void> logout() {
        userService.logout();
        return R.ok();
    }
}
