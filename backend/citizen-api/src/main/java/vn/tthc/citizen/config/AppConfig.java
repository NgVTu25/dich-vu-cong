package vn.tthc.citizen.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(TthcProperties.class)
public class AppConfig {
}
