/** Giới hạn số lượt tải tệp lên của mỗi người (QA-15), ngưỡng hạ còn 2 để kiểm. */
package vn.tthc.citizen.tep;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import vn.tthc.citizen.taikhoan.NguoiDungRepository;
import vn.tthc.citizen.test.PostgresTestcontainer;
import vn.tthc.citizen.xacthuc.JwtService;

@SpringBootTest(properties = "tthc.storage.max-uploads-per-user=2")
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class GioiHanTaiLenApiTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;
    @Autowired NguoiDungRepository users;
    @MockitoBean LuuTruS3Service luuTru;
    @MockitoBean Clock clock;

    String bearer(String soCccd) {
        return "Bearer " + jwtService.phatHanh(users.findByTenDangNhap(soCccd).orElseThrow()).value();
    }

    /** Hồ sơ không tồn tại: chỉ cần biết request có qua được bước giới hạn hay không. */
    ResultActions taiLen(String token) throws Exception {
        return mvc.perform(multipart("/api/ho-so/{id}/tep", UUID.randomUUID())
                .file(new MockMultipartFile("tep", "a.pdf", "application/pdf", new byte[] {1}))
                .param("maGiayTo", "CT01").header("Authorization", token));
    }

    @Test
    void quaGioiHan_tra429_theoTungNguoi_hetKhungThiTaiDuoc() throws Exception {
        Instant batDau = Instant.now();
        when(clock.instant()).thenReturn(batDau);
        String congDan1 = bearer("001090000001");
        String congDan2 = bearer("001090000002");

        for (int i = 0; i < 2; i++) taiLen(congDan1).andExpect(status().isNotFound());
        taiLen(congDan1).andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("MSG-E050"))
                .andExpect(jsonPath("$.message").value("Bạn đã tải lên quá nhiều tệp. Vui lòng thử lại sau 10 phút."));
        taiLen(congDan2).andExpect(status().isNotFound());
        // Chỉ giới hạn tải lên: tải về và các API khác không bị chặn.
        mvc.perform(get("/api/ho-so/{id}/tep/{idTep}", UUID.randomUUID(), UUID.randomUUID()).header("Authorization", congDan1))
                .andExpect(status().isNotFound());

        when(clock.instant()).thenReturn(batDau.plusSeconds(599));
        taiLen(congDan1).andExpect(status().isTooManyRequests());
        when(clock.instant()).thenReturn(batDau.plusSeconds(600));
        var ketQua = taiLen(congDan1).andReturn().getResponse();
        assertThat(ketQua.getStatus()).isEqualTo(404);
    }
}
