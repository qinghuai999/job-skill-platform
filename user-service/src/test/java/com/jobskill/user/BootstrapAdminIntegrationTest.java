package com.jobskill.user;

import static com.jobskill.user.support.AuthRequests.VALID_PASSWORD;
import static com.jobskill.user.support.AuthRequests.body;
import static com.jobskill.user.support.AuthRequests.login;
import static com.jobskill.user.support.AuthRequests.register;
import static com.jobskill.user.support.AuthRequests.uniqueEmail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobskill.user.config.BootstrapAdminInitializer;
import com.jobskill.user.config.BootstrapAdminProperties;
import com.jobskill.user.entity.User;
import com.jobskill.user.entity.UserRole;
import com.jobskill.user.repository.UserRepository;
import com.jobskill.user.service.UserService;
import com.jobskill.user.support.IntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The shared test context starts with no administrator configured, so each test runs the
 * initializer again with the configuration it is about, against the same service and database.
 */
@IntegrationTest
class BootstrapAdminIntegrationTest {

    private static final String ADMIN_PASSWORD = "bootstrap-secret-1";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ApplicationContext applicationContext;

    /** The other tests call the initializer by hand; this one shows that Spring Boot calls it on startup. */
    @Test
    void initializerIsRegisteredToRunOnStartup() {
        assertThat(applicationContext.getBeansOfType(ApplicationRunner.class).values())
                .hasAtLeastOneElementOfType(BootstrapAdminInitializer.class);
    }

    @Test
    void configuredAdministratorIsCreatedAndCanLogInAsAdmin() throws Exception {
        String email = uniqueEmail();

        startWith(new BootstrapAdminProperties("  " + email.toUpperCase() + " ", ADMIN_PASSWORD, "Site Admin"));

        User admin = userRepository.findByEmail(email).orElseThrow();
        assertThat(admin.getEmail()).isEqualTo(email);
        assertThat(admin.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(admin.getDisplayName()).isEqualTo("Site Admin");
        assertThat(admin.getPasswordHash()).isNotEqualTo(ADMIN_PASSWORD).startsWith("$2");
        assertThat(passwordEncoder.matches(ADMIN_PASSWORD, admin.getPasswordHash())).isTrue();
        assertThat(jdbcTemplate.queryForObject("SELECT role FROM users WHERE email = ?", Integer.class, email))
                .isEqualTo(1);

        Map<String, Object> response = body(mockMvc.perform(login(email, ADMIN_PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andReturn());
        // The role claim is what job-service authorises administrator actions on.
        assertThat(jwtDecoder.decode((String) response.get("accessToken")).getClaimAsString("role"))
                .isEqualTo("ADMIN");
    }

    @Test
    void nothingIsCreatedWhenTheEmailOrThePasswordIsBlank() {
        String email = uniqueEmail();
        long accountsBefore = userRepository.count();

        startWith(new BootstrapAdminProperties("", ADMIN_PASSWORD, "Site Admin"));
        startWith(new BootstrapAdminProperties(email, "  ", "Site Admin"));
        startWith(new BootstrapAdminProperties(null, null, null));

        assertThat(userRepository.count()).isEqualTo(accountsBefore);
        assertThat(userRepository.findByEmail(email)).isEmpty();
    }

    @Test
    void existingAccountWithTheAdministratorEmailIsLeftUntouched() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(register(email, VALID_PASSWORD, "Original owner")).andExpect(status().isCreated());
        User before = userRepository.findByEmail(email).orElseThrow();

        startWith(new BootstrapAdminProperties(email.toUpperCase(), ADMIN_PASSWORD, "Site Admin"));

        User after = userRepository.findByEmail(email).orElseThrow();
        assertThat(after.getId()).isEqualTo(before.getId());
        assertThat(after.getRole()).isEqualTo(UserRole.USER);
        assertThat(after.getDisplayName()).isEqualTo("Original owner");
        assertThat(after.getPasswordHash()).isEqualTo(before.getPasswordHash());
        mockMvc.perform(login(email, ADMIN_PASSWORD)).andExpect(status().isUnauthorized());
    }

    @Test
    void repeatedStartsKeepTheFirstAdministrator() {
        String email = uniqueEmail();
        startWith(new BootstrapAdminProperties(email, ADMIN_PASSWORD, "Site Admin"));
        User first = userRepository.findByEmail(email).orElseThrow();

        // A later start with a rotated ADMIN_PASSWORD must not reset the password of the live account.
        startWith(new BootstrapAdminProperties(email, "a-different-secret-2", "Renamed"));

        User second = userRepository.findByEmail(email).orElseThrow();
        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(second.getPasswordHash()).isEqualTo(first.getPasswordHash());
        assertThat(second.getDisplayName()).isEqualTo("Site Admin");
    }

    @Test
    void emptyDisplayNameFallsBackToTheEmail() {
        String email = uniqueEmail();

        startWith(new BootstrapAdminProperties(email, ADMIN_PASSWORD, ""));

        assertThat(userRepository.findByEmail(email).orElseThrow().getDisplayName()).isEqualTo(email);
    }

    private void startWith(BootstrapAdminProperties properties) {
        new BootstrapAdminInitializer(properties, userService).run(new DefaultApplicationArguments());
    }
}
