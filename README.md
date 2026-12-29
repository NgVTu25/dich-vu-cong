# Hệ thống thủ tục hành chính

Dự án học tập: cổng dịch vụ công gồm 2 phân hệ (người dân, cán bộ) cho 3 thủ tục: đăng ký tạm trú, khai báo tạm vắng, cấp đổi/cấp lại giấy phép lái xe.

> **Trạng thái hiện tại:**
> - Người dân: đăng ký, đăng nhập, xem thủ tục, kê khai (điền sẵn, lưu và xóa nháp), đính kèm, nộp, theo dõi, nộp bổ sung, sửa thông tin liên hệ và đổi mật khẩu.
> - Cán bộ: duyệt tài khoản người dân; tra cứu, đối chiếu dữ liệu dân cư, tiếp nhận, phê duyệt, từ chối, yêu cầu bổ sung hồ sơ; đổi mật khẩu.
> - Quản trị: thiết kế và kích hoạt phiên bản biểu mẫu, thống kê, tra cứu nhật ký thao tác (có địa chỉ IP trong CSDL), tạo, khóa, mở khóa và đặt lại mật khẩu tài khoản cán bộ.
> - Bảo vệ: khóa đăng nhập sai, giới hạn số lần tải tệp của mỗi người, ghi nhật ký khi xem danh sách và khi tải lên, xóa tệp.
> - Hạn giải quyết bỏ cuối tuần và ngày lễ (hiện mới có dữ liệu năm 2027).

## Cấu trúc

```
backend/
  citizen-api/     Spring Boot (Gradle) - API phân hệ người dân      :8081
  officer-api/     Spring Boot (Gradle) - API phân hệ cán bộ         :8082
frontend/
  citizen-web/     Next.js - giao diện người dân                     :3000
  officer-web/     Next.js - giao diện cán bộ                        :3001
database/
  migrations/      Lược đồ CSDL dùng chung (Flyway, chạy bằng docker compose)
infra/             Cấu hình SeaweedFS (S3)
docker-compose.yml PostgreSQL :5432, Flyway, SeaweedFS S3 :8333
```

Nguyên tắc:
- Hai backend là **2 project Gradle độc lập**: build, chạy, scale riêng; không dùng chung code.
- Hai backend **dùng chung 1 PostgreSQL**, mỗi bên một pool kết nối riêng (`spring.datasource.hikari`).
- Lược đồ CSDL chỉ do `database/migrations` quản lý; backend để `ddl-auto: validate`.
- File đính kèm lưu trên SeaweedFS qua S3 API. Form tờ khai cấu hình bằng form.io (JSON schema lưu trong CSDL).

## Chạy local

Yêu cầu: Docker, JDK 21, Node.js 22+.

```bash
cp .env.example .env                                   # rồi điền DB_PASSWORD
docker compose up -d                                   # Postgres + migration + SeaweedFS

cd backend/citizen-api && ./gradlew bootRun            # http://localhost:8081/actuator/health
cd backend/officer-api && ./gradlew bootRun            # http://localhost:8082/actuator/health

cd frontend/citizen-web && cp .env.example .env && npm ci && npm run dev  # http://localhost:3000
cd frontend/officer-web && cp .env.example .env && npm ci && npm run dev  # http://localhost:3001
```

Mật khẩu trong `.env` chỉ có tác dụng khi tạo CSDL lần đầu. Đã có CSDL từ trước thì điền mật khẩu đang dùng, hoặc đổi bằng `ALTER USER`.

Kiểm thử backend: `./gradlew test` trong từng thư mục backend (cần Docker cho Testcontainers).

Kiểm thử giao diện: `npm run test:e2e` trong từng thư mục frontend (cần Google Chrome; API được giả lập). Địa chỉ API và web lấy từ `.env`, thiếu thì lấy từ `.env.example`.
