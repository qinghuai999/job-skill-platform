package com.jobskill.job;

import static com.jobskill.job.support.JsonAssertions.ints;
import static com.jobskill.job.support.ReferenceData.ROLE_BACKEND;
import static com.jobskill.job.support.ReferenceData.ROLE_BUSINESS_ANALYST;
import static com.jobskill.job.support.ReferenceData.ROLE_CLOUD;
import static com.jobskill.job.support.ReferenceData.ROLE_CYBERSECURITY;
import static com.jobskill.job.support.ReferenceData.ROLE_DATA_ENGINEER;
import static com.jobskill.job.support.ReferenceData.ROLE_DATA_SCIENTIST;
import static com.jobskill.job.support.ReferenceData.ROLE_DEVOPS;
import static com.jobskill.job.support.ReferenceData.ROLE_FRONTEND;
import static com.jobskill.job.support.ReferenceData.ROLE_ML_ENGINEER;
import static com.jobskill.job.support.ReferenceData.ROLE_SOFTWARE_ENGINEER;
import static com.jobskill.job.support.ReferenceData.SKILL_AWS;
import static com.jobskill.job.support.ReferenceData.SKILL_JAVA;
import static com.jobskill.job.support.ReferenceData.SKILL_PYTHON;
import static com.jobskill.job.support.ReferenceData.SKILL_SQL;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobskill.job.support.IntegrationTest;
import com.jobskill.job.support.JobFixtures;
import com.jobskill.job.support.JwtTestSupport;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * The three dashboard rankings, computed from MySQL. "Today" is fixed at 2026-06-30 (see
 * {@code FixedClockConfiguration}): the current period is 1 to 30 June, the previous one 2 to 31 May.
 * Each test starts with an empty cache and calls an endpoint once, so nothing here is served from Redis.
 */
@IntegrationTest
class DashboardAnalyticsIntegrationTest {

    private static final String USER = JwtTestSupport.bearer(1, "USER");

    /** Days before today that fall inside the current and inside the previous period. */
    private static final int IN_CURRENT = 5;
    private static final int IN_PREVIOUS = 45;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JobFixtures fixtures;

    @BeforeEach
    void cleanUp() {
        fixtures.reset();
    }

    // ---------------------------------------------------------------- popular roles

    @Test
    void popularRolesCountAllPostingsRegardlessOfDateMostFirstTiesByName() throws Exception {
        fixtures.jobsPostedDaysAgo(2, ROLE_DATA_ENGINEER, IN_CURRENT);
        fixtures.jobs(3, ROLE_DATA_ENGINEER, LocalDate.of(2019, 1, 1));     // years old: still counts
        fixtures.jobsPostedDaysAgo(3, ROLE_DEVOPS, IN_PREVIOUS);
        fixtures.jobsPostedDaysAgo(2, ROLE_BACKEND, IN_CURRENT);
        fixtures.jobs(1, ROLE_BACKEND, LocalDate.of(2027, 1, 1));           // dated in the future: still counts
        fixtures.jobsPostedDaysAgo(1, ROLE_FRONTEND, IN_CURRENT);

        getJson("/api/roles/popular")
                .andExpect(status().isOk())
                // Backend Developer and DevOps Engineer both have 3 and are listed alphabetically.
                .andExpect(jsonPath("$[*].roleId",
                        contains(ints(ROLE_DATA_ENGINEER, ROLE_BACKEND, ROLE_DEVOPS, ROLE_FRONTEND))))
                .andExpect(jsonPath("$[*].jobCount", contains(5, 3, 3, 1)))
                .andExpect(jsonPath("$[0].roleName").value("Data Engineer"))
                .andExpect(jsonPath("$[1].roleName").value("Backend Developer"))
                .andExpect(jsonPath("$[2].roleName").value("DevOps Engineer"));
    }

    @Test
    void popularRolesIsLimitedToTheTopTen() throws Exception {
        long eleventhRole = fixtures.role("Quality Engineer");
        // Role ids 1..10 get 2..11 postings; the extra role gets one and is the one left out.
        for (long roleId = 1; roleId <= 10; roleId++) {
            fixtures.jobsPostedDaysAgo((int) roleId + 1, roleId, IN_CURRENT);
        }
        fixtures.jobsPostedDaysAgo(1, eleventhRole, IN_CURRENT);

        getJson("/api/roles/popular")
                .andExpect(jsonPath("$", hasSize(10)))
                .andExpect(jsonPath("$[*].roleId", contains(10, 9, 8, 7, 6, 5, 4, 3, 2, 1)))
                .andExpect(jsonPath("$[0].jobCount").value(11))
                .andExpect(jsonPath("$[9].jobCount").value(2));
    }

