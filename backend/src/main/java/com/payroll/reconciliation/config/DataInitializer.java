package com.payroll.reconciliation.config;

import com.payroll.reconciliation.entity.AppUser;
import com.payroll.reconciliation.entity.UserRole;
import com.payroll.reconciliation.repository.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Configuration class that initializes default data on application startup.
 *
 * <p>Creates the admin account at {@code admin@payroll.com} the first time the
 * application starts against an empty database. If the account already exists
 * the runner exits immediately without reading or touching the password, so
 * {@code ADMIN_INITIAL_PASSWORD} does not need to remain set after first startup.</p>
 *
 * <p>If the account does not yet exist and {@code ADMIN_INITIAL_PASSWORD} is blank
 * or unset, startup is aborted with a clear error. This prevents an admin account
 * being created with an empty password that cannot be fixed without direct database
 * access.</p>
 *
 * @author Payroll Reconciliation Team
 */
@Configuration
public class DataInitializer {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Value("${app.admin-initial-password:}")
    private String adminInitialPassword;

    /**
     * Creates a {@link CommandLineRunner} bean that seeds the admin user once.
     *
     * @param users   the user repository for persistence operations
     * @param encoder the password encoder for hashing the admin password
     * @return a command line runner that seeds the admin user on first startup only
     */
    @Bean
    CommandLineRunner adminUser(AppUserRepository users, PasswordEncoder encoder) {
        return args -> {
            if (users.findByEmail("admin@payroll.com").isPresent()) {
                // Account already exists — password is never touched on subsequent startups.
                return;
            }
            if (adminInitialPassword == null || adminInitialPassword.isBlank()) {
                throw new IllegalStateException(
                        "No admin account exists and ADMIN_INITIAL_PASSWORD is not set. " +
                        "Set the ADMIN_INITIAL_PASSWORD environment variable (or app.admin-initial-password " +
                        "in application-local.yml) and restart.");
            }
            AppUser admin = new AppUser();
            admin.setFullName("Administrator");
            admin.setEmail("admin@payroll.com");
            admin.setPasswordHash(encoder.encode(adminInitialPassword));
            admin.setRole(UserRole.ROLE_ADMIN);
            users.save(admin);
            log.info("Default admin account created for admin@payroll.com");
        };
    }
}
