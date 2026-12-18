/* Ứng dụng khởi động được với PostgreSQL thật và lược đồ từ database/migrations. */
package vn.tthc.officer;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class OfficerApiApplicationTest {

    @Test
    void contextLoads() {
    }
}
