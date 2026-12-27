package com.schoolmanagement.shared.storage;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.errors.ErrorResponseException;
import io.minio.http.Method;

import java.io.InputStream;
import java.time.Duration;
import java.util.Optional;

/** Stores files in a MinIO (S3-compatible) bucket. The bucket is created if missing. */
public class MinioFileStorageAdapter implements FileStoragePort {

    private static final long PART_SIZE = 10L * 1024 * 1024;

    private final MinioClient client;
    private final String bucket;

    public MinioFileStorageAdapter(MinioClient client, String bucket) {
        this.client = client;
        this.bucket = bucket;
    }

    /** Creates the bucket on startup when it does not exist. */
    public void ensureBucket() {
        try {
            if (!client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
                client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }
        } catch (Exception e) {
            throw new StorageException("Cannot initialise MinIO bucket " + bucket, e);
        }
    }

    @Override
    public StoredFile store(FileUpload upload) {
        String key = StorageKeys.newKey(upload);
        try {
            client.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(key)
                    .stream(upload.content(), upload.size() > 0 ? upload.size() : -1, PART_SIZE)
                    .contentType(upload.contentType())
                    .build());
            return new StoredFile(key, upload.originalFilename(), upload.contentType(), upload.size());
        } catch (Exception e) {
            throw new StorageException("Failed to store file", e);
        }
    }

    @Override
    public InputStream load(String key) {
        try {
            return client.getObject(GetObjectArgs.builder().bucket(bucket).object(StorageKeys.requireValid(key)).build());
        } catch (Exception e) {
            throw new StorageException("Failed to read file", e);
        }
    }

    @Override
    public boolean exists(String key) {
        try {
            client.statObject(StatObjectArgs.builder().bucket(bucket).object(StorageKeys.requireValid(key)).build());
            return true;
        } catch (ErrorResponseException e) {
            if ("NoSuchKey".equals(e.errorResponse().code())) {
                return false;
            }
            throw new StorageException("Failed to check file", e);
        } catch (Exception e) {
            throw new StorageException("Failed to check file", e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(StorageKeys.requireValid(key)).build());
        } catch (Exception e) {
            throw new StorageException("Failed to delete file", e);
        }
    }

    @Override
    public Optional<String> temporaryUrl(String key, Duration validity) {
        try {
            return Optional.of(client.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(bucket)
                    .object(StorageKeys.requireValid(key))
                    .expiry((int) Math.min(validity.toSeconds(), Duration.ofDays(7).toSeconds()))
                    .build()));
        } catch (Exception e) {
            throw new StorageException("Failed to create download URL", e);
        }
    }
}
