package com.schoolmanagement.shared.security;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;

/** Authentication carrying an {@link AuthenticatedUser} principal and its permission authorities. */
public class UserAuthenticationToken extends AbstractAuthenticationToken {

    private final AuthenticatedUser user;
    private final transient Jwt jwt;

    public UserAuthenticationToken(AuthenticatedUser user, Jwt jwt, Collection<? extends GrantedAuthority> authorities) {
        super(authorities);
        this.user = user;
        this.jwt = jwt;
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        return jwt;
    }

    @Override
    public AuthenticatedUser getPrincipal() {
        return user;
    }

    @Override
    public String getName() {
        return user.username();
    }
}
