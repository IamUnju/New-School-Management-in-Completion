package com.schoolmanagement.core.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.Locale;

/** A physical room. The room type matters for timetabling practicals (Phase 3). */
@Entity
@Table(schema = "core", name = "classrooms")
@AttributeOverride(name = "id", column = @Column(name = "classroom_id"))
@AuditedEntity
@Getter
public class Classroom extends TenantOwnedEntity {

    @Column(name = "room_name", nullable = false)
    private String name;

    @Column(name = "room_code", nullable = false)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "room_type", nullable = false)
    private RoomType roomType;

    @Column(name = "capacity")
    private Short capacity;

    protected Classroom() {
    }

    public Classroom(String name, String code, RoomType roomType, Integer capacity) {
        update(name, code, roomType, capacity);
    }

    public void update(String newName, String newCode, RoomType newType, Integer newCapacity) {
        if (newName == null || newName.isBlank() || newCode == null || newCode.isBlank()) {
            throw new IllegalArgumentException("Room name and code are required");
        }
        if (newCapacity != null && (newCapacity < 1 || newCapacity > 2000)) {
            throw new IllegalArgumentException("Capacity must be between 1 and 2000");
        }
        this.name = newName.trim();
        this.code = newCode.trim().toUpperCase(Locale.ROOT);
        this.roomType = newType == null ? RoomType.CLASSROOM : newType;
        this.capacity = newCapacity == null ? null : newCapacity.shortValue();
    }

    public Integer getCapacity() {
        return capacity == null ? null : capacity.intValue();
    }

    public enum RoomType {
        CLASSROOM,
        LAB,
        COMPUTER_LAB,
        HALL,
        LIBRARY,
        WORKSHOP,
        OTHER
    }
}
