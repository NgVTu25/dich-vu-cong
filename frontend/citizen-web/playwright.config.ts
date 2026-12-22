/*
 * Cấu hình Playwright cho phân hệ người dân. Backend và provinces.open-api.vn được giả lập bằng page.route nên không cần
 * chạy gì thêm. Dùng Google Chrome đã cài trên máy; ảnh chụp cuối mỗi test nằm trong test-results/.
 */
import { existsSync } from "node:fs";
import { defineConfig } from "@playwright/test";

// File đứng trước được ưu tiên; .env.example bù các biến còn thiếu nên máy mới clone vẫn chạy được test.
for (const file of [".env.local", ".env", ".env.example"]) if (existsSync(file)) process.loadEnvFile(file);

export default defineConfig({
  testDir: "./e2e",
  timeout: 30_000,
  fullyParallel: false,
  workers: 1,
  reporter: [["list"]],
  use: {
    baseURL: process.env.E2E_BASE_URL,
    channel: "chrome",
    viewport: { width: 1280, height: 800 },
    locale: "vi-VN",
    screenshot: "on",
  },
  webServer: {
    command: "npm run build && npm run start",
    url: process.env.E2E_BASE_URL,
    // Trỏ vào backend giả để test không bao giờ chạm API thật.
    env: { API_URL: process.env.E2E_API_URL!, PROVINCES_API_URL: process.env.E2E_API_URL! },
    reuseExistingServer: true,
    timeout: 180_000,
  },
});
