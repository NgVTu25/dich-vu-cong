/* Test đăng nhập và phiên làm việc của cán bộ. */
import { expect, test, type Page, type Route } from "@playwright/test";

const USER = {
  id: "1",
  tenDangNhap: "canbo1",
  hoTen: "Lê Văn Cường",
  vaiTro: "OFFICER",
  donVi: "Công an phường Ba Đình",
};
const ok = (r: Route) => r.fulfill({ json: { hetHanLuc: "2099-01-01T00:00:00Z", nguoiDung: USER } });
const header = (page: Page) => page.getByRole("banner");

async function login(page: Page, respond: (r: Route) => Promise<void> = ok) {
  await page.route("**/api/xac-thuc/dang-nhap", respond);
  await page.goto("/dang-nhap");
  await page.getByLabel("Tên đăng nhập").fill(USER.tenDangNhap);
  await page.getByLabel("Mật khẩu").fill("mat-khau-gia-lap");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
}

test("UT-S33 đăng nhập thành công hiện họ tên, đăng xuất về trang đăng nhập", async ({ page }) => {
  await page.route("**/api/xac-thuc/dang-xuat", (r) => r.fulfill({ status: 204 }));
  await login(page);
  await expect(page).toHaveURL("/");
  await expect(page.getByRole("main")).toContainText(`Xin chào ${USER.hoTen} (${USER.vaiTro} · ${USER.donVi}).`);
  await header(page).getByRole("button", { name: "Đăng xuất" }).click();
  await expect(page).toHaveURL("/dang-nhap");
  await expect(header(page).getByRole("link", { name: "Đăng nhập" })).toBeVisible();
});

const failures: [string, number, string][] = [
  ["UT-S34 sai mật khẩu (401)", 401, "Sai tên đăng nhập hoặc mật khẩu"],
  ["UT-S34 tài khoản người dân (403)", 403, "Tài khoản không có quyền truy cập phân hệ này"],
  ["Lỗi mạng", 0, "Hệ thống đang bận, vui lòng thử lại sau."],
];
for (const [title, status, message] of failures) {
  test(`${title} hiện thông báo, ở lại trang đăng nhập`, async ({ page }) => {
    await login(page, (r) => (status ? r.fulfill({ status, json: { message } }) : r.abort()));
    await expect(page.getByTestId("form-error")).toHaveText(message);
    await expect(page).toHaveURL("/dang-nhap");
  });
}
