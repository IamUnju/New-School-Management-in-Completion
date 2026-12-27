package com.schoolmanagement.shared.domain;

import java.util.UUID;

/** Thrown when an entity does not exist or is not visible to the current school. Mapped to HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, UUID id) {
        super(resource + " not found: " + id);
    }

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
