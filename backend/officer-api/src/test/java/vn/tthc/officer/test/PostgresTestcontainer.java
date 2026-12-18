/*
 * Khởi chạy PostgreSQL thật trong Docker cho integration test: @ServiceConnection trỏ datasource vào container,
 * Flyway chạy migration như môi trường thật.
 */
package vn.tthc.officer.test;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestcontainer {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:16-alpine");
    }
}
