plugins {
    java
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "vn.tthc"
version = "0.1.0-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-aspectj")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    // Kết nối SeaweedFS qua S3 API
    implementation(platform("software.amazon.awssdk:bom:2.61.2"))
    implementation("software.amazon.awssdk:s3")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    // Test tự chạy migration trong ../../database/migrations lên PostgreSQL của Testcontainers
    testImplementation("org.springframework.boot:spring-boot-starter-flyway")
    testImplementation("org.flywaydb:flyway-database-postgresql")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// Khóa chỉ dùng khi chạy local; bản đóng gói thiếu JWT_SECRET hoặc INTERNAL_API_KEY thì không khởi động.
tasks.bootRun {
    environment("JWT_SECRET", System.getenv("JWT_SECRET") ?: "dev-only-citizen-secret-0123456789abcdef")
    environment("INTERNAL_API_KEY", System.getenv("INTERNAL_API_KEY") ?: "dev-only-citizen-internal-key-0123456789")
}

tasks.withType<Test> {
    useJUnitPlatform()
}
