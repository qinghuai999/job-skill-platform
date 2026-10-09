package com.jobskill.job;

import static com.jobskill.job.support.ReferenceData.ROLE_BACKEND;
import static com.jobskill.job.support.ReferenceData.ROLE_DATA_ENGINEER;
import static com.jobskill.job.support.ReferenceData.SKILL_JAVA;
import static com.jobskill.job.support.ReferenceData.SKILL_PYTHON;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.jobskill.job.config.CacheNames;
import com.jobskill.job.dto.response.PopularRoleResponse;
import com.jobskill.job.dto.response.PopularSkillResponse;
import com.jobskill.job.dto.response.TrendingRoleResponse;
import com.jobskill.job.entity.SkillCategory;
import com.jobskill.job.support.IntegrationTest;
import com.jobskill.job.support.JobChangeFailureInjector;
import com.jobskill.job.support.JobFixtures;
import com.jobskill.job.support.JobRequestBody;
import com.jobskill.job.support.JwtTestSupport;
import com.jobskill.job.support.SqlStatementCounter;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The Redis cache in front of the three dashboard endpoints, against a real Redis.
 * What happens when Redis is not there is covered by {@link RedisUnavailableIntegrationTest}.
 */
@IntegrationTest
class DashboardCacheIntegrationTest {

    private static final String USER = JwtTestSupport.bearer(1, "USER");
    private static final String ADMIN = JwtTestSupport.bearer(99, "ADMIN");

    private static final String POPULAR_ROLES = "/api/roles/popular";
    private static final String TRENDING_ROLES = "/api/roles/trending";
    private static final String POPULAR_SKILLS = "/api/skills/popular";

    private static final List<String> KEYS =
            List.of("dashboard:popular-roles", "dashboard:trending-roles", "dashboard:popular-skills");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JobFixtures fixtures;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private SqlStatementCounter sqlStatements;

    @Autowired
    private JobChangeFailureInjector failureInjector;

    @BeforeEach
    void cleanUp() {
        fixtures.reset();
    }

    @AfterEach
    void disarm() {
        failureInjector.disarm();
    }

    @Test
    void theSecondCallIsAnsweredFromRedisWithoutTouchingMySql() throws Exception {
        fixtures.jobsPostedDaysAgo(2, ROLE_BACKEND, 5, SKILL_JAVA);
        String popularRoles = body(POPULAR_ROLES);
        String trendingRoles = body(TRENDING_ROLES);
        String popularSkills = body(POPULAR_SKILLS);
        assertThat(JsonPath.<Integer>read(popularRoles, "$[0].jobCount")).isEqualTo(2);
        assertThat(JsonPath.<Integer>read(trendingRoles, "$[0].currentCount")).isEqualTo(2);
        assertThat(JsonPath.<Integer>read(popularSkills, "$[0].jobCount")).isEqualTo(2);

        // Change the data behind the service's back: SQL does not evict anything.
        fixtures.jobsPostedDaysAgo(3, ROLE_BACKEND, 5, SKILL_JAVA);

        sqlStatements.reset();
        // Still the old figures, byte for byte the same response ...
        assertThat(body(POPULAR_ROLES)).isEqualTo(popularRoles);
        assertThat(body(TRENDING_ROLES)).isEqualTo(trendingRoles);
        assertThat(body(POPULAR_SKILLS)).isEqualTo(popularSkills);
        // ... and not a single statement was sent to MySQL to produce them.
        assertThat(sqlStatements.count()).isZero();

        // Once the entries are gone the endpoints catch up with MySQL.
        redis.delete(KEYS);
        assertThat(JsonPath.<Integer>read(body(POPULAR_ROLES), "$[0].jobCount")).isEqualTo(5);
        assertThat(JsonPath.<Integer>read(body(TRENDING_ROLES), "$[0].currentCount")).isEqualTo(5);
        assertThat(JsonPath.<Integer>read(body(POPULAR_SKILLS), "$[0].jobCount")).isEqualTo(5);
    }

