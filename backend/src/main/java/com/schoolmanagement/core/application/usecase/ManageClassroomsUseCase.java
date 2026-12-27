package com.schoolmanagement.core.application.usecase;

import com.schoolmanagement.core.application.dto.request.ClassroomRequest;
import com.schoolmanagement.core.application.dto.response.ClassroomResponse;
import com.schoolmanagement.core.application.mapper.CoreMapper;
import com.schoolmanagement.core.domain.model.Classroom;
import com.schoolmanagement.core.domain.repository.ClassroomRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ManageClassroomsUseCase {

    private final ClassroomRepository classrooms;
    private final CoreMapper mapper;

    public ManageClassroomsUseCase(ClassroomRepository classrooms, CoreMapper mapper) {
        this.classrooms = classrooms;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<ClassroomResponse> list() {
        return classrooms.findAllByOrderByCodeAsc().stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public ClassroomResponse create(ClassroomRequest request) {
        Classroom room = new Classroom(request.name(), request.code(), request.roomType(), request.capacity());
        if (classrooms.existsByCode(room.getCode())) {
            throw new BusinessRuleViolationException("ROOM_EXISTS", "A room with code " + room.getCode() + " exists.");
        }
        return mapper.toResponse(classrooms.save(room));
    }

    @Transactional
    public ClassroomResponse update(UUID roomId, ClassroomRequest request) {
        Classroom room = classrooms.findById(roomId).orElseThrow(() -> new ResourceNotFoundException("Classroom", roomId));
        room.update(request.name(), request.code(), request.roomType(), request.capacity());
        if (classrooms.existsByCodeAndIdNot(room.getCode(), roomId)) {
            throw new BusinessRuleViolationException("ROOM_EXISTS", "A room with code " + room.getCode() + " exists.");
        }
        return mapper.toResponse(room);
    }

    @Transactional
    public void delete(UUID roomId) {
        Classroom room = classrooms.findById(roomId).orElseThrow(() -> new ResourceNotFoundException("Classroom", roomId));
        classrooms.delete(room);
        classrooms.flush();
    }
}
