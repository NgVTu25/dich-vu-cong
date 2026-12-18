/*
 * Cấu hình Playwright cho phân hệ cán bộ. Cần docker compose, officer-api (8082), citizen-api (8081) và đã chạy
 * E2E của citizen-web. Dùng Google Chrome đã cài trên máy; ảnh evidence lưu theo biến EVIDENCE_DIR.
 */
import { defineConfig } from "@playwright/test";

export default defineConfig({
  testDir: "./e2e",
  timeout: 60_000,
  fullyParallel: false,
  workers: 1,
  reporter: [["list"]],
  use: {
    baseURL: "http://localhost:3001",
    channel: "chrome",
    viewport: { width: 1280, height: 800 },
    locale: "vi-VN",
  },
  webServer: {
    command: "npm run build && npm run start",
    url: "http://localhost:3001",
    reuseExistingServer: true,
    timeout: 180_000,
  },
});
