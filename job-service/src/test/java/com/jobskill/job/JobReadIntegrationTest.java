package com.jobskill.job;

import static com.jobskill.job.support.JsonAssertions.jobIds;
import static com.jobskill.job.support.ReferenceData.ROLE_DATA_ENGINEER;
import static com.jobskill.job.support.ReferenceData.SKILL_AWS;
import static com.jobskill.job.support.ReferenceData.SKILL_PYTHON;
import static com.jobskill.job.support.ReferenceData.SKILL_SPARK;
import static com.jobskill.job.support.ReferenceData.SKILL_SQL;
import static com.jobskill.job.support.ReferenceData.UNKNOWN_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobskill.job.entity.EmploymentType;
import com.jobskill.job.support.IntegrationTest;
import com.jobskill.job.support.JobFixtures;
import com.jobskill.job.support.JwtTestSupport;
import com.jobskill.job.support.SqlStatementCounter;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** {@code GET /api/jobs/{id}} and {@code GET /api/jobs/recent}. */
@IntegrationTest
class JobReadIntegrationTest {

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
    void detailReturnsEveryFieldIncludingTheDescription() throws Exception {
        long id = fixtures.job().role(ROLE_DATA_ENGINEER).title("Senior Data Engineer").company("Globex")
                .location("Melbourne").salary("125000.50", "150000").type(EmploymentType.CONTRACT)
                .postedOn(LocalDate.of(2026, 6, 12)).description("Own the ingestion pipelines.")
                .skills(SKILL_SQL, SKILL_SPARK, SKILL_AWS, SKILL_PYTHON).insert();

        getJson("/api/jobs/" + id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Senior Data Engineer"))
                .andExpect(jsonPath("$.roleId").value(ROLE_DATA_ENGINEER))
                .andExpect(jsonPath("$.roleName").value("Data Engineer"))
                .andExpect(jsonPath("$.companyId").value(fixtures.company("Globex")))
                .andExpect(jsonPath("$.companyName").value("Globex"))
                .andExpect(jsonPath("$.location").value("Melbourne"))
                .andExpect(jsonPath("$.salaryMin").value(125000.5))
                .andExpect(jsonPath("$.salaryMax").value(150000.0))
                .andExpect(jsonPath("$.employmentType").value("CONTRACT"))
                // A DATE must come back as the day that was stored, whatever the JVM's time zone.
                .andExpect(jsonPath("$.postedDate").value("2026-06-12"))
                .andExpect(jsonPath("$.description").value("Own the ingestion pipelines."))
                .andExpect(jsonPath("$.skills[*].name", contains("AWS", "Python", "Spark", "SQL")));
    }

    @Test
    void detailOfAJobWithoutOptionalDataHasNullsAndAnEmptySkillList() throws Exception {
        long id = fixtures.job().insert();

        getJson("/api/jobs/" + id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.salaryMin").value((Object) null))
                .andExpect(jsonPath("$.salaryMax").value((Object) null))
                .andExpect(jsonPath("$.description").value((Object) null))
                .andExpect(jsonPath("$.skills", hasSize(0)));
    }

    @Test
    void detailOfAnUnknownJobIsNotFound() throws Exception {
        getJson("/api/jobs/" + UNKNOWN_ID)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("JOB_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Job posting " + UNKNOWN_ID + " does not exist"))
                .andExpect(jsonPath("$.path").value("/api/jobs/" + UNKNOWN_ID))
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
    }

    @Test
    void detailWithANonNumericIdIsABadRequest() throws Exception {
        getJson("/api/jobs/not-a-number")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void recentIsItsOwnEndpointAndNotAJobWithTheIdRecent() throws Exception {
        // If "recent" were bound to {id}, this would be a 400 (not a number) instead of an empty list.
        getJson("/api/jobs/recent")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void recentReturnsTheTenNewestPostingsNewestFirst() throws Exception {
        long[] idsByDay = new long[13];
        for (int day = 1; day <= 12; day++) {
            idsByDay[day] = fixtures.job().postedOn(LocalDate.of(2026, 6, day)).insert();
        }

        getJson("/api/jobs/recent")
                .andExpect(jobIds("$", idsByDay[12], idsByDay[11], idsByDay[10], idsByDay[9], idsByDay[8],
                        idsByDay[7], idsByDay[6], idsByDay[5], idsByDay[4], idsByDay[3]));
    }

    @Test
    void recentHonoursLimitAndBreaksDateTiesByNewestId() throws Exception {
        long older = fixtures.job().postedOn(LocalDate.of(2026, 6, 1)).insert();
        long sameDayFirst = fixtures.job().postedOn(LocalDate.of(2026, 6, 20)).insert();
        long sameDaySecond = fixtures.job().postedOn(LocalDate.of(2026, 6, 20)).insert();

        getJson("/api/jobs/recent?limit=2").andExpect(jobIds("$", sameDaySecond, sameDayFirst));
        getJson("/api/jobs/recent?limit=50").andExpect(jobIds("$", sameDaySecond, sameDayFirst, older));
    }

    @Test
    void recentItemsAreJobSummaries() throws Exception {
        fixtures.job().title("Platform Engineer").company("Initech").skills(SKILL_SQL, SKILL_AWS)
                .description("not part of a summary").insert();

        getJson("/api/jobs/recent")
                .andExpect(jsonPath("$[0].title").value("Platform Engineer"))
                .andExpect(jsonPath("$[0].roleName").value("Backend Developer"))
                .andExpect(jsonPath("$[0].companyName").value("Initech"))
                .andExpect(jsonPath("$[0].skills[*].name", contains("AWS", "SQL")))
                .andExpect(jsonPath("$[0].description").doesNotExist());
    }

    @Test
    void recentLimitMustBeBetween1And50() throws Exception {
        getJson("/api/jobs/recent?limit=0")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("limit"));
        getJson("/api/jobs/recent?limit=51")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("limit"));
        getJson("/api/jobs/recent?limit=1").andExpect(status().isOk());
    }

    @Test
    void recentAndDetailEachIssueTwoStatements() throws Exception {
        long id = 0;
        for (int i = 0; i < 12; i++) {
            id = fixtures.job().skills(SKILL_SQL, SKILL_AWS, SKILL_PYTHON).insert();
        }

        sqlStatements.reset();
        getJson("/api/jobs/recent").andExpect(jsonPath("$", hasSize(10)));
        // Ten postings with role and company in one statement, their thirty skills in another.
        assertThat(sqlStatements.count()).isEqualTo(2);

        sqlStatements.reset();
        getJson("/api/jobs/" + id).andExpect(status().isOk());
        assertThat(sqlStatements.count()).isEqualTo(2);
    }

    private ResultActions getJson(String path) throws Exception {
        return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, USER));
    }
}
