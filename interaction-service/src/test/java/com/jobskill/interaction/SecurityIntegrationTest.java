package com.jobskill.interaction;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobskill.interaction.support.IntegrationTest;
import com.jobskill.interaction.support.JwtTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthEndpointIsPublic() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void requestWithoutTokenIsRejectedInTheStandardErrorFormat() throws Exception {
        mockMvc.perform(get("/api/interactions/favourites"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.path").value("/api/interactions/favourites"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/interactions/favourites").header(HttpHeaders.AUTHORIZATION, JwtTestSupport.expiredBearer(1, "USER")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() throws Exception {
        mockMvc.perform(get("/api/interactions/favourites")
                        .header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearerSignedWithWrongKey(1, "ADMIN")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
    }

    @Test
    void unknownPathReturnsNotFoundInTheStandardErrorFormat() throws Exception {
        mockMvc.perform(get("/api/does-not-exist").header(HttpHeaders.AUTHORIZATION, JwtTestSupport.bearer(1, "USER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }
}
