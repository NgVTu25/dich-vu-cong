/*
 * Tiện ích E2E cán bộ: đăng nhập, tạo tài khoản người dân qua citizen-api, chạy SQL trên CSDL local để dựng dữ
 * liệu, lưu ảnh evidence.
 */
import { execFileSync } from "node:child_process";
import path from "node:path";
import { expect, type Page } from "@playwright/test";

const EVIDENCE_DIR = process.env.EVIDENCE_DIR ?? path.resolve(__dirname, "../../../docs/evidence/latest");
export const CITIZEN_API = process.env.CITIZEN_API_URL ?? "http://localhost:8081";

export async function evidence(page: Page, name: string) {
  await page.screenshot({ path: path.join(EVIDENCE_DIR, `${name}.png`), fullPage: true });
}

export async function loginOfficer(page: Page) {
  await page.goto("/dang-nhap");
  await page.getByLabel("Tên đăng nhập").fill("canbo1");
  await page.getByLabel("Mật khẩu").fill("Canbo@123");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
  await expect(page.getByTestId("auth-nav")).toContainText("Lê Văn Cường");
}

export function sql(statement: string): string {
  return execFileSync("docker", ["exec", "tthc-postgres", "psql", "-U", "tthc", "-d", "tthc", "-tAc", statement], {
    encoding: "utf8",
  }).trim();
}

export function randomCitizenId(): string {
  return "0791" + String(Math.floor(Math.random() * 1e8)).padStart(8, "0");
}

export async function registerCitizen(citizenId: string, fullName: string) {
  const res = await fetch(`${CITIZEN_API}/api/auth/register`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      fullName,
      citizenId,
      phone: "0912345678",
      email: `${citizenId}@example.com`,
      password: "Matkhau1",
      provinceCode: 1,
      provinceName: "Thành phố Hà Nội",
      wardCode: 4,
      wardName: "Phường Ba Đình",
      addressDetail: "Số 1 phố Mới",
    }),
  });
  expect(res.status).toBe(201);
}

export async function citizenLogin(citizenId: string): Promise<{ status: number; message?: string }> {
  const res = await fetch(`${CITIZEN_API}/api/auth/login`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ username: citizenId, password: "Matkhau1" }),
  });
  const body = await res.json().catch(() => ({}));
  return { status: res.status, message: body.message };
}
