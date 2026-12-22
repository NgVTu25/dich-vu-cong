/*
 * Cấu hình Playwright cho phân hệ người dân. Backend và provinces.open-api.vn được giả lập bằng page.route nên không cần
 * chạy gì thêm. Dùng Google Chrome đã cài trên máy; ảnh chụp cuối mỗi test nằm trong test-results/.
 */
import { defineConfig } from "@playwright/test";

export default defineConfig({
  testDir: "./e2e",
  timeout: 30_000,
  fullyParallel: false,
  workers: 1,
  reporter: [["list"]],
  use: {
    baseURL: "http://localhost:3000",
    channel: "chrome",
    viewport: { width: 1280, height: 800 },
    locale: "vi-VN",
    screenshot: "on",
  },
  webServer: {
    command: "npm run build && npm run start",
    url: "http://localhost:3000",
    reuseExistingServer: true,
    timeout: 180_000,
  },
});
