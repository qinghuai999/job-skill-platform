package com.jobskill.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * The administrator created on startup, supplied through {@code ADMIN_EMAIL}, {@code ADMIN_PASSWORD}
 * and {@code ADMIN_DISPLAY_NAME}. No API can grant {@code ADMIN}, so this is how the first one exists.
 *
 * <p>Not {@code @Validated}: a binding failure report prints the rejected value, which for
 * {@code password} would put a secret in the startup log.
 */
@ConfigurationProperties(prefix = "app.bootstrap-admin")
public record BootstrapAdminProperties(String email, String password, String displayName) {

    /** The administrator is optional: leaving the email or the password blank switches the feature off. */
    public boolean isConfigured() {
        return StringUtils.hasText(email) && StringUtils.hasText(password);
    }

    /** Replaces the generated {@code toString()}, which would print the password. */
    @Override
    public String toString() {
        return "BootstrapAdminProperties[email=" + email + ", displayName=" + displayName + "]";
    }
}
