package vn.tthc.officer.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tthc")
public record TthcProperties(Jwt jwt, Security security, Storage storage) {
    public record Jwt(String secret, String issuer, long ttlMinutes, long refreshTtlMinutes) {}
    public record Security(List<String> allowedRoles, List<String> publicPaths, String internalKey) {}
    public record Storage(String endpoint, String region, String accessKey, String secretKey, String bucket,
                          int maxConcurrentFiles) {}
}
