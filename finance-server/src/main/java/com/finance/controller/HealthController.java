package com.finance.controller;

import com.finance.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查接口
 * <p>
 * 第一步只验证工程能否启动、能否访问接口、统一返回体是否生效。
 */
@Tag(name = "系统健康检查")
@RestController
@RequestMapping("/api/health")
public class HealthController {

    @Operation(summary = "服务健康检查")
    @GetMapping
    public R<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("app", "finance-server");
        data.put("time", LocalDateTime.now().toString());
        return R.ok("服务运行正常", data);
    }
}
