package com.schoolmanagement.students.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.SchoolScoped;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.UUID;

/** Home address: street/village, region, district, ward. */
@Entity
@Table(schema = "students", name = "student_addresses")
@AttributeOverride(name = "id", column = @Column(name = "address_id"))
@AuditedEntity
@Getter
public class StudentAddress extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private Student student;

    @Column(name = "address")
    private String address;

    @Column(name = "region")
    private String region;

    @Column(name = "district")
    private String district;

    @Column(name = "ward")
    private String ward;

    protected StudentAddress() {
    }

    StudentAddress(Student student, String address, String region, String district, String ward) {
        this.student = student;
        update(address, region, district, ward);
    }

    void update(String newAddress, String newRegion, String newDistrict, String newWard) {
        this.address = Student.blankToNull(newAddress);
        this.region = Student.blankToNull(newRegion);
        this.district = Student.blankToNull(newDistrict);
        this.ward = Student.blankToNull(newWard);
    }

    @Override
    public UUID owningSchoolId() {
        return student.getSchoolId();
    }
}
