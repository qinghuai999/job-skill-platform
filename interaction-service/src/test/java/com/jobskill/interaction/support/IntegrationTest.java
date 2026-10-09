package com.jobskill.interaction.support;

import com.jobskill.interaction.client.JobServiceClient;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Full application context with real security filters, a real MySQL container and MockMvc.
 *
 * <p>The two things outside this service's control are replaced: job-service by a Mockito mock of
 * {@link JobServiceClient} (inject it with {@code @Autowired}; it is reset after every test) and
 * the system clock by a {@link MutableClock}. Both are declared here rather than in individual test
 * classes so that every integration test shares one cached context, and therefore one MySQL container.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, TestClockConfiguration.class})
@MockitoBean(types = JobServiceClient.class)
public @interface IntegrationTest {
}
