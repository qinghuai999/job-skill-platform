package com.jobskill.job;

import static com.jobskill.job.support.ReferenceData.ROLE_BACKEND;
import static com.jobskill.job.support.ReferenceData.SKILL_AWS;
import static com.jobskill.job.support.ReferenceData.SKILL_DOCKER;
import static com.jobskill.job.support.ReferenceData.SKILL_JAVA;
import static com.jobskill.job.support.ReferenceData.SKILL_MYSQL;
import static com.jobskill.job.support.ReferenceData.SKILL_PYTHON;
import static com.jobskill.job.support.ReferenceData.SKILL_SPRING_BOOT;
import static com.jobskill.job.support.ReferenceData.SKILL_SQL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobskill.job.support.IntegrationTest;
import com.jobskill.job.support.JobFixtures;
import com.jobskill.job.support.JsonAssertions;
import com.jobskill.job.support.JwtTestSupport;
import com.jobskill.job.support.SqlStatementCounter;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Pagination and query cost of {@code GET /api/jobs}. */
@IntegrationTest
class JobSearchPaginationIntegrationTest {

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
    void skillFilterDoesNotDuplicateRowsOrInflateTheTotal() throws Exception {
        // Seven postings require Java among several other skills; three do not require it.
        List<Long> javaJobs = new ArrayList<>();
        for (int day = 1; day <= 7; day++) {
            javaJobs.add(fixtures.job().postedOn(LocalDate.of(2026, 6, day))
                    .skills(SKILL_JAVA, SKILL_SPRING_BOOT, SKILL_MYSQL, SKILL_AWS, SKILL_DOCKER).insert());
        }
        for (int day = 1; day <= 3; day++) {
            fixtures.job().postedOn(LocalDate.of(2026, 6, day)).skills(SKILL_PYTHON, SKILL_SQL, SKILL_AWS).insert();
        }

        search("skill", "Java", "size", "3", "page", "0")
                .andExpect(matches(javaJobs.get(6), javaJobs.get(5), javaJobs.get(4)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(3))
                .andExpect(jsonPath("$.totalElements").value(7))
                .andExpect(jsonPath("$.totalPages").value(3));
        search("skill", "Java", "size", "3", "page", "1")
                .andExpect(matches(javaJobs.get(3), javaJobs.get(2), javaJobs.get(1)))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(7));
        search("skill", "Java", "size", "3", "page", "2")
                .andExpect(matches(javaJobs.get(0)))
                .andExpect(jsonPath("$.totalElements").value(7))
                .andExpect(jsonPath("$.totalPages").value(3));
        search("skill", "Java", "size", "3", "page", "3")
                .andExpect(matches())
                .andExpect(jsonPath("$.totalElements").value(7));
        // Every posting still lists all five of its skills, not just the one filtered on.
        search("skill", "Java", "size", "1").andExpect(jsonPath("$.content[0].skills", hasSize(5)));
    }

    @Test
    void pageSizeDefaultsTo20AndPagesAreZeroBased() throws Exception {
        fixtures.jobs(25, ROLE_BACKEND, LocalDate.of(2026, 6, 1));

        search()
                .andExpect(jsonPath("$.content", hasSize(20)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(2));
        search("page", "1")
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(25));
    }

    @Test
    void pageSizeMustBeBetween1And100AndPageNotNegative() throws Exception {
        fixtures.job().insert();

        search("size", "1").andExpect(status().isOk());
        search("size", "100").andExpect(status().isOk()).andExpect(jsonPath("$.size").value(100));

        search("size", "0")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("size"));
        search("size", "101")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("size"));
        search("page", "-1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("page"));
        search("size", "abc").andExpect(status().isBadRequest());
    }

    @Test
    void aPageFarBeyondTheDataIsEmptyAndAnAbsurdPageNumberIsRejectedRatherThanFailing() throws Exception {
        fixtures.jobs(3, ROLE_BACKEND, LocalDate.of(2026, 6, 1));

        search("page", "5000", "size", "100")
                .andExpect(matches())
                .andExpect(jsonPath("$.page").value(5000))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(1));
        // page * size no longer fits the int offset of the SQL LIMIT clause.
        search("page", String.valueOf(Integer.MAX_VALUE), "size", "100")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("page"));
    }

    @Test
    void aPageCostsTheSameNumberOfStatementsHoweverManyRowsItHolds() throws Exception {
        fixtures.jobs(30, ROLE_BACKEND, LocalDate.of(2026, 6, 1), SKILL_JAVA, SKILL_SPRING_BOOT, SKILL_MYSQL);

        sqlStatements.reset();
        search("keyword", "software", "size", "2").andExpect(jsonPath("$.content", hasSize(2)));
        long statementsForTwoRows = sqlStatements.count();

        sqlStatements.reset();
        search("keyword", "software", "size", "25").andExpect(jsonPath("$.content", hasSize(25)));
        long statementsForTwentyFiveRows = sqlStatements.count();

        // The skills named by the keyword, the page with role and company, the total count, and
        // the skills of the whole page.
        assertThat(statementsForTwoRows).isEqualTo(4);
        assertThat(statementsForTwentyFiveRows).isEqualTo(4);
    }

    /** @param namesAndValues query parameters as name, value, name, value, ...; MockMvc URL-encodes the values */
    private ResultActions search(String... namesAndValues) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/jobs").header(HttpHeaders.AUTHORIZATION, USER);
        for (int i = 0; i < namesAndValues.length; i += 2) {
            request.queryParam(namesAndValues[i], namesAndValues[i + 1]);
        }
        return mockMvc.perform(request);
    }

    /** The page holds exactly these postings, in this order. */
    private static ResultMatcher matches(long... expectedIds) {
        return JsonAssertions.jobIds("$.content", expectedIds);
    }
}
