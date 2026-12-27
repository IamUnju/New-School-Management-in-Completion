package com.schoolmanagement.core.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** A typed key/value setting of a school. The value is validated against its data type. */
@Entity
@Table(schema = "core", name = "school_settings")
@AttributeOverride(name = "id", column = @Column(name = "setting_id"))
@AuditedEntity
@Getter
public class SchoolSetting extends TenantOwnedEntity {

    private static final Pattern KEY = Pattern.compile("^[a-z][a-z0-9_.]{1,99}$");

    @Column(name = "setting_key", nullable = false, updatable = false)
    private String key;

    @Column(name = "setting_value")
    private String value;

    @Enumerated(EnumType.STRING)
    @Column(name = "data_type", nullable = false)
    private DataType dataType;

    protected SchoolSetting() {
    }

    public SchoolSetting(String key, String value, DataType dataType) {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new BusinessRuleViolationException("SETTING_KEY", "Setting keys are lower-case, e.g. school.default_language.");
        }
        this.key = key;
        change(value, dataType);
    }

    public void change(String newValue, DataType newType) {
        DataType type = newType == null ? DataType.STRING : newType;
        validate(newValue, type);
        this.value = newValue;
        this.dataType = type;
    }

    private void validate(String candidate, DataType type) {
        if (candidate == null) {
            return;
        }
        boolean valid = switch (type) {
            case STRING, JSON -> candidate.length() <= 10_000;
            case NUMBER -> {
                try {
                    new BigDecimal(candidate);
                    yield true;
                } catch (NumberFormatException e) {
                    yield false;
                }
            }
            case BOOLEAN -> candidate.equals("true") || candidate.equals("false");
            case DATE -> {
                try {
                    LocalDate.parse(candidate);
                    yield true;
                } catch (DateTimeParseException e) {
                    yield false;
                }
            }
        };
        if (!valid) {
            throw new BusinessRuleViolationException("SETTING_VALUE", "Invalid " + type + " value for " + key + ".");
        }
    }

    public enum DataType {
        STRING,
        NUMBER,
        BOOLEAN,
        JSON,
        DATE
    }
}
