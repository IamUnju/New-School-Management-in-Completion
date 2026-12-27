package com.schoolmanagement.shared.storage;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.InputStream;
import java.util.Locale;
import java.util.Map;

/**
 * Document uploads for any module: type check by extension (PDF, pictures, office files), a 10 MB limit, storage in the
 * current school's folder, removal when the transaction rolls back, and deletion after commit.
 */
@Component
public class UploadedFiles {

    public static final long MAX_BYTES = 10L * 1024 * 1024;

    private static final Map<String, String> TYPES = Map.of(
            "pdf", "application/pdf",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png",
            "txt", "text/plain",
            "doc", "application/msword",
            "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    public record Incoming(String filename, long size, InputStream content) {
    }

    public record Download(String filename, String contentType, InputStream content) {
    }

    private final FileStoragePort storage;

    public UploadedFiles(FileStoragePort storage) {
        this.storage = storage;
    }

    public String store(StorageCategory category, Incoming file) {
        if (file == null || file.size() <= 0) {
            throw new BusinessRuleViolationException("FILE_EMPTY", "Choose a file to upload.");
        }
        if (file.size() > MAX_BYTES) {
            throw new BusinessRuleViolationException("FILE_TOO_LARGE", "The file is larger than 10 MB.");
        }
        String type = typeOf(file.filename());
        if ("application/octet-stream".equals(type)) {
            throw new BusinessRuleViolationException("FILE_TYPE", "Upload a PDF, picture, Word, Excel or text file.");
        }
        String key = storage.store(new FileUpload(TenantContext.requireSchoolId(), category, file.filename(), type,
                file.size(), FileSignatures.verify(type, file.content()))).key();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        storage.delete(key);
                    }
                }
            });
        }
        return key;
    }

    public Download open(String key, String filename) {
        StorageKeys.requireValid(key);
        String name = filename == null || filename.isBlank() ? key.substring(key.lastIndexOf('/') + 1) : filename;
        return new Download(name, typeOf(name), storage.load(key));
    }

    public void deleteAfterCommit(String key) {
        if (key == null) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            storage.delete(key);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                storage.delete(key);
            }
        });
    }

    public static String cleanName(String filename) {
        String name = filename == null ? "file" : filename.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).trim();
        return name.isEmpty() ? "file" : name.length() > 200 ? name.substring(name.length() - 200) : name;
    }

    public static String typeOf(String filename) {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "application/octet-stream" : TYPES.getOrDefault(name.substring(dot + 1), "application/octet-stream");
    }
}
