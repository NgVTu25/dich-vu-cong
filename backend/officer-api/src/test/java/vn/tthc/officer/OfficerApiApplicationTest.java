package vn.tthc.officer;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import vn.tthc.officer.service.LuuTruS3Service;
import vn.tthc.officer.test.PostgresTestcontainer;

/** Ứng dụng khởi động được với PostgreSQL thật và lược đồ từ database/migrations. */
@SpringBootTest
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class OfficerApiApplicationTest {

    @Autowired
    LuuTruS3Service luuTruS3Service;

    @Test
    void UT_154_contextLoads_serviceIsAopProxy() {
        // LoggingAspect phải thực sự bọc bean service; thiếu starter aspectj hoặc sai pointcut thì hỏng ở đây.
        assertThat(AopUtils.isAopProxy(luuTruS3Service)).isTrue();
    }
}
