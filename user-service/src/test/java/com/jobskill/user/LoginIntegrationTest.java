package com.jobskill.user;

import static com.jobskill.user.support.AuthRequests.VALID_PASSWORD;
import static com.jobskill.user.support.AuthRequests.body;
import static com.jobskill.user.support.AuthRequests.login;
import static com.jobskill.user.support.AuthRequests.register;
import static com.jobskill.user.support.AuthRequests.uniqueEmail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobskill.user.support.IntegrationTest;
import com.jobskill.user.support.JwtTestSupport;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class LoginIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    /** The decoder the service itself verifies incoming tokens with. */
    @Autowired
    private JwtDecoder jwtDecoder;

    @Test
    void loginReturnsAOneHourTokenThatIdentifiesTheUser() throws Exception {
        String email = uniqueEmail();
        long userId = registerUser(email, VALID_PASSWORD);

        Map<String, Object> response = body(mockMvc.perform(login(email, VALID_PASSWORD))
                .andExpect(status().isOk())
                .andReturn());

        assertThat(response).containsOnlyKeys("accessToken", "expiresIn", "user");
        assertThat(response).containsEntry("expiresIn", 604800);
        assertThat(response.get("user")).isEqualTo(
                Map.of("id", (int) userId, "email", email, "displayName", "Kiki", "role", "USER"));

        Jwt token = jwtDecoder.decode((String) response.get("accessToken"));
        assertThat(token.getSubject()).isEqualTo(Long.toString(userId));
        assertThat(token.getClaimAsString("role")).isEqualTo("USER");
        assertThat(token.getClaimAsString("iss")).isEqualTo(JwtTestSupport.ISSUER);
        assertThat(Duration.between(token.getIssuedAt(), token.getExpiresAt())).isEqualTo(Duration.ofDays(7));
        assertThat(token.getIssuedAt()).isCloseTo(Instant.now(), within(1, ChronoUnit.MINUTES));
    }

    @Test
    void tokenFromLoginOpensProtectedEndpoints() throws Exception {
        String email = uniqueEmail();
        registerUser(email, VALID_PASSWORD);
        String accessToken = (String) body(mockMvc.perform(login(email, VALID_PASSWORD)).andReturn())
                .get("accessToken");

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void emailIsMatchedIgnoringCaseAndSurroundingWhitespace() throws Exception {
        String email = uniqueEmail();
        registerUser(email, VALID_PASSWORD);

        mockMvc.perform(login("  " + email.toUpperCase() + " ", VALID_PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email));
    }

    @Test
    void unknownEmailAndWrongPasswordAreIndistinguishable() throws Exception {
        String email = uniqueEmail();
        registerUser(email, VALID_PASSWORD);

        Map<String, Object> wrongPassword = body(mockMvc.perform(login(email, "NotThePassword1"))
                .andExpect(status().isUnauthorized())
                .andReturn());
        Map<String, Object> unknownEmail = body(mockMvc.perform(login(uniqueEmail(), VALID_PASSWORD))
                .andExpect(status().isUnauthorized())
                .andReturn());

        assertThat(wrongPassword)
                .containsEntry("status", 401)
                .containsEntry("error", "INVALID_CREDENTIALS")
                .containsEntry("path", "/api/auth/login")
                .doesNotContainKey("fieldErrors");
        // Apart from the moment they were produced, the two bodies must be the same down to the message.
        wrongPassword.remove("timestamp");
        unknownEmail.remove("timestamp");
        assertThat(unknownEmail).isEqualTo(wrongPassword);
    }

    /** BCrypt ignores input beyond 72 bytes, so the hash alone cannot tell these two passwords apart. */
    @Test
    void maximumLengthPasswordWithExtraCharactersAppendedIsRejected() throws Exception {
        String email = uniqueEmail();
        String longestPassword = "p".repeat(72);
        registerUser(email, longestPassword);

        mockMvc.perform(login(email, longestPassword)).andExpect(status().isOk());
        mockMvc.perform(login(email, longestPassword + "x"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("INVALID_CREDENTIALS"));
    }

    /**
     * A browser whose token has expired still sends it. The public endpoints must not look at it,
     * or that user is locked out of the very request that would give them a fresh token.
     */
    @Test
    void staleTokenInTheHeaderDoesNotBlockRegistrationOrLogin() throws Exception {
        String email = uniqueEmail();

        mockMvc.perform(register(email, VALID_PASSWORD, "Kiki")
                        .header(HttpHeaders.AUTHORIZATION, JwtTestSupport.expiredBearer(1, "USER")))
                .andExpect(status().isCreated());
        mockMvc.perform(login(email, VALID_PASSWORD)
                        .header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearerSignedWithWrongKey(1, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email));
    }

    @Test
    void missingCredentialsAreAValidationErrorNotAFailedLogin() throws Exception {
        mockMvc.perform(login(null, null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[*].field", containsInAnyOrder("email", "password")));
    }

    private long registerUser(String email, String password) throws Exception {
        Map<String, Object> user = body(mockMvc.perform(register(email, password, "Kiki"))
                .andExpect(status().isCreated())
                .andReturn());
        return ((Number) user.get("id")).longValue();
    }
}
