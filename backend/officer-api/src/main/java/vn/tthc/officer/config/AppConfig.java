package vn.tthc.officer.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(TthcProperties.class)
public class AppConfig {

    /** Tách ra để test được ngày hiệu lực quanh nửa đêm. */
    @Bean
    Clock dongHo() {
        return Clock.systemUTC();
    }
}
