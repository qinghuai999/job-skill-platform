package com.jobskill.job.support;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.springframework.boot.test.context.TestComponent;

/**
 * Counts the SQL statements Hibernate prepares, to prove that an endpoint issues a fixed number of
 * queries rather than one per row. Relies on {@code hibernate.generate_statistics} in application-test.yml.
 * Statements issued by test fixtures through {@code JdbcTemplate} are not counted.
 */
@TestComponent
public class SqlStatementCounter {

    private final Statistics statistics;

    public SqlStatementCounter(EntityManagerFactory entityManagerFactory) {
        this.statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    public void reset() {
        statistics.clear();
    }

    public long count() {
        return statistics.getPrepareStatementCount();
    }
}
