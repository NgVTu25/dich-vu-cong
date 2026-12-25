/* Test đăng nhập và phiên làm việc của người dân. */
import { expect, test, type Page, type Route } from "@playwright/test";

const USER = { id: "1", tenDangNhap: "001090000001", hoTen: "Nguyễn Văn An", vaiTro: "CITIZEN" };
const ok = (r: Route) => r.fulfill({ json: { token: "token-e2e", hetHanLuc: "2099-01-01T00:00:00Z", nguoiDung: USER } });
const token = (page: Page) => page.evaluate(() => localStorage.getItem("tthc.citizen.token"));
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

test("Đăng nhập thành công lưu token, đăng xuất xóa token", async ({ page }) => {
  await login(page);
  await expect(page).toHaveURL("/");
  await expect(header(page)).toContainText(USER.hoTen);
  expect(await token(page)).toBe("token-e2e");
  await header(page).getByRole("button", { name: "Đăng xuất" }).click();
  await expect(page).toHaveURL("/dang-nhap");
  await expect(header(page).getByRole("link", { name: "Đăng nhập" })).toBeVisible();
  expect(await token(page)).toBeNull();
});

const failures: [string, number, string][] = [
  ["Sai mật khẩu (401)", 401, "Sai tên đăng nhập hoặc mật khẩu"],
  ["UT-S29 tài khoản chờ duyệt (403)", 403, "Tài khoản đang chờ cán bộ duyệt. Vui lòng thử lại sau."],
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
  await page.route("**/api/xac-thuc/toi", (r) => {
    sent.push(r.request().headers().authorization);
    return expired ? r.fulfill({ status: 401, json: {} }) : r.fulfill({ json: USER });
  });
  await login(page);
  await expect(page).toHaveURL("/");
  await page.reload();
  await expect(header(page)).toContainText(USER.hoTen);
  expect(new Set(sent)).toEqual(new Set(["Bearer token-e2e"]));
  expired = true;
  await page.reload();
  await expect(header(page).getByRole("link", { name: "Đăng nhập" })).toBeVisible();
  expect(await token(page)).toBeNull();
});

test("Token cũ hết hạn không chặn đăng nhập lại; request đăng nhập không gửi token", async ({ page }) => {
  await page.addInitScript(() => localStorage.setItem("tthc.citizen.token", "token-cu"));
  // Lỗi 502 khi mở trang: chưa biết token còn hạn hay không nên phải giữ lại.
  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ status: 502, json: {} }));
  await page.goto("/dang-nhap");
  await expect(header(page).getByRole("link", { name: "Đăng nhập" })).toBeVisible();
  expect(await token(page)).toBe("token-cu");
  // Backend trả 401 cho mọi request kèm token hết hạn, kể cả đường dẫn công khai.
  await login(page, (r) => (r.request().headers().authorization ? r.fulfill({ status: 401 }) : ok(r)));
  await expect(page).toHaveURL("/");
  await expect(header(page)).toContainText(USER.hoTen);
});
