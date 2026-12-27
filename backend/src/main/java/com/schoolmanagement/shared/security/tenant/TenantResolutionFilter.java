package com.schoolmanagement.shared.security.tenant;

import com.schoolmanagement.shared.security.AuthenticatedUser;
import com.schoolmanagement.shared.security.CurrentUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

/**
 * Sets {@link TenantContext} for the request from the authenticated user's school.
 * Only a Super Administrator may switch school with the {@value #SCHOOL_HEADER} header;
 * for everyone else the header must be absent or equal to their own school.
 * Registered in the security filter chain after bearer-token authentication.
 */
public class TenantResolutionFilter extends OncePerRequestFilter {

    public static final String SCHOOL_HEADER = "X-School-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            Optional<AuthenticatedUser> user = CurrentUser.find();
            String requested = request.getHeader(SCHOOL_HEADER);
            if (user.isPresent()) {
                UUID requestedSchool;
                try {
                    requestedSchool = requested == null || requested.isBlank() ? null : UUID.fromString(requested.trim());
                } catch (IllegalArgumentException e) {
                    reject(response, HttpStatus.BAD_REQUEST, "Invalid " + SCHOOL_HEADER + " header");
                    return;
                }
                AuthenticatedUser current = user.get();
                if (current.superAdministrator()) {
                    TenantContext.setSchoolId(requestedSchool != null ? requestedSchool : current.schoolId());
                } else {
                    if (requestedSchool != null && !requestedSchool.equals(current.schoolId())) {
                        reject(response, HttpStatus.FORBIDDEN, "You cannot access another school's data");
                        return;
                    }
                    TenantContext.setSchoolId(current.schoolId());
                }
            }
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private static void reject(HttpServletResponse response, HttpStatus status, String detail) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"" + status.getReasonPhrase()
                + "\",\"status\":" + status.value() + ",\"detail\":\"" + detail + "\"}");
    }
}
