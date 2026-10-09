package com.jobskill.job;

import static com.jobskill.job.support.ReferenceData.ROLE_BACKEND;
import static com.jobskill.job.support.ReferenceData.ROLE_DATA_ENGINEER;
import static com.jobskill.job.support.ReferenceData.SKILL_AWS;
import static com.jobskill.job.support.ReferenceData.SKILL_JAVA;
import static com.jobskill.job.support.ReferenceData.SKILL_MYSQL;
import static com.jobskill.job.support.ReferenceData.SKILL_PYTHON;
import static com.jobskill.job.support.ReferenceData.SKILL_SPRING_BOOT;
import static com.jobskill.job.support.ReferenceData.SKILL_SQL;
import static com.jobskill.job.support.ReferenceData.UNKNOWN_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.jobskill.job.entity.EmploymentType;
import com.jobskill.job.support.IntegrationTest;
import com.jobskill.job.support.JobChangeFailureInjector;
import com.jobskill.job.support.JobFixtures;
import com.jobskill.job.support.JobRequestBody;
import com.jobskill.job.support.JwtTestSupport;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** {@code POST /api/jobs} and {@code PUT /api/jobs/{id}}: what is written, what is rejected, what is rolled back. */
@IntegrationTest
class JobWriteIntegrationTest {

    private static final String ADMIN = JwtTestSupport.bearer(99, "ADMIN");
    private static final String USER = JwtTestSupport.bearer(1, "USER");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JobFixtures fixtures;

    @Autowired
    private JobChangeFailureInjector failureInjector;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanUp() {
        fixtures.reset();
    }

    @AfterEach
    void disarm() {
        failureInjector.disarm();
    }

    // ---------------------------------------------------------------- create

