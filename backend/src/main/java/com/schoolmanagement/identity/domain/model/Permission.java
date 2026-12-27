package com.schoolmanagement.identity.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

/** Global permission catalogue row (seeded by migrations, read-only for the application). */
@Entity
@Immutable
@Table(schema = "identity", name = "permissions")
@AttributeOverride(name = "id", column = @Column(name = "permission_id"))
@Getter
public class Permission extends BaseEntity {

    @Column(name = "permission_code", nullable = false, unique = true)
    private String code;

    @Column(name = "module_name", nullable = false)
    private String moduleName;

    @Column(name = "description")
    private String description;

    protected Permission() {
    }
}
