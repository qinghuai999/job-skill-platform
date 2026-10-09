package com.jobskill.job;

import static com.jobskill.job.support.ReferenceData.ROLE_DATA_ENGINEER;
import static com.jobskill.job.support.ReferenceData.SKILL_AWS;
import static com.jobskill.job.support.ReferenceData.SKILL_JAVA;
import static com.jobskill.job.support.ReferenceData.SKILL_PYTHON;
import static com.jobskill.job.support.ReferenceData.SKILL_SQL;
import static com.jobskill.job.support.ReferenceData.UNKNOWN_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobskill.job.entity.EmploymentType;
import com.jobskill.job.support.IntegrationTest;
import com.jobskill.job.support.JobFixtures;
import com.jobskill.job.support.JwtTestSupport;
import com.jobskill.job.support.SqlStatementCounter;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** {@code POST /api/internal/jobs/batch}, the lookup interaction-service uses for favourites and history. */
@IntegrationTest
class JobBatchIntegrationTest {

    /** interaction-service forwards the end user's token, so an ordinary USER must be accepted. */
    private static final String USER = JwtTestSupport.bearer(1, "USER");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JobFixtures fixtures;

    @Autowired
    private SqlStatementCounter sqlStatements;

    @BeforeEach
    void cleanUp() {
        fixtures.reset();
    }

    @Test
    void returnsASummaryForEachExistingIdAndSilentlyOmitsUnknownOnes() throws Exception {
        long first = fixtures.job().role(ROLE_DATA_ENGINEER).title("Data Engineer").company("Globex")
                .location("Melbourne").salary("95000", "120000").type(EmploymentType.CONTRACT)
                .postedOn(LocalDate.of(2026, 6, 25)).description("not part of a summary")
                .skills(SKILL_SQL, SKILL_PYTHON).insert();
        long second = fixtures.job().title("Backend Developer").skills(SKILL_JAVA).insert();
        fixtures.job().title("Not asked for").insert();

        // An unknown id and a repeated id are both harmless.
        batch(idsJson(List.of(first, UNKNOWN_ID, second, first)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder((int) first, (int) second)))
                .andExpect(jsonPath("$[?(@.id == " + first + ")].title", contains("Data Engineer")))
                .andExpect(jsonPath("$[?(@.id == " + first + ")].roleId", contains((int) ROLE_DATA_ENGINEER)))
                .andExpect(jsonPath("$[?(@.id == " + first + ")].roleName", contains("Data Engineer")))
                .andExpect(jsonPath("$[?(@.id == " + first + ")].companyName", contains("Globex")))
                .andExpect(jsonPath("$[?(@.id == " + first + ")].location", contains("Melbourne")))
                .andExpect(jsonPath("$[?(@.id == " + first + ")].salaryMin", contains(95000.0)))
                .andExpect(jsonPath("$[?(@.id == " + first + ")].employmentType", contains("CONTRACT")))
                .andExpect(jsonPath("$[?(@.id == " + first + ")].postedDate", contains("2026-06-25")))
                .andExpect(jsonPath("$[?(@.id == " + first + ")].skills[*].name", contains("Python", "SQL")))
                .andExpect(jsonPath("$[?(@.id == " + second + ")].skills[*].name", contains("Java")))
                .andExpect(jsonPath("$[0].description").doesNotExist());
    }

    @Test
    void returnsAnEmptyArrayWhenNoIdExists() throws Exception {
        batch(idsJson(List.of(UNKNOWN_ID, UNKNOWN_ID + 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void idsMustHoldBetween1And200NonNullEntries() throws Exception {
        long existing = fixtures.job().insert();
        List<Long> twoHundred = new ArrayList<>(List.of(existing));
        for (long i = 1; i < 200; i++) {
            twoHundred.add(UNKNOWN_ID + i);
        }
        List<Long> twoHundredAndOne = new ArrayList<>(twoHundred);
        twoHundredAndOne.add(UNKNOWN_ID);

        batch(idsJson(twoHundred)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));

        batch(idsJson(twoHundredAndOne))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("ids"));
        batch("{\"ids\": []}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("ids"));
        batch("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("ids"));
        batch("{\"ids\": [" + existing + ", null]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("ids[1]"));
        batch("{\"ids\": \"all\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void requiresATokenLikeEveryOtherEndpoint() throws Exception {
        mockMvc.perform(post("/api/internal/jobs/batch").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\": [1]}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
    }

    @Test
    void issuesTwoStatementsHoweverManyIdsAreAskedFor() throws Exception {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 150; i++) {
            ids.add(fixtures.job().company("Company " + (i % 7)).role(1 + (i % 10))
                    .skills(SKILL_JAVA, SKILL_AWS, SKILL_SQL).insert());
        }

        sqlStatements.reset();
        batch(idsJson(ids.subList(0, 3))).andExpect(jsonPath("$", hasSize(3)));
        long statementsForThreeIds = sqlStatements.count();

        sqlStatements.reset();
        batch(idsJson(ids)).andExpect(jsonPath("$", hasSize(150)));
        long statementsForOneHundredAndFiftyIds = sqlStatements.count();

        // One for the postings joined to their role and company, one for all of their skills.
        // Seven companies, ten roles and 450 skill links add no statement of their own.
        assertThat(statementsForThreeIds).isEqualTo(2);
        assertThat(statementsForOneHundredAndFiftyIds).isEqualTo(2);
    }

    private static String idsJson(List<Long> ids) {
        return ids.stream().map(String::valueOf).collect(Collectors.joining(",", "{\"ids\": [", "]}"));
    }

    private ResultActions batch(String body) throws Exception {
        return mockMvc.perform(post("/api/internal/jobs/batch")
                .header(HttpHeaders.AUTHORIZATION, USER)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
