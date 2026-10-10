package com.jobskill.job;

import static com.jobskill.job.support.JsonAssertions.ints;
import static com.jobskill.job.support.ReferenceData.ROLE_BACKEND;
import static com.jobskill.job.support.ReferenceData.ROLE_DATA_ENGINEER;
import static com.jobskill.job.support.ReferenceData.ROLE_DEVOPS;
import static com.jobskill.job.support.ReferenceData.ROLE_FRONTEND;
import static com.jobskill.job.support.ReferenceData.SKILL_AWS;
import static com.jobskill.job.support.ReferenceData.SKILL_DOCKER;
import static com.jobskill.job.support.ReferenceData.SKILL_JAVA;
import static com.jobskill.job.support.ReferenceData.SKILL_JAVASCRIPT;
import static com.jobskill.job.support.ReferenceData.SKILL_PYTHON;
import static com.jobskill.job.support.ReferenceData.SKILL_REACT;
import static com.jobskill.job.support.ReferenceData.SKILL_SPRING_BOOT;
import static com.jobskill.job.support.ReferenceData.SKILL_SQL;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jobskill.job.entity.EmploymentType;
import com.jobskill.job.support.IntegrationTest;
import com.jobskill.job.support.JobFixtures;
import com.jobskill.job.support.JsonAssertions;
import com.jobskill.job.support.JwtTestSupport;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The filters of {@code GET /api/jobs}, against four postings that differ in every searchable attribute. */
@IntegrationTest
class JobSearchFilterIntegrationTest {

    private static final String USER = JwtTestSupport.bearer(1, "USER");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JobFixtures fixtures;

    private long backendAtAcme;
    private long dataEngineerAtGlobex;
    private long frontendAtInitech;
    private long devOpsAtAcme;

    @BeforeEach
    void insertCatalogue() {
        fixtures.reset();
        backendAtAcme = fixtures.job().role(ROLE_BACKEND).title("Backend Developer").company("Acme Systems")
                .location("Sydney").salary("110000", "140000").type(EmploymentType.FULL_TIME)
                .postedOn(LocalDate.of(2026, 6, 20)).description("Build payment APIs")
                .skills(SKILL_SPRING_BOOT, SKILL_JAVA).insert();
        dataEngineerAtGlobex = fixtures.job().role(ROLE_DATA_ENGINEER).title("Data Engineer").company("Globex")
                .location("Melbourne").salary("95000", "120000").type(EmploymentType.CONTRACT)
                .postedOn(LocalDate.of(2026, 6, 25)).description("Pipelines on Spark")
                .skills(SKILL_PYTHON, SKILL_SQL).insert();
        frontendAtInitech = fixtures.job().role(ROLE_FRONTEND).title("Frontend Developer").company("Initech")
                .location("North Sydney").type(EmploymentType.PART_TIME)
                .postedOn(LocalDate.of(2026, 6, 10))
                .skills(SKILL_REACT, SKILL_JAVASCRIPT).insert();
        devOpsAtAcme = fixtures.job().role(ROLE_DEVOPS).title("DevOps Engineer").company("Acme Systems")
                .location("Brisbane").salary("130000", "150000").type(EmploymentType.FULL_TIME)
                .postedOn(LocalDate.of(2026, 6, 25)).description("Platform for our backend services")
                .skills(SKILL_DOCKER, SKILL_AWS, SKILL_JAVA).insert();
    }

