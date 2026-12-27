package com.schoolmanagement.core.application.dto.request;

import com.schoolmanagement.core.domain.model.SchoolSetting;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SettingRequest(@NotBlank @Size(max = 100) String key,
                             @Size(max = 10000) String value,
                             SchoolSetting.DataType dataType) {
}
