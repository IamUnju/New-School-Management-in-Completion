package com.schoolmanagement.shared.storage;

import com.schoolmanagement.shared.domain.UuidV7;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Builds and validates object keys: {@code {schoolId}/{folder}/{uuidv7}-{safe-name}}. */
public final class StorageKeys {

    private static final Pattern UNSAFE = Pattern.compile("[^a-z0-9._-]+");
    private static final Pattern VALID_KEY = Pattern.compile("^[0-9a-f-]{36}/[a-z-]+/[0-9a-f-]{36}-[a-z0-9._-]{1,120}$");
    private static final int MAX_NAME_LENGTH = 120;

    private StorageKeys() {
    }

    public static String newKey(FileUpload upload) {
        return upload.schoolId() + "/" + upload.category().folder() + "/" + UuidV7.generate() + "-"
                + sanitize(upload.originalFilename());
    }

    public static String sanitize(String filename) {
        String name = filename == null || filename.isBlank() ? "file" : filename;
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        name = slash >= 0 ? name.substring(slash + 1) : name;
        name = Normalizer.normalize(name, Normalizer.Form.NFKD).replaceAll("\\p{M}", "");
        name = UNSAFE.matcher(name.toLowerCase(Locale.ROOT)).replaceAll("-");
        name = name.replaceAll("^[.-]+", "");
        if (name.isBlank()) {
            name = "file";
        }
        return name.length() > MAX_NAME_LENGTH ? name.substring(name.length() - MAX_NAME_LENGTH) : name;
    }

    /** Rejects anything that is not a key produced by {@link #newKey} (blocks path traversal). */
    public static String requireValid(String key) {
        if (key == null || !VALID_KEY.matcher(key).matches() || key.contains("..")) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return key;
    }
}
