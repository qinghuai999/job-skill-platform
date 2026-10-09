package com.jobskill.user;

import static com.jobskill.user.support.AuthRequests.body;
import static com.jobskill.user.support.AuthRequests.uniqueEmail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobskill.user.entity.User;
import com.jobskill.user.entity.UserRole;
import com.jobskill.user.repository.UserRepository;
import com.jobskill.user.support.IntegrationTest;
import com.jobskill.user.support.JwtTestSupport;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/** Expired and wrongly signed tokens are covered by {@link SecurityIntegrationTest}. */
@IntegrationTest
class CurrentUserIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    void userTokenReturnsThatUser() throws Exception {
        User user = savedAccount("Kiki", UserRole.USER);
        savedAccount("Somebody else", UserRole.USER);

        Map<String, Object> response = body(mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(user.getId(), "USER")))
                .andExpect(status().isOk())
                .andReturn());

        // The exact key set also proves that the stored password hash does not leak.
        assertThat(response).containsOnlyKeys("id", "email", "displayName", "role");
        assertThat(response)
                .containsEntry("id", user.getId().intValue())
                .containsEntry("email", user.getEmail())
                .containsEntry("displayName", "Kiki")
                .containsEntry("role", "USER");
    }

    @Test
    void adminTokenReturnsThatAdministrator() throws Exception {
        User admin = savedAccount("Root", UserRole.ADMIN);

        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(admin.getId(), "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(admin.getId()))
                .andExpect(jsonPath("$.email").value(admin.getEmail()))
                .andExpect(jsonPath("$.displayName").value("Root"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void tokenOfAnAccountThatNoLongerExistsGetsUserNotFound() throws Exception {
        User removed = savedAccount("Gone", UserRole.USER);
        userRepository.deleteById(removed.getId());

        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(removed.getId(), "USER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("USER_NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/users/me"));
    }

    /** Written straight to the table: these tests authenticate with a minted token, so no usable password is needed. */
    private User savedAccount(String displayName, UserRole role) {
        return userRepository.save(new User(uniqueEmail(), "not-a-real-hash", displayName, role));
    }
}
