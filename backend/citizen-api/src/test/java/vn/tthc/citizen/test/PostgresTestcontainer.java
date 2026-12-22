package vn.tthc.citizen.test;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Khởi chạy PostgreSQL thật trong Docker cho integration test.
 *
 * <p>{@code @ServiceConnection} tự trỏ datasource của Spring vào container này, nên Flyway
 * chạy migration và test chạy trên đúng loại CSDL như môi trường thật (có JSONB).
 * Dùng: {@code @Import(PostgresTestcontainer.class)} trên lớp test.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestcontainer {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres(@Value("${testcontainers.postgres-image}") String image) {
        return new PostgreSQLContainer(image);
    }
}
