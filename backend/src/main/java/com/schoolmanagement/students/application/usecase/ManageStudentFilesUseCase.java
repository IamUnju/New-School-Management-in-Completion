package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.storage.FileStoragePort;
import com.schoolmanagement.shared.storage.FileUpload;
import com.schoolmanagement.shared.storage.StorageCategory;
import com.schoolmanagement.shared.storage.StorageKeys;
import com.schoolmanagement.students.application.dto.response.DocumentResponse;
import com.schoolmanagement.students.application.mapper.StudentsMapper;
import com.schoolmanagement.students.domain.model.DocumentType;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.model.StudentDocument;
import com.schoolmanagement.students.domain.repository.StudentDocumentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Student photo and documents (birth certificate, previous results, transfer letter ...). */
@Service
public class ManageStudentFilesUseCase {

    static final long MAX_PHOTO_BYTES = 5L * 1024 * 1024;
    static final long MAX_DOCUMENT_BYTES = 10L * 1024 * 1024;
    private static final Set<String> PHOTO_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final Set<String> DOCUMENT_TYPES = Set.of("application/pdf", "image/jpeg", "image/png", "image/webp");
    private static final Map<String, String> BY_EXTENSION = Map.of(
            "pdf", "application/pdf", "jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png", "webp", "image/webp");

    private final StudentAccess access;
    private final StudentDocumentRepository documents;
    private final FileStoragePort storage;
    private final StudentsMapper mapper;

    public ManageStudentFilesUseCase(StudentAccess access, StudentDocumentRepository documents, FileStoragePort storage,
                                     StudentsMapper mapper) {
        this.access = access;
        this.documents = documents;
        this.storage = storage;
        this.mapper = mapper;
    }

    /** An uploaded file as received from the web layer. */
    public record IncomingFile(String filename, String contentType, long size, InputStream content) {
    }

    /** A stored file to stream back. */
    public record FileDownload(String filename, String contentType, InputStream content) {
    }

    @Transactional
    public void uploadPhoto(UUID studentId, IncomingFile file) {
        Student student = access.require(studentId);
        String type = checkType(file, PHOTO_TYPES, MAX_PHOTO_BYTES, "photo");
        String previous = student.getProfilePhoto();
        String key = storage.store(new FileUpload(access.schoolId(), StorageCategory.STUDENT_PHOTOS, file.filename(), type,
                file.size(), com.schoolmanagement.shared.storage.FileSignatures.verify(type, file.content()))).key();
        student.changePhoto(key);
        deleteAfterCommit(previous);
        deleteOnRollback(key);
    }

    @Transactional
    public void deletePhoto(UUID studentId) {
        Student student = access.require(studentId);
        String previous = student.getProfilePhoto();
        student.changePhoto(null);
        deleteAfterCommit(previous);
    }

    @Transactional(readOnly = true)
    public FileDownload photo(UUID studentId) {
        Student student = access.require(studentId);
        if (student.getProfilePhoto() == null) {
            throw new ResourceNotFoundException("The student has no photo.");
        }
        return open(student.getProfilePhoto());
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> documents(UUID studentId) {
        access.require(studentId);
        return documents.findForStudent(access.schoolId(), studentId).stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public DocumentResponse uploadDocument(UUID studentId, DocumentType type, IncomingFile file) {
        Student student = access.require(studentId);
        String contentType = checkType(file, DOCUMENT_TYPES, MAX_DOCUMENT_BYTES, "document");
        String key = storage.store(new FileUpload(access.schoolId(), StorageCategory.STUDENT_DOCUMENTS, file.filename(),
                contentType, file.size(), com.schoolmanagement.shared.storage.FileSignatures.verify(contentType, file.content()))).key();
        deleteOnRollback(key);
        return mapper.toResponse(documents.save(new StudentDocument(student, type, key)));
    }

    @Transactional(readOnly = true)
    public FileDownload document(UUID studentId, UUID documentId) {
        access.require(studentId);
        StudentDocument document = documents.findOne(access.schoolId(), studentId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document", documentId));
        return open(document.getStorageKey());
    }

    @Transactional
    public void deleteDocument(UUID studentId, UUID documentId) {
        access.require(studentId);
        StudentDocument document = documents.findOne(access.schoolId(), studentId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document", documentId));
        documents.delete(document);
        deleteAfterCommit(document.getStorageKey());
    }

    private FileDownload open(String key) {
        StorageKeys.requireValid(key);
        String name = key.substring(key.lastIndexOf('/') + 1);
        String filename = name.length() > 37 ? name.substring(37) : name;
        return new FileDownload(filename, typeOf(filename), storage.load(key));
    }

    private static String checkType(IncomingFile file, Set<String> allowed, long maxBytes, String what) {
        if (file == null || file.size() <= 0) {
            throw new BusinessRuleViolationException("FILE_EMPTY", "Choose a " + what + " file to upload.");
        }
        if (file.size() > maxBytes) {
            throw new BusinessRuleViolationException("FILE_TOO_LARGE",
                    "The " + what + " is larger than " + (maxBytes / (1024 * 1024)) + " MB.");
        }
        String declared = file.contentType() == null ? "" : file.contentType().toLowerCase(Locale.ROOT);
        String type = allowed.contains(declared) ? declared : typeOf(file.filename());
        if (!allowed.contains(type)) {
            throw new BusinessRuleViolationException("FILE_TYPE", "This file type is not allowed for a " + what + ".");
        }
        return type;
    }

    static String typeOf(String filename) {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "application/octet-stream" : BY_EXTENSION.getOrDefault(name.substring(dot + 1), "application/octet-stream");
    }

    private void deleteAfterCommit(String key) {
        if (key == null) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                storage.delete(key);
            }
        });
    }

    private void deleteOnRollback(String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    storage.delete(key);
                }
            }
        });
    }
}
