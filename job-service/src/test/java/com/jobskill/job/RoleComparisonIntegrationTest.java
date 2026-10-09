package com.jobskill.job;

import static com.jobskill.job.support.ReferenceData.ROLE_BACKEND;
import static com.jobskill.job.support.ReferenceData.ROLE_BUSINESS_ANALYST;
import static com.jobskill.job.support.ReferenceData.ROLE_DATA_ENGINEER;
import static com.jobskill.job.support.ReferenceData.ROLE_FRONTEND;
import static com.jobskill.job.support.ReferenceData.SKILL_AWS;
import static com.jobskill.job.support.ReferenceData.SKILL_DOCKER;
import static com.jobskill.job.support.ReferenceData.SKILL_JAVA;
import static com.jobskill.job.support.ReferenceData.SKILL_MYSQL;
import static com.jobskill.job.support.ReferenceData.SKILL_PYTHON;
import static com.jobskill.job.support.ReferenceData.SKILL_SPRING_BOOT;
import static com.jobskill.job.support.ReferenceData.SKILL_SQL;
import static com.jobskill.job.support.ReferenceData.UNKNOWN_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobskill.job.support.IntegrationTest;
import com.jobskill.job.support.JobFixtures;
import com.jobskill.job.support.JwtTestSupport;
import com.jobskill.job.support.SqlStatementCounter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** {@code GET /api/roles/compare}. "Today" is fixed at 2026-06-30, see {@code FixedClockConfiguration}. */
@IntegrationTest
class RoleComparisonIntegrationTest {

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
    void comparesJobCountAverageSalaryGrowthAndTopSkillsOfTwoRoles() throws Exception {
        insertBackendPostings();
        // Data Engineer: a single posting, today, without a salary.
        fixtures.job().role(ROLE_DATA_ENGINEER).postedDaysAgo(0).skills(SKILL_SQL, SKILL_PYTHON).insert();
        // Another role's postings must not leak into either side.
        fixtures.job().role(ROLE_FRONTEND).salary("500000", "600000").postedDaysAgo(1).skills(SKILL_JAVA).insert();

        compare(ROLE_BACKEND + "," + ROLE_DATA_ENGINEER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", hasSize(2)))

                .andExpect(jsonPath("$.roles[0].roleId").value(ROLE_BACKEND))
                .andExpect(jsonPath("$.roles[0].roleName").value("Backend Developer"))
                .andExpect(jsonPath("$.roles[0].jobCount").value(6))
                // Mean of the midpoints 110000, 95000 and 70000.525 = 91666.8416..., two decimals.
                // The postings with one bound or none do not pull the average down.
                .andExpect(jsonPath("$.roles[0].averageSalary").value(91666.84))
                .andExpect(jsonPath("$.roles[0].currentCount").value(3))
                .andExpect(jsonPath("$.roles[0].previousCount").value(2))
                .andExpect(jsonPath("$.roles[0].growthRate").value(0.5))
                .andExpect(jsonPath("$.roles[0].isNew").value(false))
                // Java 4; AWS and Spring Boot 2 each, alphabetical; Docker and MySQL (1 each) do not make it.
                .andExpect(jsonPath("$.roles[0].topSkills[*].skillName", contains("Java", "AWS", "Spring Boot")))
                .andExpect(jsonPath("$.roles[0].topSkills[*].jobCount", contains(4, 2, 2)))
                .andExpect(jsonPath("$.roles[0].topSkills[0].skillId").value(SKILL_JAVA))

                .andExpect(jsonPath("$.roles[1].roleId").value(ROLE_DATA_ENGINEER))
                .andExpect(jsonPath("$.roles[1].roleName").value("Data Engineer"))
                .andExpect(jsonPath("$.roles[1].jobCount").value(1))
                .andExpect(jsonPath("$.roles[1].averageSalary").value((Object) null))
                .andExpect(jsonPath("$.roles[1].currentCount").value(1))
                .andExpect(jsonPath("$.roles[1].previousCount").value(0))
                .andExpect(jsonPath("$.roles[1].growthRate").value((Object) null))
                .andExpect(jsonPath("$.roles[1].isNew").value(true))
                .andExpect(jsonPath("$.roles[1].topSkills[*].skillName", contains("Python", "SQL")))
                .andExpect(jsonPath("$.roles[1].topSkills[*].jobCount", contains(1, 1)));
    }

    @Test
    void rolesAreReturnedInTheOrderRequested() throws Exception {
        insertBackendPostings();

        compare(ROLE_DATA_ENGINEER + "," + ROLE_BACKEND)
                .andExpect(jsonPath("$.roles[*].roleId", contains((int) ROLE_DATA_ENGINEER, (int) ROLE_BACKEND)))
                .andExpect(jsonPath("$.roles[1].jobCount").value(6));
    }

    @Test
    void aRoleWithoutAnyPostingHasZeroCountsNoAverageNoGrowthAndNoSkills() throws Exception {
        insertBackendPostings();

        compare(ROLE_BUSINESS_ANALYST + "," + ROLE_BACKEND)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0].roleId").value(ROLE_BUSINESS_ANALYST))
                .andExpect(jsonPath("$.roles[0].roleName").value("Business Analyst"))
                .andExpect(jsonPath("$.roles[0].jobCount").value(0))
                .andExpect(jsonPath("$.roles[0].averageSalary").value((Object) null))
                .andExpect(jsonPath("$.roles[0].currentCount").value(0))
                .andExpect(jsonPath("$.roles[0].previousCount").value(0))
                .andExpect(jsonPath("$.roles[0].growthRate").value((Object) null))
                .andExpect(jsonPath("$.roles[0].isNew").value(false))
                .andExpect(jsonPath("$.roles[0].topSkills", hasSize(0)));
    }

