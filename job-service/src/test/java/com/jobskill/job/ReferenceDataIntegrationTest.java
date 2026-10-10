package com.jobskill.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.jobskill.job.support.IntegrationTest;
import com.jobskill.job.support.JobFixtures;
import com.jobskill.job.support.JwtTestSupport;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The lookup lists: {@code GET /api/roles}, {@code /api/skills} and {@code /api/companies}. */
@IntegrationTest
class ReferenceDataIntegrationTest {

    private static final String USER = JwtTestSupport.bearer(1, "USER");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JobFixtures fixtures;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanUp() {
        fixtures.reset();
    }

    @Test
    void rolesAreListedByNameWithTheirCategoryAsAName() throws Exception {
        mockMvc.perform(get("/api/roles").header(HttpHeaders.AUTHORIZATION, USER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", contains(
                        "AI Engineer", "Backend Developer", "Business Analyst", "Cloud Engineer",
                        "Cybersecurity Engineer", "Data Engineer", "Data Scientist", "DevOps Engineer",
                        "Frontend Developer", "Machine Learning Engineer", "Software Engineer")))
                .andExpect(jsonPath("$[0].id").value(11))
                .andExpect(jsonPath("$[0].category").value("DATA_AI"))
                .andExpect(jsonPath("$[1].id").value(1))
                .andExpect(jsonPath("$[1].category").value("SOFTWARE_DEVELOPMENT"))
                .andExpect(jsonPath("$[2].id").value(10))
                .andExpect(jsonPath("$[2].category").value("BUSINESS_ANALYSIS"))
                .andExpect(jsonPath("$[3].category").value("CLOUD_INFRASTRUCTURE"))
                .andExpect(jsonPath("$[4].category").value("CYBER_SECURITY"));
    }

    @Test
    void skillsAreListedByNameWithTheirCategoryAsAName() throws Exception {
        String response = mockMvc.perform(get("/api/skills").header(HttpHeaders.AUTHORIZATION, USER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(46)))
                .andExpect(jsonPath("$[?(@.name == 'AI Agents')].id", contains(45)))
                .andExpect(jsonPath("$[?(@.name == 'AI Agents')].category", contains("AI_ML")))
                .andExpect(jsonPath("$[?(@.name == 'Java')].id", contains(1)))
                .andExpect(jsonPath("$[?(@.name == 'Java')].category", contains("PROGRAMMING_LANGUAGE")))
                .andExpect(jsonPath("$[?(@.name == 'Spring Boot')].category", contains("FRAMEWORK")))
                .andExpect(jsonPath("$[?(@.name == 'MySQL')].category", contains("DATABASE")))
                .andExpect(jsonPath("$[?(@.name == 'AWS')].category", contains("CLOUD")))
                .andExpect(jsonPath("$[?(@.name == 'Docker')].category", contains("DEVOPS")))
                .andExpect(jsonPath("$[?(@.name == 'Spark')].category", contains("DATA")))
                .andExpect(jsonPath("$[?(@.name == 'NLP')].category", contains("AI_ML")))
                .andReturn().getResponse().getContentAsString();

        List<String> names = JsonPath.read(response, "$[*].name");
        // Alphabetical as a person reads it: case does not matter ("AWS" sorts between "Angular" and "Azure").
        assertThat(names).containsSubsequence("Airflow", "Angular", "AWS", "Azure", "Bash");
        assertThat(names).containsSubsequence("Java", "JavaScript", "Kafka");
        assertThat(names).containsSubsequence("React", "Redis", "Scikit-learn", "Spark", "Spring Boot", "SQL");
        // And exactly the order MySQL gives, which is also the order skills have inside a job.
        assertThat(names).isEqualTo(jdbc.queryForList("SELECT name FROM skills ORDER BY name", String.class));
    }

    @Test
    void companiesAreListedByNameAndIndustryMayBeNull() throws Exception {
        long zeta = fixtures.company("Zeta Labs", "Biotech");
        long alpha = fixtures.company("alpha systems");
        long beta = fixtures.company("Beta Group", "Finance");

        mockMvc.perform(get("/api/companies").header(HttpHeaders.AUTHORIZATION, USER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", contains("alpha systems", "Beta Group", "Zeta Labs")))
                .andExpect(jsonPath("$[0].id").value(alpha))
                .andExpect(jsonPath("$[0].industry").value((Object) null))
                .andExpect(jsonPath("$[1].id").value(beta))
                .andExpect(jsonPath("$[1].industry").value("Finance"))
                .andExpect(jsonPath("$[2].id").value(zeta))
                .andExpect(jsonPath("$[2].industry").value("Biotech"));
    }

    @Test
    void companiesIsAnEmptyArrayWhenThereAreNone() throws Exception {
        mockMvc.perform(get("/api/companies").header(HttpHeaders.AUTHORIZATION, USER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void lookupsRequireAToken() throws Exception {
        for (String path : List.of("/api/roles", "/api/skills", "/api/companies")) {
            mockMvc.perform(get(path))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
        }
    }
}
