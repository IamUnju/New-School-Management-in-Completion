package com.schoolmanagement.identity.application.usecase;

import com.schoolmanagement.identity.application.UserLookup;
import com.schoolmanagement.identity.application.dto.response.UserResponse;
import com.schoolmanagement.identity.application.mapper.IdentityMapper;
import com.schoolmanagement.identity.domain.repository.UserRepository;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class SearchUsersUseCase {

    private final UserRepository users;
    private final UserLookup lookup;
    private final IdentityMapper mapper;

    public SearchUsersUseCase(UserRepository users, UserLookup lookup, IdentityMapper mapper) {
        this.users = users;
        this.lookup = lookup;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(String query, Boolean active, UUID roleId, Pageable pageable) {
        String pattern = query == null || query.isBlank() ? null : "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
        Pageable page = PageRequests.of(pageable, Set.of("username", "createdAt", "lastLoginAt"), Sort.by("username"));
        return PageResponse.from(users.search(TenantContext.requireSchoolId(), pattern, active, roleId, page),
                mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public UserResponse get(UUID userId) {
        return mapper.toResponse(lookup.userInCurrentSchool(userId));
    }
}
