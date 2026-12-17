package com.finance;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * 临时工具类：生成初始化数据用的 BCrypt 密码密文。
 * 生成后即可删除，不参与正式业务。
 */
public class PasswordGenTest {

    @Test
    public void generate() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String loginPwd = encoder.encode("123456");
        String secondPwd = encoder.encode("123456");
        System.out.println("LOGIN_PWD_123456=" + loginPwd);
        System.out.println("SECOND_PWD_123456=" + secondPwd);
        System.out.println("VERIFY_LOGIN=" + encoder.matches("123456", loginPwd));
    }
}
