/* Test đăng nhập và phiên làm việc của cán bộ. */
import { expect, test, type Page, type Route } from "@playwright/test";

const USER = { id: "1", username: "canbo1", fullName: "Lê Văn Cường", role: "OFFICER", agency: "Công an phường Ba Đình" };
const ok = (r: Route) => r.fulfill({ json: { accessToken: "token-e2e", expiresAt: "2099-01-01T00:00:00Z", user: USER } });
const token = (page: Page) => page.evaluate(() => localStorage.getItem("tthc.officer.token"));
const header = (page: Page) => page.getByRole("banner");

async function login(page: Page, respond: (r: Route) => Promise<void> = ok) {
  await page.route("**/api/auth/login", respond);
  await page.goto("/dang-nhap");
  await page.getByLabel("Tên đăng nhập").fill(USER.username);
  await page.getByLabel("Mật khẩu").fill("mat-khau-gia-lap");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
}

test("UT-S33 đăng nhập thành công lưu token, đăng xuất xóa token", async ({ page }) => {
  await login(page);
  await expect(page).toHaveURL("/");
  await expect(page.getByRole("main")).toContainText(`Xin chào ${USER.fullName} (${USER.role} · ${USER.agency}).`);
  expect(await token(page)).toBe("token-e2e");
  await header(page).getByRole("button", { name: "Đăng xuất" }).click();
  await expect(page).toHaveURL("/dang-nhap");
  await expect(header(page).getByRole("link", { name: "Đăng nhập" })).toBeVisible();
  expect(await token(page)).toBeNull();
});

const failures: [string, number, string][] = [
  ["UT-S34 sai mật khẩu (401)", 401, "Sai tên đăng nhập hoặc mật khẩu"],
  ["UT-S34 tài khoản người dân (403)", 403, "Tài khoản không có quyền truy cập phân hệ này"],
  ["Lỗi mạng", 0, "Hệ thống đang bận, vui lòng thử lại sau."],
];
for (const [title, status, message] of failures) {
  test(`${title} hiện thông báo, không lưu token`, async ({ page }) => {
    await login(page, (r) => (status ? r.fulfill({ status, json: { message } }) : r.abort()));
    await expect(page.getByTestId("form-error")).toHaveText(message);
    await expect(page).toHaveURL("/dang-nhap");
    expect(await token(page)).toBeNull();
  });
}

test("Tải lại trang giữ phiên bằng Bearer token; /me trả 401 thì xóa token", async ({ page }) => {
  let expired = false;
  const sent: (string | undefined)[] = [];
  await page.route("**/api/auth/me", (r) => {
    sent.push(r.request().headers().authorization);
    return expired ? r.fulfill({ status: 401, json: {} }) : r.fulfill({ json: USER });
  });
  await login(page);
  await expect(page).toHaveURL("/");
  await page.reload();
  await expect(header(page)).toContainText(USER.fullName);
  expect(new Set(sent)).toEqual(new Set(["Bearer token-e2e"]));
  expired = true;
  await page.reload();
  await expect(header(page).getByRole("link", { name: "Đăng nhập" })).toBeVisible();
  expect(await token(page)).toBeNull();
});

test("Lỗi mạng khi tải lại trang không làm mất token", async ({ page }) => {
  await login(page);
  await expect(page).toHaveURL("/");
  await page.route("**/api/auth/me", (r) => r.abort());
  await page.reload();
  await expect(header(page).getByRole("link", { name: "Đăng nhập" })).toBeVisible();
  expect(await token(page)).toBe("token-e2e");
});
