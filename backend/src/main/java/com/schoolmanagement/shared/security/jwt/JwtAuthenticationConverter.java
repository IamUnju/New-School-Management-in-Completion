package com.schoolmanagement.shared.security.jwt;

import com.schoolmanagement.shared.security.AuthenticatedUser;
import com.schoolmanagement.shared.security.UserAuthenticationToken;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Converts a validated JWT into a {@link UserAuthenticationToken}. Each permission code becomes a
 * GrantedAuthority so endpoints use {@code @PreAuthorize("hasAuthority('FINANCE_PAYMENT_REVERSE')")}.
 */
@Component
public class JwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Set<String> permissions = stringSet(jwt.getClaimAsStringList(JwtClaims.PERMISSIONS));
        Set<String> roles = stringSet(jwt.getClaimAsStringList(JwtClaims.ROLES));
        String schoolClaim = jwt.getClaimAsString(JwtClaims.SCHOOL_ID);
        Boolean superAdmin = jwt.getClaimAsBoolean(JwtClaims.SUPER_ADMINISTRATOR);

        AuthenticatedUser user = new AuthenticatedUser(
                UUID.fromString(jwt.getClaimAsString(JwtClaims.USER_ID)),
                jwt.getSubject(),
                schoolClaim == null ? null : UUID.fromString(schoolClaim),
                roles,
                permissions,
                Boolean.TRUE.equals(superAdmin));

        Collection<GrantedAuthority> authorities = new HashSet<>();
        permissions.forEach(code -> authorities.add(new SimpleGrantedAuthority(code)));
        return new UserAuthenticationToken(user, jwt, authorities);
    }

    private static Set<String> stringSet(List<String> values) {
        return values == null ? Set.of() : Set.copyOf(values);
    }
}
