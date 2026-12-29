package vn.tthc.officer.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.tthc.officer.test.PostgresTestcontainer;

@SpringBootTest
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class LogDuLieuCaNhanTest {

    @Autowired EntityManager entityManager;
    @Autowired PlatformTransactionManager quanLyGiaoDich;

    @Test
    void UT_239_uniqueViolation_doesNotLogPersonalData(CapturedOutput output) {
        assertThatThrownBy(() -> new TransactionTemplate(quanLyGiaoDich).executeWithoutResult(s -> entityManager
                .createNativeQuery("""
                        INSERT INTO NGUOI_DUNG (ID, TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, SO_CCCD, EMAIL,
                                                NGUOI_TAO, NGUOI_SUA)
                        SELECT gen_random_uuid(), TEN_DANG_NHAP, MAT_KHAU_BAM, HO_TEN, VAI_TRO, SO_CCCD, EMAIL,
                               NGUOI_TAO, NGUOI_SUA
                          FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = '001090000001'""")
                .executeUpdate()))
                .isInstanceOf(RuntimeException.class);
        assertThat(output.getAll()).doesNotContain("001090000001");
    }
}
