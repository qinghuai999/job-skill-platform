package com.jobskill.job.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Full application context with real security filters, real MySQL and Redis containers and MockMvc.
 *
 * <p>Every test class carrying this annotation shares one context, and therefore one database, one
 * Redis and one fixed date (see {@link FixedClockConfiguration}). Tests isolate themselves by calling
 * {@link JobFixtures#reset()} before each test.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, FixedClockConfiguration.class, JobFixtures.class,
        JobChangeFailureInjector.class, SqlStatementCounter.class})
public @interface IntegrationTest {
}
