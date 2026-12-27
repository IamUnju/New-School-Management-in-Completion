package com.schoolmanagement.shared.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalFileStorageAdapterTest {

    @TempDir
    Path root;

    @Test
    void storesLoadsAndDeletes() throws Exception {
        LocalFileStorageAdapter storage = new LocalFileStorageAdapter(root);
        byte[] bytes = "hello school".getBytes(StandardCharsets.UTF_8);

        StoredFile stored = storage.store(new FileUpload(UUID.randomUUID(), StorageCategory.STUDENT_DOCUMENTS,
                "Birth Certificate.pdf", "application/pdf", bytes.length, new ByteArrayInputStream(bytes)));

        assertThat(stored.size()).isEqualTo(bytes.length);
        assertThat(storage.exists(stored.key())).isTrue();
        try (InputStream in = storage.load(stored.key())) {
            assertThat(in.readAllBytes()).isEqualTo(bytes);
        }
        assertThat(storage.temporaryUrl(stored.key(), Duration.ofMinutes(5))).isEmpty();

        storage.delete(stored.key());
        assertThat(storage.exists(stored.key())).isFalse();
    }

    @Test
    void refusesPathTraversal() {
        LocalFileStorageAdapter storage = new LocalFileStorageAdapter(root);
        assertThatThrownBy(() -> storage.load("../../etc/passwd")).isInstanceOf(IllegalArgumentException.class);
    }
}
