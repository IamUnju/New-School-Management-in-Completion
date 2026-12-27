package com.schoolmanagement.shared.storage;

/** Result of storing a file: the key to persist plus metadata. */
public record StoredFile(String key, String originalFilename, String contentType, long size) {
}
