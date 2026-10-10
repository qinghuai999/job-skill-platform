package com.jobskill.job.support;

import com.jobskill.job.config.CacheNames;
import com.jobskill.job.entity.EmploymentType;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

/**
 * Puts test data straight into MySQL with SQL, bypassing the code under test, and reads it back the
 * same way. Integration tests share one database, so each test starts by calling {@link #reset()}.
 */
@TestComponent
public class JobFixtures {

    private final JdbcTemplate jdbc;
    private final StringRedisTemplate redis;

    public JobFixtures(JdbcTemplate jdbc, StringRedisTemplate redis) {
        this.jdbc = jdbc;
        this.redis = redis;
    }

    /** Empties everything tests create: MySQL rows and the cached dashboard results in Redis. */
    public void reset() {
        clearDatabase();
        redis.delete(List.of(CacheNames.POPULAR_ROLES, CacheNames.TRENDING_ROLES, CacheNames.POPULAR_SKILLS));
    }

    /** Removes postings, links and companies, plus any role a test added beyond the seeded ones. */
    public void clearDatabase() {
        jdbc.update("DELETE FROM job_posting_skills");
        jdbc.update("DELETE FROM job_postings");
        jdbc.update("DELETE FROM companies");
        // Roles 1 to 11 are reference data from the migrations; anything above was added by a test.
        jdbc.update("DELETE FROM job_roles WHERE id > 11");
    }

    public JobBuilder job() {
        return new JobBuilder();
    }

    /** Inserts {@code count} identical default postings for the role, each requiring the given skills. */
    public void jobs(int count, long roleId, LocalDate postedDate, long... skillIds) {
        for (int i = 0; i < count; i++) {
            job().role(roleId).postedOn(postedDate).skills(skillIds).insert();
        }
    }

    /** Like {@link #jobs}, dated relative to the fixed "today" of the tests. */
    public void jobsPostedDaysAgo(int count, long roleId, int daysAgo, long... skillIds) {
        jobs(count, roleId, FixedClockConfiguration.TODAY.minusDays(daysAgo), skillIds);
    }

    public long company(String name) {
        List<Long> existing = jdbc.queryForList("SELECT id FROM companies WHERE name = ?", Long.class, name);
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        return insert("INSERT INTO companies (name) VALUES (?)", name);
    }

    public long company(String name, String industry) {
        return insert("INSERT INTO companies (name, industry) VALUES (?, ?)", name, industry);
    }

    /** An extra role beyond the ten seeded ones; removed again by {@link #clearDatabase()}. */
    public long role(String name) {
        return insert("INSERT INTO job_roles (name, category) VALUES (?, 0)", name);
    }

    public int countJobs() {
        return count("SELECT COUNT(*) FROM job_postings");
    }

    public int countCompanies() {
        return count("SELECT COUNT(*) FROM companies");
    }

    public int countSkillLinks() {
        return count("SELECT COUNT(*) FROM job_posting_skills");
    }

    public List<Long> skillIdsOf(long jobId) {
        return jdbc.queryForList(
                "SELECT skill_id FROM job_posting_skills WHERE job_posting_id = ? ORDER BY skill_id",
                Long.class, jobId);
    }

    private int count(String sql) {
        Integer result = jdbc.queryForObject(sql, Integer.class);
        return result == null ? 0 : result;
    }

    private long insert(String sql, Object... arguments) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < arguments.length; i++) {
                statement.setObject(i + 1, arguments[i]);
            }
            return statement;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    /** A posting with unremarkable defaults; a test sets only the fields it is about. */
    public final class JobBuilder {

        private long roleId = ReferenceData.ROLE_BACKEND;
        private String title = "Software job";
        private String companyName = "Fixture Pty Ltd";
        private String location = "Sydney";
        private BigDecimal salaryMin;
        private BigDecimal salaryMax;
        private EmploymentType employmentType = EmploymentType.FULL_TIME;
        private LocalDate postedDate = FixedClockConfiguration.TODAY;
        private String description;
        private long[] skillIds = {};

        private JobBuilder() {
        }

        public JobBuilder role(long roleId) {
            this.roleId = roleId;
            return this;
        }

        public JobBuilder title(String title) {
            this.title = title;
            return this;
        }

        public JobBuilder company(String companyName) {
            this.companyName = companyName;
            return this;
        }

        public JobBuilder location(String location) {
            this.location = location;
            return this;
        }

        public JobBuilder salary(String min, String max) {
            this.salaryMin = min == null ? null : new BigDecimal(min);
            this.salaryMax = max == null ? null : new BigDecimal(max);
            return this;
        }

        public JobBuilder type(EmploymentType employmentType) {
            this.employmentType = employmentType;
            return this;
        }

        public JobBuilder postedOn(LocalDate postedDate) {
            this.postedDate = postedDate;
            return this;
        }

        /** Shorthand for a date relative to the fixed "today" of the tests. */
        public JobBuilder postedDaysAgo(int days) {
            return postedOn(FixedClockConfiguration.TODAY.minusDays(days));
        }

        public JobBuilder description(String description) {
            this.description = description;
            return this;
        }

        public JobBuilder skills(long... skillIds) {
            this.skillIds = skillIds;
            return this;
        }

        /** @return the id of the new posting */
        public long insert() {
            long jobId = JobFixtures.this.insert("""
                    INSERT INTO job_postings (role_id, title, company_id, location, salary_min, salary_max,
                                              employment_type, posted_date, description)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    roleId, title, JobFixtures.this.company(companyName), location, salaryMin, salaryMax,
                    employmentType.code(), postedDate, description);
            for (long skillId : skillIds) {
                jdbc.update("INSERT INTO job_posting_skills (job_posting_id, skill_id) VALUES (?, ?)", jobId, skillId);
            }
            return jobId;
        }
    }
}
