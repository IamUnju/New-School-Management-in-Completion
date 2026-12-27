package com.schoolmanagement.identity.infrastructure.bootstrap;

import com.schoolmanagement.identity.application.IdentityProperties;
import com.schoolmanagement.identity.domain.model.Role;
import com.schoolmanagement.identity.domain.model.User;
import com.schoolmanagement.identity.domain.repository.RoleRepository;
import com.schoolmanagement.identity.domain.repository.UserRepository;
import com.schoolmanagement.identity.domain.service.PasswordPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Creates the first Super Administrator when none exists and BOOTSTRAP_SUPERADMIN_PASSWORD is set.
 * Does nothing once a Super Administrator exists, so the variable can be removed after first start.
 */
@Component
class SuperAdministratorBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdministratorBootstrap.class);

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final IdentityProperties.Bootstrap settings;
    private final Clock clock;

    SuperAdministratorBootstrap(UserRepository users, RoleRepository roles, PasswordEncoder passwordEncoder,
                                IdentityProperties properties, Clock clock) {
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.settings = properties.bootstrap();
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsSuperAdministrator()) {
            return;
        }
        String password = settings.superAdminPassword();
        if (password == null || password.isBlank()) {
            log.warn("No Super Administrator exists. Set BOOTSTRAP_SUPERADMIN_PASSWORD (and optionally "
                    + "BOOTSTRAP_SUPERADMIN_USERNAME) and restart to create one.");
            return;
        }
        String username = settings.superAdminUsername() == null || settings.superAdminUsername().isBlank()
                ? "superadmin" : settings.superAdminUsername();
        PasswordPolicy.validate(password, username);
        List<Role> systemRoles = roles.findSystemAdministrationRoles();
        if (systemRoles.isEmpty()) {
            throw new IllegalStateException("System role with SYSTEM_ADMINISTRATION missing (migration V18)");
        }
        User user = User.create(null, username, settings.superAdminEmail(), null, passwordEncoder.encode(password),
                "Super", "Administrator", OffsetDateTime.now(clock));
        user.replaceRoles(systemRoles);
        users.save(user);
        log.info("Created Super Administrator '{}'. Change the password after first sign-in.", username);
    }
}
