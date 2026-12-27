package com.schoolmanagement.examinations.application.usecase;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.shared.storage.FileStoragePort;
import com.schoolmanagement.shared.storage.FileUpload;
import com.schoolmanagement.shared.storage.StorageCategory;
import com.schoolmanagement.shared.storage.StorageKeys;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.InputStream;
import java.util.Locale;
import java.util.Map;

/** Assignment attachments and submissions: type and size checks, storage, clean-up on rollback. */
@Component
public class ExamFiles {

    public static final long MAX_BYTES = 10L * 1024 * 1024;

    private static final Map<String, String> TYPES = Map.of(
            "pdf", "application/pdf",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png",
            "txt", "text/plain",
            "doc", "application/msword",
            "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation");

    /** A file received from the web layer. */
    public record IncomingFile(String filename, String contentType, long size, InputStream content) {
    }

    /** A stored file streamed back. */
    public record FileDownload(String filename, String contentType, InputStream content) {
    }

    private final FileStoragePort storage;

    public ExamFiles(FileStoragePort storage) {
        this.storage = storage;
    }

    /** Stores the file and returns its key; the file is removed again if the transaction rolls back. */
    public String store(StorageCategory category, IncomingFile file) {
        if (file == null || file.size() <= 0) {
            throw new BusinessRuleViolationException("FILE_EMPTY", "Choose a file to upload.");
        }
        if (file.size() > MAX_BYTES) {
            throw new BusinessRuleViolationException("FILE_TOO_LARGE", "The file is larger than 10 MB.");
        }
        String type = typeOf(file.filename());
        if ("application/octet-stream".equals(type)) {
            throw new BusinessRuleViolationException("FILE_TYPE",
                    "Upload a PDF, picture, Word, Excel, PowerPoint or text file.");
        }
        String key = storage.store(new FileUpload(TenantContext.requireSchoolId(), category, file.filename(), type,
                file.size(), com.schoolmanagement.shared.storage.FileSignatures.verify(type, file.content()))).key();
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

    public FileDownload open(String key, String filename) {
        StorageKeys.requireValid(key);
        String name = filename == null || filename.isBlank() ? key.substring(key.lastIndexOf('/') + 1) : filename;
        return new FileDownload(name, typeOf(name), storage.load(key));
    }

    /** Deletes the stored file once the transaction commits. */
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

    static String typeOf(String filename) {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "application/octet-stream" : TYPES.getOrDefault(name.substring(dot + 1), "application/octet-stream");
    }
}
