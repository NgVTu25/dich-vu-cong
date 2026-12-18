/* Điểm khởi động của citizen-api, phân hệ người dân (cổng 8081). */
package vn.tthc.citizen;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class CitizenApiApplication {
    public static void main(String[] args) {
        SpringApplication.run(CitizenApiApplication.class, args);
    }
}