    @Test
    void resultsAreStoredAsJsonUnderTheDocumentedKeysWithAFiveMinuteTtl() throws Exception {
        fixtures.jobsPostedDaysAgo(2, ROLE_BACKEND, 5, SKILL_JAVA);
        assertThat(redis.keys("*")).isEmpty();

        body(POPULAR_ROLES);
        body(TRENDING_ROLES);
        body(POPULAR_SKILLS);

        // Exactly these three keys and nothing else: no prefix, no lock or bookkeeping keys.
        assertThat(redis.keys("*")).containsExactlyInAnyOrderElementsOf(KEYS);

        String popularRoles = redis.opsForValue().get("dashboard:popular-roles");
        assertThat(JsonPath.<Integer>read(popularRoles, "$.length()")).isEqualTo(1);
        assertThat(JsonPath.<Integer>read(popularRoles, "$[0].roleId")).isEqualTo((int) ROLE_BACKEND);
        assertThat(JsonPath.<String>read(popularRoles, "$[0].roleName")).isEqualTo("Backend Developer");
        assertThat(JsonPath.<Integer>read(popularRoles, "$[0].jobCount")).isEqualTo(2);

        String trendingRoles = redis.opsForValue().get("dashboard:trending-roles");
        assertThat(JsonPath.<Boolean>read(trendingRoles, "$[0].isNew")).isTrue();
        assertThat(JsonPath.<Object>read(trendingRoles, "$[0].growthRate")).isNull();

        String popularSkills = redis.opsForValue().get("dashboard:popular-skills");
        assertThat(JsonPath.<String>read(popularSkills, "$[0].skillName")).isEqualTo("Java");
        // Enums are cached by name, like in the API, not by ordinal or database code.
        assertThat(JsonPath.<String>read(popularSkills, "$[0].category")).isEqualTo("PROGRAMMING_LANGUAGE");

        for (String key : KEYS) {
            assertThat(redis.getExpire(key, TimeUnit.SECONDS)).as("TTL of %s", key).isBetween(290L, 300L);
        }
    }

    @Test
    void creatingAJobEvictsAllThreeEntriesSoTheDashboardIsCurrentImmediately() throws Exception {
        fixtures.jobsPostedDaysAgo(2, ROLE_BACKEND, 5, SKILL_JAVA);
        warmAllThreeCaches();

        mockMvc.perform(post("/api/jobs").header(HttpHeaders.AUTHORIZATION, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JobRequestBody.valid().with("roleId", ROLE_BACKEND).with("postedDate", "2026-06-28")
                                .with("skillIds", List.of(SKILL_JAVA)).json()))
                .andExpect(status().isCreated());

        assertThat(redis.keys("*")).isEmpty();
        assertThat(JsonPath.<Integer>read(body(POPULAR_ROLES), "$[0].jobCount")).isEqualTo(3);
        assertThat(JsonPath.<Integer>read(body(TRENDING_ROLES), "$[0].currentCount")).isEqualTo(3);
        assertThat(JsonPath.<Integer>read(body(POPULAR_SKILLS), "$[0].jobCount")).isEqualTo(3);
    }

    @Test
    void updatingAJobEvictsAllThreeEntries() throws Exception {
        long id = fixtures.job().role(ROLE_BACKEND).postedDaysAgo(5).skills(SKILL_JAVA).insert();
        warmAllThreeCaches();

        mockMvc.perform(put("/api/jobs/" + id).header(HttpHeaders.AUTHORIZATION, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JobRequestBody.valid().with("roleId", ROLE_DATA_ENGINEER)
                                .with("postedDate", "2026-06-28").with("skillIds", List.of(SKILL_PYTHON)).json()))
                .andExpect(status().isOk());

        assertThat(redis.keys("*")).isEmpty();
        assertThat(JsonPath.<String>read(body(POPULAR_ROLES), "$[0].roleName")).isEqualTo("Data Engineer");
        assertThat(JsonPath.<String>read(body(TRENDING_ROLES), "$[0].roleName")).isEqualTo("Data Engineer");
        assertThat(JsonPath.<String>read(body(POPULAR_SKILLS), "$[0].skillName")).isEqualTo("Python");
    }

    @Test
    void aWriteThatIsRejectedOrRolledBackEvictsNothing() throws Exception {
        fixtures.jobsPostedDaysAgo(2, ROLE_BACKEND, 5, SKILL_JAVA);
        warmAllThreeCaches();

        mockMvc.perform(post("/api/jobs").header(HttpHeaders.AUTHORIZATION, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JobRequestBody.valid().with("title", "").json()))
                .andExpect(status().isBadRequest());
        failureInjector.failNextJobChange();
        mockMvc.perform(post("/api/jobs").header(HttpHeaders.AUTHORIZATION, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JobRequestBody.valid().json()))
                .andExpect(status().isInternalServerError());

        // The data did not change, so the cached results are still right and stay.
        assertThat(redis.keys("*")).containsExactlyInAnyOrderElementsOf(KEYS);
    }

