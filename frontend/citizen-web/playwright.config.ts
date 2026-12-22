/* Cấu hình Playwright cho phân hệ người dân. */
import { existsSync } from "node:fs";
import { defineConfig } from "@playwright/test";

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
    command: `npm run build && npx next start -p ${new URL(process.env.E2E_BASE_URL!).port}`,
    url: process.env.E2E_BASE_URL,
    env: { API_URL: process.env.E2E_API_URL!, PROVINCES_API_URL: process.env.E2E_API_URL! },
    reuseExistingServer: false,
    timeout: 180_000,
  },
});
