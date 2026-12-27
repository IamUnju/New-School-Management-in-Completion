package com.schoolmanagement.audit.application.port;

import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;
import java.util.UUID;

/** Who / where of the current action: acting user, current school and client IP. */
public final class AuditContext {

    private AuditContext() {
    }

    public static UUID currentUserId() {
        return CurrentUser.findUserId().orElse(null);
    }

    public static UUID currentSchoolId() {
        return TenantContext.currentSchoolId().orElse(null);
    }

    /** Client IP; nginx sets X-Forwarded-For and Spring's forward-headers strategy applies it to remoteAddr. */
    public static String clientIp() {
        return Optional.ofNullable(RequestContextHolder.getRequestAttributes())
                .filter(ServletRequestAttributes.class::isInstance)
                .map(attributes -> ((ServletRequestAttributes) attributes).getRequest())
                .map(HttpServletRequest::getRemoteAddr)
                .map(ip -> ip.length() > 45 ? ip.substring(0, 45) : ip)
                .orElse(null);
    }
}
