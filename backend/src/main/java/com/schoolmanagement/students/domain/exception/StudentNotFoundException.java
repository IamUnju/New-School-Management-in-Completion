package com.schoolmanagement.students.domain.exception;

import com.schoolmanagement.shared.domain.ResourceNotFoundException;

import java.util.UUID;

public class StudentNotFoundException extends ResourceNotFoundException {

    public StudentNotFoundException(UUID studentId) {
        super("Student", studentId);
    }
}