    /**
     * Records come back from Redis as records, equal to what went in. A generic JSON serializer
     * would return maps here and the endpoints would fail with a ClassCastException on the first hit.
     */
    @Test
    void cachedListsSurviveTheJsonRoundTripAsEqualDtos() {
        List<PopularRoleResponse> popularRoles = List.of(
                new PopularRoleResponse(1L, "Backend Developer", 1420),
                new PopularRoleResponse(3L, "Data Engineer", 1280));
        List<TrendingRoleResponse> trendingRoles = List.of(
                new TrendingRoleResponse(8L, "Machine Learning Engineer", 5, 0, null, true),
                new TrendingRoleResponse(3L, "Data Engineer", 236, 200, new BigDecimal("0.1800"), false),
                new TrendingRoleResponse(1L, "Backend Developer", 200, 200, new BigDecimal("0.0000"), false),
                new TrendingRoleResponse(6L, "Cloud Engineer", 0, 2, new BigDecimal("-1.0000"), false));
        List<PopularSkillResponse> popularSkills = List.of(
                new PopularSkillResponse(2L, "Python", SkillCategory.PROGRAMMING_LANGUAGE, 1830),
                new PopularSkillResponse(22L, "AWS", SkillCategory.CLOUD, 1420),
                new PopularSkillResponse(40L, "NLP", SkillCategory.AI_ML, 7));

        assertThat(roundTrip(CacheNames.POPULAR_ROLES, popularRoles))
                .isEqualTo(popularRoles).hasOnlyElementsOfType(PopularRoleResponse.class);
        // BigDecimal.equals is scale-sensitive: 0.1800 must not come back as 0.18.
        assertThat(roundTrip(CacheNames.TRENDING_ROLES, trendingRoles))
                .isEqualTo(trendingRoles).hasOnlyElementsOfType(TrendingRoleResponse.class);
        assertThat(roundTrip(CacheNames.POPULAR_SKILLS, popularSkills))
                .isEqualTo(popularSkills).hasOnlyElementsOfType(PopularSkillResponse.class);
        assertThat(roundTrip(CacheNames.POPULAR_ROLES, List.of())).isEmpty();
    }

    @Test
    void theEndpointsReadTheEntriesStoredUnderTheDocumentedKeys() throws Exception {
        // MySQL has no postings, so anything the endpoints return can only come from these entries.
        cacheManager.getCache(CacheNames.TRENDING_ROLES).put("dashboard:trending-roles", List.of(
                new TrendingRoleResponse(3L, "Data Engineer", 236, 200, new BigDecimal("0.1800"), false)));
        cacheManager.getCache(CacheNames.POPULAR_SKILLS).put("dashboard:popular-skills", List.of(
                new PopularSkillResponse(2L, "Python", SkillCategory.PROGRAMMING_LANGUAGE, 1830)));

        mockMvc.perform(get(TRENDING_ROLES).header(HttpHeaders.AUTHORIZATION, USER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].roleName").value("Data Engineer"))
                .andExpect(jsonPath("$[0].currentCount").value(236))
                .andExpect(jsonPath("$[0].growthRate").value(0.18))
                .andExpect(jsonPath("$[0].isNew").value(false));
        mockMvc.perform(get(POPULAR_SKILLS).header(HttpHeaders.AUTHORIZATION, USER))
                .andExpect(jsonPath("$[0].skillName").value("Python"))
                .andExpect(jsonPath("$[0].category").value("PROGRAMMING_LANGUAGE"))
                .andExpect(jsonPath("$[0].jobCount").value(1830));
    }

    @Test
    void anEntryThatCannotBeReadIsTreatedAsAMissAndReplaced() throws Exception {
        fixtures.jobsPostedDaysAgo(2, ROLE_BACKEND, 5, SKILL_JAVA);
        // For example left behind by a different version of the service.
        redis.opsForValue().set("dashboard:popular-roles", "{\"this is\": \"not a list of roles\"}");
        redis.opsForValue().set("dashboard:popular-skills", "not json at all");

        assertThat(JsonPath.<Integer>read(body(POPULAR_ROLES), "$[0].jobCount")).isEqualTo(2);
        assertThat(JsonPath.<String>read(body(POPULAR_SKILLS), "$[0].skillName")).isEqualTo("Java");

        assertThat(JsonPath.<Integer>read(redis.opsForValue().get("dashboard:popular-roles"), "$[0].jobCount"))
                .isEqualTo(2);
        assertThat(JsonPath.<String>read(redis.opsForValue().get("dashboard:popular-skills"), "$[0].skillName"))
                .isEqualTo("Java");
    }

    private void warmAllThreeCaches() throws Exception {
        body(POPULAR_ROLES);
        body(TRENDING_ROLES);
        body(POPULAR_SKILLS);
        assertThat(redis.keys("*")).containsExactlyInAnyOrderElementsOf(KEYS);
    }

    /** Stores the value through the cache abstraction (the configured serializer) and reads it back from Redis. */
    private List<?> roundTrip(String cacheName, List<?> value) {
        Cache cache = cacheManager.getCache(cacheName);
        cache.put(cacheName, value);
        return (List<?>) cache.get(cacheName).get();
    }

    private String body(String path) throws Exception {
        return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, USER))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }
}
