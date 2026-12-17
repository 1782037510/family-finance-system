package com.finance.config;

import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.http.Method;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * 预签名下载地址生成器
 * <p>
 * 关键点：SigV4 签名把 host 也算进签名串里，所以**必须用浏览器实际访问的地址**
 * （publicEndpoint）来签名。如果先用容器内地址 rustfs:9000 签名、再字符串替换成
 * 127.0.0.1:9000，服务端一验签就是 SignatureDoesNotMatch（403）。
 * <p>
 * 这里专门用对外地址建一个客户端，只用于签名（不发起任何网络请求），
 * 因此后端容器即使访问不到该地址也不影响功能。
 */
@Component
@RequiredArgsConstructor
public class PresignUrlBuilder {

    private final MinioProperties properties;

    /** S3 默认区域；MinIO / RustFS 均忽略区域取值，但签名串里必须固定 */
    private static final String REGION = "us-east-1";

    private MinioClient publicClient;

    @PostConstruct
    public void init() {
        String endpoint = properties.getPublicEndpoint();
        if (endpoint == null || endpoint.isBlank()) {
            endpoint = properties.getEndpoint();
        }
        this.publicClient = MinioClient.builder()
                .endpoint(endpoint)
                // 显式指定 region：否则 SDK 会先发一次 GetBucketLocation 探测，
                // 而对外地址在后端容器内并不可达，会直接抛 Connection refused
                .region(REGION)
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .build();
    }

    /**
     * 生成带下载文件名的临时地址
     */
    public String build(String bucket, String objectName, String fileName, int expireSeconds) {
        // HTTP 头只能放 ASCII：中文文件名直接拼进 filename="…" 会在部分客户端变成乱码，
        // 按 RFC 5987 同时给 ASCII 兜底名和 filename*=UTF-8'' 编码名
        String raw = (fileName == null || fileName.isBlank()) ? "download" : fileName;
        String ascii = raw.replaceAll("[^\\x20-\\x7e]", "_").replace("\"", "_");
        String encoded = java.net.URLEncoder.encode(raw, java.nio.charset.StandardCharsets.UTF_8)
                .replace("+", "%20");
        String disposition = "attachment; filename=\"" + ascii + "\"; filename*=UTF-8''" + encoded;
        try {
            return publicClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(bucket)
                    .object(objectName)
                    .extraQueryParams(java.util.Map.of("response-content-disposition", disposition))
                    .expiry(expireSeconds, TimeUnit.SECONDS)
                    .build());
        } catch (Exception e) {
            throw new IllegalStateException("生成预签名地址失败: " + e.getMessage(), e);
        }
    }
}
