package vn.tthc.citizen.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình riêng của hệ thống, khai báo trong application.yml dưới khóa "tthc".
 *
 * @param jwt      ký và kiểm tra token đăng nhập
 * @param security vai trò được phép, đường dẫn không cần đăng nhập và khóa nội bộ của máy chủ web
 * @param storage  kết nối S3 (SeaweedFS)
 */
@ConfigurationProperties(prefix = "tthc")
public record TthcProperties(Jwt jwt, Security security, Storage storage) {

    public record Jwt(String secret, String issuer, long ttlMinutes, long refreshTtlMinutes) {}

    public record Security(List<String> allowedRoles, List<String> publicPaths, String internalKey) {}

    public record Storage(String endpoint, String region, String accessKey, String secretKey, String bucket,
                          int maxConcurrentFiles, int maxUploadsPerUser) {}
}