    @Test
    void rankingsAreEmptyArraysWhenThereAreNoPostings() throws Exception {
        getJson("/api/roles/popular").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        getJson("/api/roles/trending").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        getJson("/api/skills/popular").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    // ---------------------------------------------------------------- popular skills

    @Test
    void popularSkillsCountThePostingsRequiringEachSkillMostFirstTiesByName() throws Exception {
        fixtures.jobsPostedDaysAgo(3, ROLE_DATA_ENGINEER, IN_CURRENT, SKILL_PYTHON, SKILL_SQL);
        fixtures.jobsPostedDaysAgo(1, ROLE_DATA_SCIENTIST, 400, SKILL_PYTHON, SKILL_AWS);
        fixtures.jobsPostedDaysAgo(3, ROLE_BACKEND, IN_PREVIOUS, SKILL_JAVA);
        fixtures.jobsPostedDaysAgo(2, ROLE_BACKEND, IN_CURRENT);            // no skills: counts for nothing

        getJson("/api/skills/popular")
                .andExpect(status().isOk())
                // Java and SQL are both required by 3 postings and are listed alphabetically.
                .andExpect(jsonPath("$[*].skillName", contains("Python", "Java", "SQL", "AWS")))
                .andExpect(jsonPath("$[*].jobCount", contains(4, 3, 3, 1)))
                .andExpect(jsonPath("$[0].skillId").value(SKILL_PYTHON))
                .andExpect(jsonPath("$[0].category").value("PROGRAMMING_LANGUAGE"))
                .andExpect(jsonPath("$[3].skillId").value(SKILL_AWS))
                .andExpect(jsonPath("$[3].category").value("CLOUD"));
    }

    @Test
    void popularSkillsIsLimitedToTheTopTen() throws Exception {
        // Posting n requires skills n..11, so skill id k is required by exactly k postings.
        for (int posting = 1; posting <= 11; posting++) {
            long[] skillIds = new long[11 - posting + 1];
            for (int i = 0; i < skillIds.length; i++) {
                skillIds[i] = posting + i;
            }
            fixtures.job().skills(skillIds).insert();
        }

        getJson("/api/skills/popular")
                .andExpect(jsonPath("$", hasSize(10)))
                .andExpect(jsonPath("$[*].skillId", contains(11, 10, 9, 8, 7, 6, 5, 4, 3, 2)))
                .andExpect(jsonPath("$[0].jobCount").value(11))
                .andExpect(jsonPath("$[9].jobCount").value(2));
    }

    // ---------------------------------------------------------------- trending roles

    @Test
    void trendingCountsEachPeriodInclusiveOfItsFirstAndLastDay() throws Exception {
        // One posting on each edge of each period ...
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, 0);     // today:      last day of the current period
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, 29);    // today - 29: first day of the current period
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, 30);    // today - 30: last day of the previous period
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, 59);    // today - 59: first day of the previous period
        // ... and one just outside on either side, which belongs to neither.
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, 60);
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, -1);    // tomorrow

        getJson("/api/roles/trending")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].roleId").value(ROLE_BACKEND))
                .andExpect(jsonPath("$[0].roleName").value("Backend Developer"))
                .andExpect(jsonPath("$[0].currentCount").value(2))
                .andExpect(jsonPath("$[0].previousCount").value(2))
                .andExpect(jsonPath("$[0].growthRate").value(0.0))
                .andExpect(jsonPath("$[0].isNew").value(false));
    }

    @Test
    void trendingOmitsRolesWithNoPostingsInEitherPeriod() throws Exception {
        fixtures.jobsPostedDaysAgo(4, ROLE_FRONTEND, 60);       // the day before the previous period starts
        fixtures.jobsPostedDaysAgo(2, ROLE_FRONTEND, -1);       // tomorrow
        fixtures.jobs(3, ROLE_CYBERSECURITY, LocalDate.of(2025, 6, 15));    // same days, a year earlier
        fixtures.jobsPostedDaysAgo(1, ROLE_BACKEND, IN_CURRENT);

        getJson("/api/roles/trending")
                .andExpect(jsonPath("$[*].roleId", contains(ints(ROLE_BACKEND))));
    }

    @Test
    void trendingListsNewRolesFirstThenTheOthersByGrowthRate() throws Exception {
        periods(ROLE_DATA_ENGINEER, 5, 3);          // +2/3  ->  0.6667 (rounded up)
        periods(ROLE_DATA_SCIENTIST, 4, 3);         // +1/3  ->  0.3333 (rounded down)
        periods(ROLE_BACKEND, 2, 2);                // unchanged
        periods(ROLE_DEVOPS, 1, 4);                 // -3/4
        periods(ROLE_CLOUD, 0, 2);                  // gone  -> -1
        periods(ROLE_SOFTWARE_ENGINEER, 2, 0);      // new
        periods(ROLE_ML_ENGINEER, 5, 0);            // new, more postings than the other new role

        getJson("/api/roles/trending")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].roleId", contains(ints(
                        ROLE_ML_ENGINEER, ROLE_SOFTWARE_ENGINEER,
                        ROLE_DATA_ENGINEER, ROLE_DATA_SCIENTIST, ROLE_BACKEND, ROLE_DEVOPS, ROLE_CLOUD))))
                .andExpect(jsonPath("$[*].currentCount", contains(5, 2, 5, 4, 2, 1, 0)))
                .andExpect(jsonPath("$[*].previousCount", contains(0, 0, 3, 3, 2, 4, 2)))
                .andExpect(jsonPath("$[*].isNew", contains(true, true, false, false, false, false, false)))
                // A new role has no rate: the property is present and null, not missing and not 0.
                .andExpect(jsonPath("$[0].growthRate").value((Object) null))
                .andExpect(jsonPath("$[1].growthRate").value((Object) null))
                .andExpect(jsonPath("$[2].growthRate").value(0.6667))
                .andExpect(jsonPath("$[3].growthRate").value(0.3333))
                .andExpect(jsonPath("$[4].growthRate").value(0.0))
                .andExpect(jsonPath("$[5].growthRate").value(-0.75))
                .andExpect(jsonPath("$[6].growthRate").value(-1.0))
                .andExpect(jsonPath("$[0].roleName").value("Machine Learning Engineer"));
    }

    @Test
    void trendingBreaksTiesByCurrentVolumeAndThenByName() throws Exception {
        periods(ROLE_CLOUD, 3, 0);                  // new, same volume as Business Analyst
        periods(ROLE_BUSINESS_ANALYST, 3, 0);
        periods(ROLE_BACKEND, 2, 1);                // +100%, like Frontend Developer but with fewer postings
        periods(ROLE_FRONTEND, 4, 2);
        periods(ROLE_DEVOPS, 2, 1);                 // +100% with the same volume as Backend Developer

        getJson("/api/roles/trending")
                .andExpect(jsonPath("$[*].roleName", contains(
                        "Business Analyst", "Cloud Engineer",
                        "Frontend Developer", "Backend Developer", "DevOps Engineer")));
    }

    @Test
    void trendingIsLimitedToTenRoles() throws Exception {
        long eleventhRole = fixtures.role("Quality Engineer");
        // Eleven new roles; the extra one has the fewest postings and is the one left out.
        for (long roleId = 1; roleId <= 10; roleId++) {
            periods(roleId, (int) roleId + 1, 0);
        }
        periods(eleventhRole, 1, 0);

        getJson("/api/roles/trending")
                .andExpect(jsonPath("$", hasSize(10)))
                .andExpect(jsonPath("$[*].roleId", contains(10, 9, 8, 7, 6, 5, 4, 3, 2, 1)));
    }

    /** Gives the role that many postings in the current and in the previous period. */
    private void periods(long roleId, int currentCount, int previousCount) {
        fixtures.jobsPostedDaysAgo(currentCount, roleId, IN_CURRENT);
        fixtures.jobsPostedDaysAgo(previousCount, roleId, IN_PREVIOUS);
    }

    private ResultActions getJson(String path) throws Exception {
        return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, USER));
    }
}
