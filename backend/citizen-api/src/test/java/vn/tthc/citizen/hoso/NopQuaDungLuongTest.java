/* Request vượt giới hạn của Tomcat phải báo tổng dung lượng, không báo từng tệp (UT-296); MockMvc bỏ qua giới hạn này. */
package vn.tthc.citizen.hoso;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import vn.tthc.citizen.taikhoan.NguoiDungRepository;
import vn.tthc.citizen.test.PostgresTestcontainer;
import vn.tthc.citizen.xacthuc.JwtService;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.servlet.multipart.max-request-size=1KB")
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
class NopQuaDungLuongTest {

    @Autowired JwtService jwtService;
    @Autowired NguoiDungRepository users;
    @LocalServerPort int cong;

    @Test
    void UT_296_requestOverTheContainerLimitReportsTotalSize() throws Exception {
        String token = jwtService.phatHanh(users.findByTenDangNhap("001090000001").orElseThrow()).value();
        String than = "--ranh\r\nContent-Disposition: form-data; name=\"CT01\"; filename=\"lon.pdf\"\r\n\r\n"
                + "x".repeat(2048) + "\r\n--ranh--\r\n";
        var yeuCau = HttpRequest.newBuilder(URI.create("http://localhost:" + cong + "/api/ho-so/" + UUID.randomUUID() + "/nop"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "multipart/form-data; boundary=ranh")
                .POST(HttpRequest.BodyPublishers.ofString(than)).build();

        try (var client = HttpClient.newHttpClient()) {
            var phanHoi = client.send(yeuCau, HttpResponse.BodyHandlers.ofString());

            assertThat(phanHoi.statusCode()).isEqualTo(400);
            assertThat(phanHoi.body()).contains("MSG-E052");
        }
    }
}
