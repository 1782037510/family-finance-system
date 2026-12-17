package com.finance;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 家庭财务系统启动类
 * <p>
 * 第一步只搭建最小可运行骨架，验证 JDK、Maven、端口、配置是否正常。
 */
@SpringBootApplication
@MapperScan("com.finance.mapper")
@EnableAsync
@EnableScheduling
public class FinanceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FinanceApplication.class, args);
        System.out.println("""

                ==========================================
                  finance-server 启动成功
                  接口文档: http://localhost:8080/doc.html
                  健康检查: http://localhost:8080/api/health
                ==========================================
                """);
    }
}
