/*
 * Đăng nhập, giữ phiên sau khi tải lại trang và đăng xuất của người dân. API xác thực (citizen-api) được giả lập.
 */
import { expect, test, type Page, type Route } from "@playwright/test";

const API = "http://localhost:8081/api/auth";
const TOKEN_KEY = "tthc.citizen.token";
const USER = { id: "1", username: "001090000001", fullName: "Nguyễn Văn An", role: "CITIZEN" };
const ok = (route: Route) => route.fulfill({ json: { accessToken: "token-e2e", expiresAt: "2099-01-01T00:00:00Z", user: USER } });

const token = (page: Page) => page.evaluate((k) => localStorage.getItem(k), TOKEN_KEY);
const header = (page: Page) => page.getByRole("banner");

async function login(page: Page, respond: (route: Route) => Promise<void> = ok) {
  await page.route(`${API}/login`, respond);
  await page.goto("/dang-nhap");
  await page.getByLabel("Tên đăng nhập").fill(USER.username);
  await page.getByLabel("Mật khẩu").fill("Congdan@123");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
}

test.describe("Phân hệ người dân - đăng nhập và phiên làm việc", () => {
  test("UT-S11 trang đăng nhập không có tham số thì không hiện MSG-I005", async ({ page }) => {
    await page.goto("/dang-nhap");
    await expect(page.getByRole("heading", { name: "Đăng nhập công dân" })).toBeVisible();
    await expect(page.getByTestId("form-notice")).toHaveCount(0);
  });

  test("Đăng nhập thành công về trang chủ, hiện họ tên và lưu token", async ({ page }) => {
    await login(page);
    await expect(page).toHaveURL(/:3000\/$/);
    await expect(header(page)).toContainText(USER.fullName);
    expect(await token(page)).toBe("token-e2e");
  });

  const rejected = [
    { title: "Sai mật khẩu (401) hiện message", status: 401, message: "Sai tên đăng nhập hoặc mật khẩu" },
    { title: "UT-S29 tài khoản chờ duyệt (403) chưa đăng nhập được", status: 403, message: "Tài khoản đang chờ cán bộ duyệt. Vui lòng thử lại sau." },
  ];
  for (const { title, status, message } of rejected) {
    test(title, async ({ page }) => {
      await login(page, (r) => r.fulfill({ status, json: { message } }));
      await expect(page.getByTestId("form-error")).toHaveText(message);
      await expect(page).toHaveURL(/\/dang-nhap$/);
      expect(await token(page)).toBeNull();
    });
  }

  test("Lỗi mạng khi đăng nhập hiện MSG-E999", async ({ page }) => {
    await login(page, (r) => r.abort());
    await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
    await expect(page.getByRole("button", { name: "Đăng nhập" })).toBeEnabled();
  });

  test("Tải lại trang khôi phục phiên qua /me kèm Bearer token", async ({ page }) => {
    const sent: (string | undefined)[] = [];
    await page.route(`${API}/me`, (r) => {
      sent.push(r.request().headers().authorization);
      return r.fulfill({ json: USER });
    });
    await login(page);
    await expect(header(page)).toContainText(USER.fullName);
    await page.reload();
    await expect(header(page)).toContainText(USER.fullName);
    expect(sent).toEqual(["Bearer token-e2e"]);
  });

  test("/me trả 401 thì xóa token và hiện header chưa đăng nhập", async ({ page }) => {
    await page.route(`${API}/me`, (r) => r.fulfill({ status: 401, json: { message: "Phiên đã hết hạn" } }));
    await login(page);
    await expect(header(page)).toContainText(USER.fullName);
    await page.reload();
    await expect(header(page).getByRole("link", { name: "Đăng nhập" })).toBeVisible();
    await expect(header(page)).not.toContainText(USER.fullName);
    expect(await token(page)).toBeNull();
  });

  test("Đăng xuất xóa token và về trang đăng nhập", async ({ page }) => {
    await login(page);
    await header(page).getByRole("button", { name: "Đăng xuất" }).click();
    await expect(page).toHaveURL(/\/dang-nhap$/);
    await expect(header(page).getByRole("link", { name: "Đăng nhập" })).toBeVisible();
    expect(await token(page)).toBeNull();
  });
});
