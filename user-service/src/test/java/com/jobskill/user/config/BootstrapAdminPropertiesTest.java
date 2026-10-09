package com.jobskill.user.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

/**
 * Loads the real application.yml without a database. A wrong prefix or property name would not
 * fail anywhere else: the record would bind to nothing and the administrator would silently
 * never be created.
 */
class BootstrapAdminPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(BindingOnly.class);

    @Test
    void environmentVariablesNamedInTheContractReachTheRecord() {
        contextRunner
                .withPropertyValues("ADMIN_EMAIL=root@example.com", "ADMIN_PASSWORD=from-the-environment",
                        "ADMIN_DISPLAY_NAME=Root")
                .run(context -> {
                    BootstrapAdminProperties properties = context.getBean(BootstrapAdminProperties.class);
                    assertThat(properties.email()).isEqualTo("root@example.com");
                    assertThat(properties.password()).isEqualTo("from-the-environment");
                    assertThat(properties.displayName()).isEqualTo("Root");
                    assertThat(properties.isConfigured()).isTrue();
                });
    }

    @Test
    void emptyVariablesLeaveTheAdministratorUnconfigured() {
        contextRunner
                .withPropertyValues("ADMIN_EMAIL=", "ADMIN_PASSWORD=")
                .run(context -> assertThat(context.getBean(BootstrapAdminProperties.class).isConfigured()).isFalse());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(BootstrapAdminProperties.class)
    static class BindingOnly {
    }
}
