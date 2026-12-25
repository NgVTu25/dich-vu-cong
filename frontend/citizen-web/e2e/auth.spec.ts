/* Test đăng nhập và phiên làm việc của người dân. */
import { expect, test, type Page, type Route } from "@playwright/test";

const USER = { id: "1", tenDangNhap: "001090000001", hoTen: "Nguyễn Văn An", vaiTro: "CITIZEN" };
const ok = (r: Route) => r.fulfill({ json: { hetHanLuc: "2099-01-01T00:00:00Z", nguoiDung: USER } });
const header = (page: Page) => page.getByRole("banner");

async function login(page: Page, respond: (r: Route) => Promise<void> = ok) {
  await page.route("**/api/xac-thuc/dang-nhap", respond);
  await page.goto("/dang-nhap");
  await page.getByLabel("Tên đăng nhập").fill(USER.tenDangNhap);
  await page.getByLabel("Mật khẩu").fill("mat-khau-gia-lap");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
}

test("UT-S11 trang đăng nhập không có tham số thì không hiện MSG-I005", async ({ page }) => {
  await page.goto("/dang-nhap");
  await expect(page.getByRole("heading", { name: "Đăng nhập công dân" })).toBeVisible();
  await expect(page.getByTestId("form-notice")).toHaveCount(0);
});

test("Đăng nhập thành công hiện họ tên, đăng xuất về trang đăng nhập", async ({ page }) => {
  await page.route("**/api/xac-thuc/dang-xuat", (r) => r.fulfill({ status: 204 }));
  await login(page);
  await expect(page).toHaveURL("/");
  await expect(header(page)).toContainText(USER.hoTen);
  await header(page).getByRole("button", { name: "Đăng xuất" }).click();
  await expect(page).toHaveURL("/dang-nhap");
  await expect(header(page).getByRole("link", { name: "Đăng nhập" })).toBeVisible();
});

const failures: [string, number, string][] = [
  ["Sai mật khẩu (401)", 401, "Sai tên đăng nhập hoặc mật khẩu"],
  ["UT-S29 tài khoản chờ duyệt (403)", 403, "Tài khoản đang chờ cán bộ duyệt. Vui lòng thử lại sau."],
  ["Lỗi mạng", 0, "Hệ thống đang bận, vui lòng thử lại sau."],
];
for (const [title, status, message] of failures) {
  test(`${title} hiện thông báo, ở lại trang đăng nhập`, async ({ page }) => {
    await login(page, (r) => (status ? r.fulfill({ status, json: { message } }) : r.abort()));
    await expect(page.getByTestId("form-error")).toHaveText(message);
    await expect(page).toHaveURL("/dang-nhap");
  });
}