    @Test
    void withoutFiltersEverythingIsReturnedNewestFirstWithIdAsTieBreaker() throws Exception {
        search()
                .andExpect(status().isOk())
                // Two postings share 25 June: the one inserted later (higher id) comes first.
                .andExpect(jsonPath("$.content[*].id",
                        contains(ints(devOpsAtAcme, dataEngineerAtGlobex, backendAtAcme, frontendAtInitech))))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void eachItemIsACompleteJobSummaryWithSkillsOrderedByName() throws Exception {
        search("keyword", "backend")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(backendAtAcme))
                .andExpect(jsonPath("$.content[0].title").value("Backend Developer"))
                .andExpect(jsonPath("$.content[0].roleId").value(ROLE_BACKEND))
                .andExpect(jsonPath("$.content[0].roleName").value("Backend Developer"))
                .andExpect(jsonPath("$.content[0].companyId").value(fixtures.company("Acme Systems")))
                .andExpect(jsonPath("$.content[0].companyName").value("Acme Systems"))
                .andExpect(jsonPath("$.content[0].location").value("Sydney"))
                .andExpect(jsonPath("$.content[0].salaryMin").value(110000.0))
                .andExpect(jsonPath("$.content[0].salaryMax").value(140000.0))
                .andExpect(jsonPath("$.content[0].employmentType").value("FULL_TIME"))
                .andExpect(jsonPath("$.content[0].postedDate").value("2026-06-20"))
                // Inserted as Spring Boot, Java; listed alphabetically.
                .andExpect(jsonPath("$.content[0].skills[*].name", contains("Java", "Spring Boot")))
                .andExpect(jsonPath("$.content[0].skills[*].id",
                        contains((int) SKILL_JAVA, (int) SKILL_SPRING_BOOT)))
                // The description belongs to JobDetail only.
                .andExpect(jsonPath("$.content[0].description").doesNotExist());
    }

    @Test
    void aJobWithoutSalaryHasNullSalaryFields() throws Exception {
        search("keyword", "initech")
                .andExpect(jsonPath("$.content[0].id").value(frontendAtInitech))
                .andExpect(jsonPath("$.content[0].salaryMin").value((Object) null))
                .andExpect(jsonPath("$.content[0].salaryMax").value((Object) null));
    }

    @Test
    void keywordMatchesTheStartOfAWordInTheTitleOrCompanyNameIgnoringCase() throws Exception {
        search("keyword", "BACKEND").andExpect(matches(backendAtAcme));
        // The start of a word is enough: "Developer" twice and "DevOps".
        search("keyword", "dev").andExpect(matches(devOpsAtAcme, backendAtAcme, frontendAtInitech));
        // Company name, one word or a phrase.
        search("keyword", "globex").andExpect(matches(dataEngineerAtGlobex));
        search("keyword", "acme sys").andExpect(matches(devOpsAtAcme, backendAtAcme));
        search("keyword", "no-such-word").andExpect(matches());
    }

    @Test
    void keywordNeverMatchesInsideAWord() throws Exception {
        // "end" is inside "Backend" and "Frontend"; "tech" is inside "Initech".
        search("keyword", "end").andExpect(matches());
        search("keyword", "tech").andExpect(matches());
        search("keyword", "eloper").andExpect(matches());
    }

    @Test
    void keywordDoesNotSearchTheDescription() throws Exception {
        // "Spark" and "payment" appear only in descriptions.
        search("keyword", "spark").andExpect(matches());
        search("keyword", "payment").andExpect(matches());
        // "backend" is a title word of one posting and a description word of another.
        search("keyword", "backend").andExpect(matches(backendAtAcme));
    }

    @Test
    void keywordMatchesRequiredSkillsByWholeWords() throws Exception {
        // Java is required by two postings; the JavaScript posting must not match "java".
        search("keyword", "java").andExpect(matches(devOpsAtAcme, backendAtAcme));
        search("keyword", "JavaScript").andExpect(matches(frontendAtInitech));
        // One word of a two-word skill name is a whole word.
        search("keyword", "spring").andExpect(matches(backendAtAcme));
        search("keyword", "boot").andExpect(matches(backendAtAcme));
        search("keyword", "spring boot").andExpect(matches(backendAtAcme));
        // Part of a word is not: "script" is inside "JavaScript", "pyth" is the start of "Python".
        search("keyword", "script").andExpect(matches());
        search("keyword", "pyth").andExpect(matches());
    }

    @Test
    void bracketsHyphensAndSlashesInATitleSeparateWords() throws Exception {
        long bracketed = fixtures.job().title("Software Engineer (Kotlin)").insert();
        long hyphenated = fixtures.job().title("Full-Stack Engineer").insert();
        long slashed = fixtures.job().title("Platform/Reliability Engineer").insert();

        search("keyword", "kotlin").andExpect(matches(bracketed));
        search("keyword", "stack").andExpect(matches(hyphenated));
        search("keyword", "reliab").andExpect(matches(slashed));
    }