    @Test
    void createPersistsThePostingItsSkillLinksAndTheNewCompany() throws Exception {
        String body = JobRequestBody.valid()
                .with("roleId", ROLE_DATA_ENGINEER)
                .with("title", "  Data Platform Engineer ")
                .with("companyName", "  Hooli Pty Ltd  ")
                .with("location", "Perth")
                .with("salaryMin", 120000)
                .with("salaryMax", 150000.50)
                .with("employmentType", "CONTRACT")
                .with("postedDate", "2026-10-01")
                .with("description", "Run the lakehouse.")
                // Sent unordered and with a duplicate, which is ignored.
                .with("skillIds", List.of(SKILL_SQL, SKILL_PYTHON, SKILL_AWS, SKILL_PYTHON))
                .json();

        String response = create(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Data Platform Engineer"))
                .andExpect(jsonPath("$.roleId").value(ROLE_DATA_ENGINEER))
                .andExpect(jsonPath("$.roleName").value("Data Engineer"))
                .andExpect(jsonPath("$.companyName").value("Hooli Pty Ltd"))
                .andExpect(jsonPath("$.location").value("Perth"))
                .andExpect(jsonPath("$.salaryMin").value(120000.0))
                .andExpect(jsonPath("$.salaryMax").value(150000.5))
                .andExpect(jsonPath("$.employmentType").value("CONTRACT"))
                .andExpect(jsonPath("$.postedDate").value("2026-10-01"))
                .andExpect(jsonPath("$.description").value("Run the lakehouse."))
                .andExpect(jsonPath("$.skills[*].name", contains("AWS", "Python", "SQL")))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(response, "$.id")).longValue();
        long companyId = ((Number) JsonPath.read(response, "$.companyId")).longValue();

        // The row as MySQL holds it: the enum as its documented code, the date as the day that was sent.
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT role_id, title, company_id, location, CAST(salary_min AS CHAR) AS salary_min,
                       CAST(salary_max AS CHAR) AS salary_max, employment_type,
                       DATE_FORMAT(posted_date, '%Y-%m-%d') AS posted_date, description
                FROM job_postings WHERE id = ?
                """, id);
        assertThat(row.get("role_id")).isEqualTo(ROLE_DATA_ENGINEER);
        assertThat(row.get("title")).isEqualTo("Data Platform Engineer");
        assertThat(row.get("company_id")).isEqualTo(companyId);
        assertThat(row.get("location")).isEqualTo("Perth");
        assertThat(row.get("salary_min")).isEqualTo("120000.00");
        assertThat(row.get("salary_max")).isEqualTo("150000.50");
        assertThat(((Number) row.get("employment_type")).intValue()).isEqualTo(EmploymentType.CONTRACT.code());
        assertThat(row.get("posted_date")).isEqualTo("2026-10-01");
        assertThat(row.get("description")).isEqualTo("Run the lakehouse.");

        assertThat(fixtures.skillIdsOf(id)).containsExactly(SKILL_PYTHON, SKILL_SQL, SKILL_AWS);
        assertThat(jdbc.queryForObject("SELECT name FROM companies WHERE id = ?", String.class, companyId))
                .isEqualTo("Hooli Pty Ltd");
        assertThat(fixtures.countJobs()).isEqualTo(1);
        assertThat(fixtures.countCompanies()).isEqualTo(1);

        // And it is readable through the API exactly as it was returned.
        mockMvc.perform(get("/api/jobs/" + id).header(HttpHeaders.AUTHORIZATION, USER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Data Platform Engineer"))
                .andExpect(jsonPath("$.postedDate").value("2026-10-01"))
                .andExpect(jsonPath("$.skills[*].name", contains("AWS", "Python", "SQL")));
    }

    @Test
    void createReusesAnExistingCompanyIgnoringCaseAndSurroundingWhitespace() throws Exception {
        long existing = fixtures.company("Acme Systems");

        create(JobRequestBody.valid().with("companyName", "  acme SYSTEMS ").json())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.companyId").value(existing))
                // The stored spelling wins over the one typed in the form.
                .andExpect(jsonPath("$.companyName").value("Acme Systems"));

        assertThat(fixtures.countCompanies()).isEqualTo(1);
    }

    @Test
    void createAcceptsAJobWithoutSalaryDescriptionOrSkills() throws Exception {
        create(JobRequestBody.valid()
                .without("salaryMin").without("salaryMax").without("description")
                .with("skillIds", List.of()).json())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.salaryMin").value((Object) null))
                .andExpect(jsonPath("$.salaryMax").value((Object) null))
                .andExpect(jsonPath("$.description").value((Object) null))
                .andExpect(jsonPath("$.skills", hasSize(0)));

        assertThat(fixtures.countSkillLinks()).isZero();
    }

    @Test
    void createAcceptsEqualSalaryBoundsAndASingleBound() throws Exception {
        create(JobRequestBody.valid().with("salaryMin", 90000).with("salaryMax", 90000).json())
                .andExpect(status().isCreated());
        create(JobRequestBody.valid().with("salaryMin", 90000).without("salaryMax").json())
                .andExpect(status().isCreated());
        create(JobRequestBody.valid().without("salaryMin").with("salaryMax", 0).json())
                .andExpect(status().isCreated());
    }

    @Test
    void createWithAnUnknownSkillIdIsRejectedAndPersistsNothing() throws Exception {
        create(JobRequestBody.valid()
                .with("companyName", "Brand New Company")
                .with("skillIds", List.of(SKILL_JAVA, UNKNOWN_ID)).json())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message", containsString(String.valueOf(UNKNOWN_ID))))
                .andExpect(jsonPath("$.path").value("/api/jobs"));

        assertNothingPersisted();
    }

    @Test
    void createWithAnUnknownRoleIdIsRejectedAndPersistsNothing() throws Exception {
        create(JobRequestBody.valid().with("companyName", "Brand New Company").with("roleId", UNKNOWN_ID).json())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message", containsString("roleId")));

        assertNothingPersisted();
    }

    /**
     * The rollback test proper. Invalid references are rejected before anything is written, so they
     * cannot show that the transaction works. Here the company, the posting and three skill links
     * have all been inserted when the last step of the service method fails.
     */
    @Test
    void aFailureAtTheEndOfCreateRollsBackTheCompanyThePostingAndTheSkillLinks() throws Exception {
        failureInjector.failNextJobChange();

        create(JobRequestBody.valid()
                .with("companyName", "Brand New Company")
                .with("skillIds", List.of(SKILL_JAVA, SKILL_SPRING_BOOT, SKILL_MYSQL)).json())
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("INTERNAL_ERROR"))
                // The cause is logged, never returned.
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"));

        assertNothingPersisted();

        // The same request succeeds once the fault is gone: nothing half-written is in the way.
        create(JobRequestBody.valid().with("companyName", "Brand New Company").json())
                .andExpect(status().isCreated());
        assertThat(fixtures.countCompanies()).isEqualTo(1);
    }

    @Test
    void createRejectsInvalidFieldsWithFieldErrors() throws Exception {
        assertFieldError(JobRequestBody.valid().with("title", "   "), "title");
        assertFieldError(JobRequestBody.valid().without("title"), "title");
        assertFieldError(JobRequestBody.valid().with("title", "x".repeat(201)), "title");
        assertFieldError(JobRequestBody.valid().with("companyName", ""), "companyName");
        assertFieldError(JobRequestBody.valid().with("companyName", "x".repeat(201)), "companyName");
        assertFieldError(JobRequestBody.valid().with("location", " "), "location");
        assertFieldError(JobRequestBody.valid().with("location", "x".repeat(151)), "location");
        assertFieldError(JobRequestBody.valid().without("roleId"), "roleId");
        assertFieldError(JobRequestBody.valid().with("salaryMin", -1), "salaryMin");
        assertFieldError(JobRequestBody.valid().with("salaryMax", -0.01), "salaryMax");
        // More than DECIMAL(12,2) can hold, and more decimals than it keeps.
        assertFieldError(JobRequestBody.valid().with("salaryMin", 1).with("salaryMax", 10_000_000_000L), "salaryMax");
        assertFieldError(JobRequestBody.valid().with("salaryMin", 100000.123), "salaryMin");
        assertFieldError(JobRequestBody.valid().without("employmentType"), "employmentType");
        assertFieldError(JobRequestBody.valid().without("postedDate"), "postedDate");
        assertFieldError(JobRequestBody.valid().with("postedDate", null), "postedDate");
        assertFieldError(JobRequestBody.valid().with("description", "x".repeat(10001)), "description");
        assertFieldError(JobRequestBody.valid().without("skillIds"), "skillIds");
        assertFieldError(JobRequestBody.valid().with("skillIds", Arrays.asList(SKILL_JAVA, null)), "skillIds[1]");

        assertNothingPersisted();
    }

    @Test
    void createRejectsSalaryMaxBelowSalaryMinAsAFieldErrorOnSalaryMax() throws Exception {
        create(JobRequestBody.valid().with("salaryMin", 140000).with("salaryMax", 139999.99).json())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("salaryMax"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must be greater than or equal to salaryMin"));

        assertNothingPersisted();
    }

    @Test
    void createRejectsValuesThatCannotBeParsed() throws Exception {
        // An enum name that does not exist, the stored code instead of the name, and impossible dates.
        assertBadRequest(JobRequestBody.valid().with("employmentType", "FULLTIME").json());
        assertBadRequest(JobRequestBody.valid().with("employmentType", "full_time").json());
        assertBadRequest(JobRequestBody.valid().with("employmentType", 0).json());
        assertBadRequest(JobRequestBody.valid().with("postedDate", "01/10/2026").json());
        assertBadRequest(JobRequestBody.valid().with("postedDate", "2026-02-30").json());
        assertBadRequest(JobRequestBody.valid().with("skillIds", "1,2").json());
        assertBadRequest("{ not json");
        assertBadRequest("");

        assertNothingPersisted();
    }

    @Test
    void createReportsEveryInvalidFieldAtOnce() throws Exception {
        create(JobRequestBody.valid().with("title", "").without("postedDate").with("salaryMin", -5).json())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request validation failed"))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("title")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("postedDate")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("salaryMin")));
    }

    // ---------------------------------------------------------------- update

    @Test
    void updateReplacesEveryFieldAndTheWholeSkillSet() throws Exception {
        long id = fixtures.job().role(ROLE_BACKEND).title("Backend Developer").company("Acme Systems")
                .location("Sydney").salary("100000", "120000").type(EmploymentType.FULL_TIME)
                .postedOn(LocalDate.of(2026, 5, 1)).description("Old description")
                .skills(SKILL_JAVA, SKILL_SPRING_BOOT, SKILL_MYSQL).insert();

        update(id, JobRequestBody.valid()
                .with("roleId", ROLE_DATA_ENGINEER)
                .with("title", "Data Engineer")
                .with("companyName", "Globex")
                .with("location", "Melbourne")
                .without("salaryMin")
                .without("salaryMax")
                .with("employmentType", "PART_TIME")
                .with("postedDate", "2026-06-02")
                .without("description")
                // Keeps MySQL, drops Java and Spring Boot, adds Python and SQL.
                .with("skillIds", List.of(SKILL_PYTHON, SKILL_MYSQL, SKILL_SQL)).json())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Data Engineer"))
                .andExpect(jsonPath("$.roleName").value("Data Engineer"))
                .andExpect(jsonPath("$.companyName").value("Globex"))
                .andExpect(jsonPath("$.location").value("Melbourne"))
                .andExpect(jsonPath("$.salaryMin").value((Object) null))
                .andExpect(jsonPath("$.salaryMax").value((Object) null))
                .andExpect(jsonPath("$.employmentType").value("PART_TIME"))
                .andExpect(jsonPath("$.postedDate").value("2026-06-02"))
                .andExpect(jsonPath("$.description").value((Object) null))
                .andExpect(jsonPath("$.skills[*].name", contains("MySQL", "Python", "SQL")));

        Map<String, Object> row = jdbc.queryForMap("""
                SELECT role_id, title, location, salary_min, salary_max, employment_type,
                       DATE_FORMAT(posted_date, '%Y-%m-%d') AS posted_date, description
                FROM job_postings WHERE id = ?
                """, id);
        assertThat(row.get("role_id")).isEqualTo(ROLE_DATA_ENGINEER);
        assertThat(row.get("title")).isEqualTo("Data Engineer");
        assertThat(row.get("location")).isEqualTo("Melbourne");
        assertThat(row.get("salary_min")).isNull();
        assertThat(row.get("salary_max")).isNull();
        assertThat(((Number) row.get("employment_type")).intValue()).isEqualTo(EmploymentType.PART_TIME.code());
        assertThat(row.get("posted_date")).isEqualTo("2026-06-02");
        assertThat(row.get("description")).isNull();
        assertThat(fixtures.skillIdsOf(id)).containsExactly(SKILL_PYTHON, SKILL_SQL, SKILL_MYSQL);
        assertThat(fixtures.countJobs()).isEqualTo(1);

        mockMvc.perform(get("/api/jobs/" + id).header(HttpHeaders.AUTHORIZATION, USER))
                .andExpect(jsonPath("$.title").value("Data Engineer"))
                .andExpect(jsonPath("$.skills[*].name", contains("MySQL", "Python", "SQL")));
    }

    @Test
    void updateWithAnEmptySkillListRemovesAllSkills() throws Exception {
        long id = fixtures.job().skills(SKILL_JAVA, SKILL_AWS).insert();

        update(id, JobRequestBody.valid().with("skillIds", List.of()).json())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills", hasSize(0)));

        assertThat(fixtures.skillIdsOf(id)).isEmpty();
    }

    @Test
    void updateOfAnUnknownJobIsNotFoundAndCreatesNothing() throws Exception {
        update(UNKNOWN_ID, JobRequestBody.valid().with("companyName", "Brand New Company").json())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("JOB_NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/jobs/" + UNKNOWN_ID));

        assertNothingPersisted();
    }

    @Test
    void rejectedUpdateLeavesTheJobAsItWas() throws Exception {
        long id = fixtures.job().title("Original title").company("Acme Systems")
                .skills(SKILL_JAVA, SKILL_SPRING_BOOT).insert();

        // Unknown skill, unknown role, and a body that fails field validation.
        update(id, JobRequestBody.valid().with("title", "Changed").with("companyName", "Brand New Company")
                .with("skillIds", List.of(SKILL_PYTHON, UNKNOWN_ID)).json())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        update(id, JobRequestBody.valid().with("title", "Changed").with("roleId", UNKNOWN_ID).json())
                .andExpect(status().isBadRequest());
        update(id, JobRequestBody.valid().with("title", "Changed").with("salaryMin", 2).with("salaryMax", 1).json())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("salaryMax"));

        assertOriginalJobIsIntact(id);
    }

    /** Counterpart of the create rollback test: the UPDATE, the DELETE of old links and the new INSERTs are undone. */
    @Test
    void aFailureAtTheEndOfUpdateRollsBackTheFieldsTheSkillLinksAndTheNewCompany() throws Exception {
        long id = fixtures.job().title("Original title").company("Acme Systems")
                .skills(SKILL_JAVA, SKILL_SPRING_BOOT).insert();
        failureInjector.failNextJobChange();

        update(id, JobRequestBody.valid().with("title", "Changed").with("companyName", "Brand New Company")
                .with("skillIds", List.of(SKILL_PYTHON, SKILL_SQL, SKILL_AWS)).json())
                .andExpect(status().isInternalServerError());

        assertOriginalJobIsIntact(id);
    }

    // ---------------------------------------------------------------- helpers

    private void assertOriginalJobIsIntact(long id) {
        assertThat(jdbc.queryForObject("SELECT title FROM job_postings WHERE id = ?", String.class, id))
                .isEqualTo("Original title");
        assertThat(fixtures.skillIdsOf(id)).containsExactly(SKILL_JAVA, SKILL_SPRING_BOOT);
        assertThat(jdbc.queryForList("SELECT name FROM companies", String.class)).containsExactly("Acme Systems");
    }

    private void assertNothingPersisted() {
        assertThat(fixtures.countJobs()).as("job postings").isZero();
        assertThat(fixtures.countSkillLinks()).as("skill links").isZero();
        assertThat(fixtures.countCompanies()).as("companies").isZero();
    }

    private void assertFieldError(JobRequestBody body, String field) throws Exception {
        create(body.json())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem(field)));
    }

    private void assertBadRequest(String body) throws Exception {
        create(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    private ResultActions create(String body) throws Exception {
        return mockMvc.perform(post("/api/jobs")
                .header(HttpHeaders.AUTHORIZATION, ADMIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions update(long id, String body) throws Exception {
        return mockMvc.perform(put("/api/jobs/" + id)
                .header(HttpHeaders.AUTHORIZATION, ADMIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
