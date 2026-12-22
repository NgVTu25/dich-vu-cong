/* Cấu hình Playwright cho phân hệ người dân. */
import { defineConfig } from "@playwright/test";

export default defineConfig({
  testDir: "./e2e",
  workers: 1,
  use: { channel: "chrome", locale: "vi-VN", screenshot: "on" },
  webServer: { command: "npm run build && npm run start", port: 3000, reuseExistingServer: true, timeout: 180_000 },
});
