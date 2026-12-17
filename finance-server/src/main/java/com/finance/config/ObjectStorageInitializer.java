package com.finance.config;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 应用启动后初始化私有桶。
 * <p>
 * 失败**不能**让应用起不来：对象存储属于辅助能力，挂了只影响"传票据"，
 * 不能连带整个记账系统不可用，所以这里只记 warn，等真正上传时再报错。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ObjectStorageInitializer implements ApplicationRunner {

    private final MinioClient minioClient;
    private final MinioProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        try {
            String bucket = properties.getBucket();
            boolean exists = minioClient.bucketExists(
                    BucketExistsArgs.builder().bucket(bucket).build());
            if (!exists) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                log.info("对象存储私有桶已创建: {}", bucket);
            } else {
                log.info("对象存储私有桶已存在: {}", bucket);
            }
        } catch (Exception e) {
            log.warn("对象存储初始化失败，票据上传功能暂不可用: {}", e.getMessage());
        }
    }
}
