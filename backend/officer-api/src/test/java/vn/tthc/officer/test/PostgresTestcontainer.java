package vn.tthc.officer.test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import vn.tthc.officer.security.KhoaNoiBoFilter;

/**
 * Khởi chạy PostgreSQL thật trong Docker cho integration test.
 *
 * <p>{@code @ServiceConnection} tự trỏ datasource của Spring vào container này, nên Flyway
 * chạy migration và test chạy trên đúng loại CSDL như môi trường thật (có JSONB).
 * Dùng: {@code @Import(PostgresTestcontainer.class)} trên lớp test.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestcontainer {

    /** Mọi request của MockMvc mang sẵn khóa nội bộ như khi đi qua máy chủ web. */
    @Bean
    MockMvcBuilderCustomizer themKhoaNoiBo(@Value("${tthc.security.internal-key}") String khoaNoiBo) {
        return builder -> builder.defaultRequest(get("/").header(KhoaNoiBoFilter.HEADER, khoaNoiBo));
    }

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres(@Value("${testcontainers.postgres-image}") String image) {
        return new PostgreSQLContainer(image);
    }
}
