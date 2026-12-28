package vn.tthc.citizen;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CitizenApiApplication {
    public static void main(String[] args) {
        SpringApplication.run(CitizenApiApplication.class, args);
    }
}
