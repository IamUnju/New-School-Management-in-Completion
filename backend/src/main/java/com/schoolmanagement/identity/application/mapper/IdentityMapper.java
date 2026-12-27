package com.schoolmanagement.identity.application.mapper;

import com.schoolmanagement.identity.application.dto.response.PermissionResponse;
import com.schoolmanagement.identity.application.dto.response.RoleRef;
import com.schoolmanagement.identity.application.dto.response.RoleResponse;
import com.schoolmanagement.identity.application.dto.response.UserResponse;
import com.schoolmanagement.identity.domain.model.Permission;
import com.schoolmanagement.identity.domain.model.Role;
import com.schoolmanagement.identity.domain.model.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Mapper
public interface IdentityMapper {

    @Mapping(target = "firstName", source = "profile.firstName")
    @Mapping(target = "lastName", source = "profile.lastName")
    UserResponse toResponse(User user);

    @Mapping(target = "permissionCodes", expression = "java(sortedCodes(role))")
    RoleResponse toResponse(Role role);

    @Mapping(target = "moduleName", source = "moduleName")
    PermissionResponse toResponse(Permission permission);

    RoleRef toRef(Role role);

    default List<RoleRef> toRefs(Set<Role> roles) {
        return roles.stream().sorted(Comparator.comparing(Role::getName)).map(this::toRef).toList();
    }

    default List<String> sortedCodes(Role role) {
        return role.permissionCodes().stream().sorted().toList();
    }
}
