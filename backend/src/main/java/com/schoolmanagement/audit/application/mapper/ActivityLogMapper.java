package com.schoolmanagement.audit.application.mapper;

import com.schoolmanagement.audit.application.dto.response.ActivityLogResponse;
import com.schoolmanagement.audit.domain.model.ActivityLog;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface ActivityLogMapper {

    @Mapping(target = "oldValues", source = "change.oldValues")
    @Mapping(target = "newValues", source = "change.newValues")
    ActivityLogResponse toResponse(ActivityLog log);
}
