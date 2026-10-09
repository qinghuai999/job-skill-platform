package com.jobskill.job.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mysql.MySQLContainer;

/**
 * MySQL without a Redis container, for tests of how the service behaves when Redis is unreachable.
 * They get a context (and database) of their own, so nothing the other tests rely on is taken away.
 */
@TestConfiguration(proxyBeanMethods = false)
public class MySqlOnlyTestcontainersConfiguration {

    @Bean
    @ServiceConnection
    MySQLContainer mysqlContainer() {
        return new TestcontainersConfiguration().mysqlContainer();
    }
}
