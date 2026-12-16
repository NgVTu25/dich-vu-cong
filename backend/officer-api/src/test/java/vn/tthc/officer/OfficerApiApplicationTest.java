package vn.tthc.officer;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Kiểm tra ứng dụng khởi động được với PostgreSQL thật (Testcontainers, cần Docker). */
@SpringBootTest
@Import(OfficerApiApplicationTest.Postgres.class)
class OfficerApiApplicationTest {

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
