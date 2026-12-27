package com.schoolmanagement.shared.storage;

import java.io.InputStream;
import java.util.Objects;
import java.util.UUID;

/**
 * A file to store.
 *
 * @param schoolId         owning school (first segment of the key)
 * @param category         logical folder, e.g. "student-photos", "receipts"
 * @param originalFilename user-supplied name (sanitised before use)
 * @param contentType      MIME type
 * @param size             size in bytes
 * @param content          the bytes (not closed by the adapter)
 */
public record FileUpload(UUID schoolId, StorageCategory category, String originalFilename, String contentType,
                         long size, InputStream content) {

    public FileUpload {
        Objects.requireNonNull(schoolId, "schoolId");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(content, "content");
        if (size < 0) {
            throw new IllegalArgumentException("size must be >= 0");
        }
        contentType = contentType == null || contentType.isBlank() ? "application/octet-stream" : contentType;
    }
}
