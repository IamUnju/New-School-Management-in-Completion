package com.schoolmanagement.shared.storage;

import io.minio.MinioClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;

/** Selects the FileStoragePort adapter from {@code app.storage.provider}. */
@Configuration(proxyBeanMethods = false)
public class StorageConfig {

    @Bean
    @ConditionalOnProperty(prefix = "app.storage", name = "provider", havingValue = "local", matchIfMissing = true)
    FileStoragePort localFileStorage(StorageProperties properties) {
        return new LocalFileStorageAdapter(Path.of(properties.local().rootDirectory()));
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.storage", name = "provider", havingValue = "minio")
    MinioClient minioClient(StorageProperties properties) {
        StorageProperties.Minio minio = properties.minio();
        return MinioClient.builder()
                .endpoint(minio.endpoint())
                .credentials(minio.accessKey(), minio.secretKey())
                .build();
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.storage", name = "provider", havingValue = "minio")
    FileStoragePort minioFileStorage(MinioClient minioClient, StorageProperties properties) {
        MinioFileStorageAdapter adapter = new MinioFileStorageAdapter(minioClient, properties.minio().bucket());
        adapter.ensureBucket();
        return adapter;
    }
}
