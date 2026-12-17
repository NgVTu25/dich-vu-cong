package vn.tthc.citizen;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import vn.tthc.citizen.test.PostgresTestcontainer;

/** Ứng dụng khởi động được với PostgreSQL thật và lược đồ từ database/migrations. */
@SpringBootTest
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class CitizenApiApplicationTest {

    @Test
    void contextLoads() {
    }
}
