package vn.tthc.citizen;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Kiểm tra ứng dụng khởi động được với PostgreSQL thật (Testcontainers, cần Docker). */
@SpringBootTest
@Import(CitizenApiApplicationTest.Postgres.class)
class CitizenApiApplicationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class Postgres {
        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:16-alpine");
        }
    }

    @Test
    void contextLoads() {
    }
}
