package com.schoolmanagement.shared.storage;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StorageKeysTest {

    @Test
    void sanitizesFilenames() {
        assertThat(StorageKeys.sanitize("../../etc/passwd")).isEqualTo("passwd");
        assertThat(StorageKeys.sanitize("C:\\Users\\Report Card (Final).PDF")).isEqualTo("report-card-final-.pdf");
        assertThat(StorageKeys.sanitize("Ripoti ya Mwanafunzi é.pdf")).isEqualTo("ripoti-ya-mwanafunzi-e.pdf");
        assertThat(StorageKeys.sanitize("   ")).isEqualTo("file");
        assertThat(StorageKeys.sanitize(".hidden")).isEqualTo("hidden");
    }

    @Test
    void buildsKeysUnderSchoolAndCategory() {
        UUID school = UUID.randomUUID();
        String key = StorageKeys.newKey(new FileUpload(school, StorageCategory.RECEIPTS, "r.pdf", "application/pdf", 1,
                new ByteArrayInputStream(new byte[]{1})));
        assertThat(key).startsWith(school + "/receipts/").endsWith("-r.pdf");
        assertThat(StorageKeys.requireValid(key)).isEqualTo(key);
    }

    @Test
    void rejectsTraversalAndForeignKeys() {
        assertThatThrownBy(() -> StorageKeys.requireValid("../secret")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> StorageKeys.requireValid("/etc/passwd")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> StorageKeys.requireValid(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
