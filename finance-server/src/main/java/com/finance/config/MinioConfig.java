package com.finance.config;

import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 对象存储客户端配置（S3 协议，兼容 MinIO / RustFS）
 * <p>
 * 这里只负责产出 {@link MinioClient} 单例，不做任何网络调用。
 * 桶的初始化放在 {@link ObjectStorageInitializer} 中执行，避免在本配置类的
 * {@code @PostConstruct} 里回调自己的 {@code @Bean} 方法造成循环依赖，
 * 也避免把单例客户端提前关闭。
 */
@Configuration
@RequiredArgsConstructor
public class MinioConfig {

    private final MinioProperties properties;

    @Bean
    public MinioClient minioClient() {
        return MinioClient.builder()
                .endpoint(properties.getEndpoint())
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .build();
    }
}
