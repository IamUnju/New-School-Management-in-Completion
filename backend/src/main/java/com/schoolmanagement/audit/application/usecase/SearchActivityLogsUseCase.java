package com.schoolmanagement.audit.application.usecase;

import com.schoolmanagement.audit.application.dto.response.ActivityLogResponse;
import com.schoolmanagement.audit.application.mapper.ActivityLogMapper;
import com.schoolmanagement.audit.domain.repository.ActivityLogRepository;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

@Service
public class SearchActivityLogsUseCase {

    private final ActivityLogRepository repository;
    private final ActivityLogMapper mapper;

    public SearchActivityLogsUseCase(ActivityLogRepository repository, ActivityLogMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    public record Criteria(String moduleName, String entityType, UUID entityId, UUID userId, String action,
                           OffsetDateTime from, OffsetDateTime to) {
    }

    @Transactional(readOnly = true)
    public PageResponse<ActivityLogResponse> search(Criteria criteria, Pageable pageable) {
        Pageable page = PageRequests.of(pageable, Set.of("createdAt", "action", "moduleName"),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.from(repository.search(TenantContext.requireSchoolId(), blankToNull(criteria.moduleName()),
                blankToNull(criteria.entityType()), criteria.entityId(), criteria.userId(),
                blankToNull(criteria.action()), criteria.from(), criteria.to(), page), mapper::toResponse);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
