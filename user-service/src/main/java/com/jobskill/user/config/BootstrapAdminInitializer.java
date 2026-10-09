package com.jobskill.user.config;

import com.jobskill.user.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Makes sure the configured administrator exists once the application has started.
 *
 * <p>Runs on every start and on every replica, so it must be safe to repeat: an existing account
 * with the configured email is never modified, whatever its role or password. Changing
 * {@code ADMIN_PASSWORD} later therefore does not reset the administrator's password.
 */
@Component
public class BootstrapAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminInitializer.class);

    private final BootstrapAdminProperties properties;
    private final UserService userService;

    public BootstrapAdminInitializer(BootstrapAdminProperties properties, UserService userService) {
        this.properties = properties;
        this.userService = userService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isConfigured()) {
            log.info("Bootstrap administrator not configured (app.bootstrap-admin.email or .password is blank)");
            return;
        }
        String email = properties.email().strip();
        // An environment variable that is set but empty overrides the default in application.yml,
        // and an account without a name would break the rule every registered user has to satisfy.
        String displayName = StringUtils.hasText(properties.displayName()) ? properties.displayName() : email;

        if (userService.createAdministratorIfAbsent(email, properties.password(), displayName)) {
            log.info("Created bootstrap administrator {}", email);
        } else {
            log.info("Bootstrap administrator not created: an account for {} already exists and was left unchanged",
                    email);
        }
    }
}
