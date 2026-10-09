package com.jobskill.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobskill.user.config.BootstrapAdminProperties;
import com.jobskill.user.dto.request.LoginRequest;
import com.jobskill.user.dto.request.RegisterRequest;
import com.jobskill.user.dto.response.LoginResponse;
import com.jobskill.user.dto.response.UserResponse;
import com.jobskill.user.security.AccessToken;
import java.util.List;
import org.junit.jupiter.api.Test;

class SecretRedactionTest {

    /**
     * A record prints every component by default, so each type that carries a password or a token
     * overrides {@code toString()}. Without this test, deleting one of those overrides as apparently
     * redundant would go unnoticed until a secret showed up in a log.
     */
    @Test
    void passwordsAndTokensNeverAppearInTextualForm() {
        String secret = "s3cret-value";
        UserResponse user = new UserResponse(1, "kiki@example.com", "Kiki", "USER");

        List<Object> carriers = List.of(
                new RegisterRequest("kiki@example.com", secret, "Kiki"),
                new LoginRequest("kiki@example.com", secret),
                new BootstrapAdminProperties("root@example.com", secret, "Root"),
                new AccessToken(secret, 3600),
                new LoginResponse(secret, 3600, user));

        assertThat(carriers).allSatisfy(carrier -> assertThat(carrier.toString()).doesNotContain(secret));
    }
}
