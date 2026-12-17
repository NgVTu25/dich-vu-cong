package vn.tthc.citizen.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình riêng của hệ thống, khai báo trong application.yml dưới khóa "tthc".
 *
 * @param storage kết nối S3 (SeaweedFS)
 */
@ConfigurationProperties(prefix = "tthc")
public record TthcProperties(Storage storage) {

    public record Storage(String endpoint, String region, String accessKey, String secretKey, String bucket) {}
}
