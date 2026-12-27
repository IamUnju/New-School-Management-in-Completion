package com.schoolmanagement.shared.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** {@code app.storage.provider} is "local" (development) or "minio" (staging/production). */
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(String provider, Local local, Minio minio) {

    public StorageProperties {
        provider = provider == null || provider.isBlank() ? "local" : provider;
        local = local == null ? new Local("./data/storage") : local;
        minio = minio == null ? new Minio(null, null, null, "school-management") : minio;
    }

    public record Local(String rootDirectory) {
    }

    public record Minio(String endpoint, String accessKey, String secretKey, String bucket) {
    }
}