    @Test
    void growthUsesTheSamePeriodBoundariesAsTrending() throws Exception {
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, 0);     // current period: today ...
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, 29);    // ... back to today - 29
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, 30);    // previous period: today - 30 ...
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, 59);    // ... back to today - 59
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, 60);    // neither
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, -1);    // neither (tomorrow)
        fixtures.jobsPostedDaysAgo(3, ROLE_FRONTEND, 30);
        fixtures.jobsPostedDaysAgo(2, ROLE_FRONTEND, 29);

        compare(ROLE_BACKEND + "," + ROLE_FRONTEND)
                .andExpect(jsonPath("$.roles[0].jobCount").value(6))
                .andExpect(jsonPath("$.roles[0].currentCount").value(2))
                .andExpect(jsonPath("$.roles[0].previousCount").value(2))
                .andExpect(jsonPath("$.roles[0].growthRate").value(0.0))
                .andExpect(jsonPath("$.roles[1].currentCount").value(2))
                .andExpect(jsonPath("$.roles[1].previousCount").value(3))
                // -1/3, four decimals.
                .andExpect(jsonPath("$.roles[1].growthRate").value(-0.3333));
    }

    @Test
    void averageSalaryIsRoundedHalfUpToTwoDecimals() throws Exception {
        // Midpoints 100000.00 and 100000.01: the mean is exactly 100000.005.
        fixtures.job().role(ROLE_BACKEND).salary("100000.00", "100000.00").insert();
        fixtures.job().role(ROLE_BACKEND).salary("100000.00", "100000.02").insert();
        // A single posting: the average is its midpoint.
        fixtures.job().role(ROLE_FRONTEND).salary("80000", "95000").insert();

        compare(ROLE_BACKEND + "," + ROLE_FRONTEND)
                .andExpect(jsonPath("$.roles[0].averageSalary").value(100000.01))
                .andExpect(jsonPath("$.roles[1].averageSalary").value(87500.0));
    }

    @Test
    void anythingButExactlyTwoDifferentIdsIsABadRequest() throws Exception {
        for (String ids : new String[] {"1", "1,1", "1,2,3", "", "1,", "a,b", "1,two"}) {
            compare(ids)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.path").value("/api/roles/compare"));
        }
        mockMvc.perform(get("/api/roles/compare").header(HttpHeaders.AUTHORIZATION, USER))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void anUnknownRoleIdIsNotFound() throws Exception {
        compare(ROLE_BACKEND + "," + UNKNOWN_ID)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("ROLE_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Job role " + UNKNOWN_ID + " does not exist"));
        compare(UNKNOWN_ID + "," + ROLE_BACKEND)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("ROLE_NOT_FOUND"));
    }

    @Test
    void theComparisonIssuesFourStatementsWhateverTheVolume() throws Exception {
        fixtures.jobsPostedDaysAgo(40, ROLE_BACKEND, 3, SKILL_JAVA, SKILL_AWS, SKILL_MYSQL, SKILL_DOCKER);
        fixtures.jobsPostedDaysAgo(25, ROLE_DATA_ENGINEER, 40, SKILL_PYTHON, SKILL_SQL);

        sqlStatements.reset();
        compare(ROLE_BACKEND + "," + ROLE_DATA_ENGINEER).andExpect(status().isOk());

        // The two roles, their statistics, and the top skills of each role.
        assertThat(sqlStatements.count()).isEqualTo(4);
    }

    /**
     * Six Backend Developer postings: three in the current period, two in the previous one and one
     * older; three with both salary bounds, two with one bound and one with none.
     */
    private void insertBackendPostings() {
        fixtures.job().role(ROLE_BACKEND).salary("100000", "120000").postedDaysAgo(0)
                .skills(SKILL_JAVA, SKILL_SPRING_BOOT, SKILL_MYSQL).insert();
        fixtures.job().role(ROLE_BACKEND).salary("90000", "100000").postedDaysAgo(40)
                .skills(SKILL_JAVA, SKILL_SPRING_BOOT).insert();
        fixtures.job().role(ROLE_BACKEND).salary("80000", null).postedDaysAgo(100)
                .skills(SKILL_JAVA, SKILL_AWS).insert();
        fixtures.job().role(ROLE_BACKEND).postedDaysAgo(10)
                .skills(SKILL_JAVA, SKILL_DOCKER, SKILL_AWS).insert();
        fixtures.job().role(ROLE_BACKEND).salary("70000.50", "70000.55").postedDaysAgo(29).insert();
        fixtures.job().role(ROLE_BACKEND).salary(null, "200000").postedDaysAgo(59).insert();
    }

    private ResultActions compare(String ids) throws Exception {
        return mockMvc.perform(get("/api/roles/compare").queryParam("ids", ids)
                .header(HttpHeaders.AUTHORIZATION, USER));
    }
}