    @Test
    void locationIsACaseInsensitiveSubstringMatch() throws Exception {
        search("location", "sydney").andExpect(matches(backendAtAcme, frontendAtInitech));
        search("location", "North").andExpect(matches(frontendAtInitech));
    }

    @Test
    void skillMatchesTheExactSkillNameIgnoringCase() throws Exception {
        // "java" must not match the posting that requires JavaScript.
        search("skill", "java").andExpect(matches(devOpsAtAcme, backendAtAcme));
        search("skill", "JavaScript").andExpect(matches(frontendAtInitech));
        search("skill", "Jav").andExpect(matches());
        search("skill", "Cobol")
                .andExpect(matches())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void minSalaryKeepsJobsWhoseMinimumIsAtLeastTheValueAndDropsJobsWithoutSalary() throws Exception {
        search("minSalary", "110000").andExpect(matches(devOpsAtAcme, backendAtAcme));
        search("minSalary", "110000.01").andExpect(matches(devOpsAtAcme));
        // Even a limit of zero excludes the posting that advertises no salary.
        search("minSalary", "0").andExpect(matches(devOpsAtAcme, dataEngineerAtGlobex, backendAtAcme));
    }

    @Test
    void employmentTypeMatchesTheEnumName() throws Exception {
        search("employmentType", "FULL_TIME").andExpect(matches(devOpsAtAcme, backendAtAcme));
        search("employmentType", "CONTRACT").andExpect(matches(dataEngineerAtGlobex));
        search("employmentType", "CASUAL").andExpect(matches());
    }

    @Test
    void unknownEmploymentTypeIsRejected() throws Exception {
        search("employmentType", "FULLTIME")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.path").value("/api/jobs"));
        // The stored integer code is not part of the API.
        search("employmentType", "0").andExpect(status().isBadRequest());
    }

    @Test
    void nonNumericMinSalaryIsRejected() throws Exception {
        search("minSalary", "lots")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void filtersAreCombinedWithAnd() throws Exception {
        search("keyword", "acme", "location", "sydney", "skill", "Java", "minSalary", "100000",
                "employmentType", "FULL_TIME")
                .andExpect(matches(backendAtAcme));
        // Each filter alone matches something, together nothing.
        search("keyword", "acme", "location", "melbourne").andExpect(matches());
        search("skill", "Java", "employmentType", "CONTRACT").andExpect(matches());
    }

    @Test
    void blankFilterValuesAreIgnored() throws Exception {
        search("keyword", "", "location", "  ", "skill", "", "minSalary", "", "employmentType", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));
    }

    @Test
    void surroundingWhitespaceInTextFiltersIsIgnored() throws Exception {
        search("keyword", " globex ", "skill", " python ").andExpect(matches(dataEngineerAtGlobex));
    }

    @Test
    void likeWildcardsInTheKeywordAreMatchedLiterally() throws Exception {
        long percent = fixtures.job().title("100% remote engineer").insert();
        long underscore = fixtures.job().title("C_Sharp developer").insert();
        long bang = fixtures.job().title("Hiring now! Tester").insert();
        fixtures.job().title("Plain analyst").insert();

        // As wildcards, "%" and "_" would each match every posting in the table.
        search("keyword", "%").andExpect(matches());
        search("keyword", "_").andExpect(matches());
        search("keyword", "100% r").andExpect(matches(percent));
        search("keyword", "c_s").andExpect(matches(underscore));
        // "_" must not stand for "any character" either: "C_Sharp" is not "CxSharp".
        search("keyword", "cxsharp").andExpect(matches());
        // The escape character used internally is an ordinary character to the user.
        search("keyword", "now!").andExpect(matches(bang));
        search("keyword", "now! t").andExpect(matches(bang));
    }

    @Test
    void likeWildcardsInTheLocationAreMatchedLiterally() throws Exception {
        long odd = fixtures.job().location("Remote (50%_AU)").insert();
        fixtures.job().location("Perth").insert();

        search("location", "%").andExpect(matches(odd));
        search("location", "_").andExpect(matches(odd));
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
