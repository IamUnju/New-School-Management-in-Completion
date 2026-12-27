package com.schoolmanagement.shared.storage;

import java.io.InputStream;
import java.time.Duration;
import java.util.Optional;

/**
 * Port for binary file storage (student photos, documents, assignment submissions, report cards,
 * receipts, payslips). Adapters: {@link LocalFileStorageAdapter} (development) and
 * {@link MinioFileStorageAdapter} (S3-compatible, production).
 * Callers store the returned {@link StoredFile#key()} in the database, never a full URL.
 */
public interface FileStoragePort {

    StoredFile store(FileUpload upload);

    /** Opens the stored object. The caller must close the stream. */
    InputStream load(String key);

    boolean exists(String key);

    void delete(String key);

    /** Time-limited direct download URL, when the adapter supports it (MinIO). */
    Optional<String> temporaryUrl(String key, Duration validity);
}
