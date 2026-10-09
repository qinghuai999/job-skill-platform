package com.jobskill.user;

import static com.jobskill.user.support.AuthRequests.VALID_PASSWORD;
import static com.jobskill.user.support.AuthRequests.body;
import static com.jobskill.user.support.AuthRequests.jsonPost;
import static com.jobskill.user.support.AuthRequests.register;
import static com.jobskill.user.support.AuthRequests.uniqueEmail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobskill.user.dto.request.RegisterRequest;
import com.jobskill.user.entity.User;
import com.jobskill.user.entity.UserRole;
import com.jobskill.user.exception.ApiException;
import com.jobskill.user.exception.ErrorCode;
import com.jobskill.user.mapper.UserMapper;
import com.jobskill.user.repository.UserRepository;
import com.jobskill.user.service.UserService;
import com.jobskill.user.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class RegistrationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserService userService;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void registrationReturnsTheNewUserAndNothingElse() throws Exception {
        String email = uniqueEmail();

        Map<String, Object> user = body(mockMvc.perform(register(email, VALID_PASSWORD, "Kiki"))
                .andExpect(status().isCreated())
                .andReturn());

        // The exact key set also proves that neither the password nor its hash is echoed back.
        assertThat(user).containsOnlyKeys("id", "email", "displayName", "role");
        assertThat(user)
                .containsEntry("email", email)
                .containsEntry("displayName", "Kiki")
                .containsEntry("role", "USER");
        assertThat(((Number) user.get("id")).longValue()).isEqualTo(storedUser(email).getId());
    }

    @Test
    void passwordIsStoredAsABcryptHashAndTheRoleAsItsIntegerCode() throws Exception {
        String email = uniqueEmail();

        mockMvc.perform(register(email, VALID_PASSWORD, "Kiki")).andExpect(status().isCreated());

        String storedHash = storedUser(email).getPasswordHash();
        assertThat(storedHash).isNotEqualTo(VALID_PASSWORD).startsWith("$2");
        assertThat(passwordEncoder.matches(VALID_PASSWORD, storedHash)).isTrue();
        // Read with plain SQL: this is the value other tools see, and it must be the code from the column comment.
        assertThat(jdbcTemplate.queryForObject("SELECT role FROM users WHERE email = ?", Integer.class, email))
                .isZero();
    }

    @Test
    void emailIsTrimmedAndLowerCasedBeforeItIsStored() throws Exception {
        String canonical = uniqueEmail();
        String asTyped = "  " + canonical.toUpperCase() + " ";

        mockMvc.perform(register(asTyped, VALID_PASSWORD, "Kiki"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(canonical));

        // The lookup itself would also find a row stored in capitals (the column's collation ignores case),
        // so the stored value is compared here, in Java, where case counts.
        assertThat(storedUser(canonical).getEmail()).isEqualTo(canonical);
    }

    @Test
    void aRoleInTheRequestBodyIsIgnored() throws Exception {
        String email = uniqueEmail();
        Map<String, Object> body = Map.of("email", email, "password", VALID_PASSWORD, "displayName", "Mallory",
                "role", "ADMIN");

        mockMvc.perform(jsonPost("/api/auth/register", body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER"));

        assertThat(storedUser(email).getRole()).isEqualTo(UserRole.USER);
    }

    @Test
    void emailThatDiffersOnlyInCaseIsAlreadyRegistered() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(register(email, VALID_PASSWORD, "First")).andExpect(status().isCreated());

        mockMvc.perform(register(email.toUpperCase(), "AnotherPassword1", "Second"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("EMAIL_ALREADY_REGISTERED"))
                .andExpect(jsonPath("$.path").value("/api/auth/register"))
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());

        User survivor = storedUser(email);
        assertThat(survivor.getDisplayName()).isEqualTo("First");
        assertThat(passwordEncoder.matches(VALID_PASSWORD, survivor.getPasswordHash())).isTrue();
    }

    @Test
    void simultaneousRegistrationsOfOneEmailCreateExactlyOneAccount() throws Exception {
        String email = uniqueEmail();
        int attempts = 8;
        ExecutorService executor = Executors.newFixedThreadPool(attempts);
        CountDownLatch startTogether = new CountDownLatch(1);
        List<Integer> statuses = new ArrayList<>();
        try {
            List<Future<Integer>> responses = new ArrayList<>();
            for (int i = 0; i < attempts; i++) {
                responses.add(executor.submit(() -> {
                    startTogether.await();
                    return mockMvc.perform(register(email, VALID_PASSWORD, "Racer")).andReturn().getResponse()
                            .getStatus();
                }));
            }
            startTogether.countDown();
            for (Future<Integer> response : responses) {
                statuses.add(response.get(30, TimeUnit.SECONDS));
            }
        } finally {
            executor.shutdownNow();
        }

        // Whichever request wins, the losers must see a conflict, never a 500 from the unique key.
        assertThat(statuses).filteredOn(status -> status == 201).hasSize(1);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(attempts - 1);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email))
                .isEqualTo(1);
    }

    /**
     * The race itself, made deterministic: the existence check is forced to say "free" for an email
     * that is in fact taken, so the insert runs into the unique key exactly as the slower of two
     * simultaneous requests would. Everything else is the real repository and the real database.
     */
    @Test
    void duplicateThatSlipsPastTheExistenceCheckIsStoppedByTheUniqueKey() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(register(email, VALID_PASSWORD, "First")).andExpect(status().isCreated());
        UserService serviceWhoseCheckAlwaysPasses = new UserService(repositoryReportingEveryEmailAsFree(),
                passwordEncoder, userMapper);

        assertThatThrownBy(() -> serviceWhoseCheckAlwaysPasses
                .register(new RegisterRequest(email, VALID_PASSWORD, "Second")))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_REGISTERED));
        assertThat(storedUser(email).getDisplayName()).isEqualTo("First");
    }

    /** Only the email's unique key means "already registered"; any other integrity failure is a defect to surface. */
    @Test
    void otherIntegrityFailuresAreNotReportedAsADuplicateEmail() {
        // Bean Validation would stop this at the controller; calling the service directly gets it to the database.
        String longerThanTheColumn = "x".repeat(300) + "@example.com";

        assertThatThrownBy(
                () -> userService.register(new RegisterRequest(longerThanTheColumn, VALID_PASSWORD, "Kiki")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidRegistrations")
    void invalidFieldIsRejectedAndNamed(String description, String email, String password, String displayName,
            String invalidField) throws Exception {
        long accountsBefore = userRepository.count();

        mockMvc.perform(register(email, password, displayName))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.path").value("/api/auth/register"))
                .andExpect(jsonPath("$.fieldErrors", not(hasSize(0))))
                .andExpect(jsonPath("$.fieldErrors[*].field", everyItem(is(invalidField))))
                .andExpect(jsonPath("$.fieldErrors[0].message").isNotEmpty());

        assertThat(userRepository.count()).isEqualTo(accountsBefore);
    }

    static Stream<Arguments> invalidRegistrations() {
        // 64 + 1 + 191 = 256 characters, well-formed in every other respect.
        String emailOf256Characters = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "."
                + "d".repeat(59) + ".com";
        return Stream.of(
                arguments("email that is not an address", "not-an-email", VALID_PASSWORD, "Kiki", "email"),
                arguments("missing email", null, VALID_PASSWORD, "Kiki", "email"),
                arguments("email of 256 characters", emailOf256Characters, VALID_PASSWORD, "Kiki", "email"),
                arguments("password of 7 characters", uniqueEmail(), "Passw0r", "Kiki", "password"),
                arguments("password of 73 characters", uniqueEmail(), "p".repeat(73), "Kiki", "password"),
                // U+5BC6 takes three bytes in UTF-8: 25 of them pass the character limit but are 75 bytes,
                // more than BCrypt can hash.
                arguments("password within 72 characters but over 72 bytes", uniqueEmail(), "\u5bc6".repeat(25),
                        "Kiki", "password"),
                arguments("missing password", uniqueEmail(), null, "Kiki", "password"),
                arguments("blank display name", uniqueEmail(), VALID_PASSWORD, "   ", "displayName"),
                arguments("display name of 101 characters", uniqueEmail(), VALID_PASSWORD, "n".repeat(101),
                        "displayName"));
    }

    @Test
    void everyInvalidFieldIsReportedInOneResponse() throws Exception {
        mockMvc.perform(register("not-an-email", "short", " "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[*].field", containsInAnyOrder("email", "password", "displayName")));
    }

    private User storedUser(String email) {
        return userRepository.findByEmail(email).orElseThrow();
    }

    private UserRepository repositoryReportingEveryEmailAsFree() {
        UserRepository repository = mock(UserRepository.class, delegatesTo(userRepository));
        doReturn(false).when(repository).existsByEmail(anyString());
        return repository;
    }
}
