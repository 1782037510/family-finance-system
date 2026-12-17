package com.finance.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * MinIO 连接配置
 * <p>
 * endpoint 与 publicEndpoint 分开的原因：
 * 容器里后端访问 MinIO 用 http://minio:9000（内部服务名），
 * 但浏览器拿预签名地址下载时，minio 这个域名在宿主机上解析不了，
 * 必须换成 http://127.0.0.1:9000。两者混用会导致"上传成功、点下载打不开"。
 */
@Data
@Component
@ConfigurationProperties(prefix = "minio")
public class MinioProperties {

    /** 后端访问地址，如 http://minio:9000 */
    private String endpoint = "http://127.0.0.1:9000";

    /** 浏览器可访问的地址，用于重写预签名 URL */
    private String publicEndpoint = "http://127.0.0.1:9000";

    private String accessKey = "minioadmin";

    private String secretKey = "minioadmin";

    /** 私有桶名 */
    private String bucket = "finance-attachment";

    /** 预签名有效期（秒），默认 10 分钟 */
    private int presignExpireSeconds = 600;
}
