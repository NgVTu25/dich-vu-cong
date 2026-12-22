/* Test duyệt tài khoản người dân của cán bộ (F-OFF-014), giả lập API. */
import { expect, test, type Page } from "@playwright/test";

const USER = { id: "1", username: "canbo1", fullName: "Lê Văn Cường", role: "OFFICER", agency: "Công an phường Ba Đình" };
const ROW = {
  id: "a1", fullName: "Nguyễn Thị Hòa", citizenId: "001090000009", phone: "0912345678", email: "hoa@example.com",
  createdAt: "2026-12-16T01:00:00Z", status: "PENDING", inRegistry: true,
};
const listOf = (...items: object[]) => ({ items, page: 0, size: 20, totalItems: items.length, totalPages: 1 });

async function signIn(page: Page) {
  await page.addInitScript(() => localStorage.setItem("tthc.officer.token", "token-e2e"));
  await page.route("**/api/auth/me", (r) => r.fulfill({ json: USER }));
}

test("Chưa đăng nhập thì chuyển về trang đăng nhập", async ({ page }) => {
  await page.goto("/tai-khoan");
  await expect(page).toHaveURL("/dang-nhap");
});

test("Danh sách hiện tài khoản chờ duyệt và lọc theo trạng thái", async ({ page }) => {
  await signIn(page);
  await page.route("**/api/tai-khoan-cong-dan?*", (r) =>
    r.fulfill({ json: r.request().url().includes("status=PENDING") ? listOf(ROW) : listOf() }));
  await page.goto("/");
  await page.getByRole("link", { name: "Duyệt tài khoản" }).click();
  await expect(page.getByTestId("account-row")).toContainText(["Nguyễn Thị Hòa"]);
  await expect(page.getByTestId("account-row")).toContainText("16/12/2026 08:00");
  await page.getByTestId("status-filter").selectOption("REJECTED");
  await expect(page.getByText("Không có tài khoản.")).toBeVisible();
});

test("Phiên hết hạn giữa chừng (401) thì xóa token và về trang đăng nhập", async ({ page }) => {
  await signIn(page);
  await page.route("**/api/tai-khoan-cong-dan?*", (r) => r.fulfill({ status: 401, json: {} }));
  await page.goto("/tai-khoan");
  await expect(page).toHaveURL("/dang-nhap");
  expect(await page.evaluate(() => localStorage.getItem("tthc.officer.token"))).toBeNull();
});
