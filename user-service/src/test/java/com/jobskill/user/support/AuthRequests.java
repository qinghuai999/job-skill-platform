package com.jobskill.user.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Builds register and login requests so that each test states only the values it is about. */
public final class AuthRequests {

    /** Satisfies every registration rule; for tests in which the password is not the subject. */
    public static final String VALID_PASSWORD = "Password123";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private AuthRequests() {
    }

    /** The database is shared by all test classes, so every test registers under an address of its own. */
    public static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    /** A {@code null} argument leaves that property out of the body, as a client omitting the field would. */
    public static MockHttpServletRequestBuilder register(String email, String password, String displayName) {
        Map<String, Object> body = new LinkedHashMap<>();
        putIfPresent(body, "email", email);
        putIfPresent(body, "password", password);
        putIfPresent(body, "displayName", displayName);
        return jsonPost("/api/auth/register", body);
    }

    public static MockHttpServletRequestBuilder login(String email, String password) {
        Map<String, Object> body = new LinkedHashMap<>();
        putIfPresent(body, "email", email);
        putIfPresent(body, "password", password);
        return jsonPost("/api/auth/login", body);
    }

    public static MockHttpServletRequestBuilder jsonPost(String path, Map<String, Object> body) {
        return post(path).contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body));
    }

    public static Map<String, Object> body(MvcResult result) throws Exception {
        String json = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JSON.readValue(json, new TypeReference<>() {
        });
    }

    private static void putIfPresent(Map<String, Object> body, String property, String value) {
        if (value != null) {
            body.put(property, value);
        }
    }
}
