/* Điểm khởi động của officer-api, phân hệ cán bộ (cổng 8082). */
package vn.tthc.officer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class OfficerApiApplication {
    public static void main(String[] args) {
        SpringApplication.run(OfficerApiApplication.class, args);
    }
}
