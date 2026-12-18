/*
 * Cấu hình riêng của hệ thống, khai báo trong application.yml dưới khóa "tthc": JWT, vai trò và đường dẫn công
 * khai, CORS, kho S3. Khóa JWT phải dài ít nhất 32 byte.
 */
package vn.tthc.citizen.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tthc")
public record TthcProperties(Jwt jwt, Security security, Cors cors, Storage storage) {

    public record Jwt(String secret, String issuer, long ttlMinutes) {}

    public record Security(List<String> allowedRoles, List<String> publicPaths) {}

    public record Cors(List<String> allowedOrigins) {}

    public record Storage(String endpoint, String region, String accessKey, String secretKey, String bucket) {}
}
