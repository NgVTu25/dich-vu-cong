/*
 * DD-SCR-OFF-006 – đăng nhập cán bộ (UT-S33, UT-S34) và phiên làm việc. API xác thực (officer-api) được giả lập.
 */
import { expect, test, type Page, type Route } from "@playwright/test";

const API = "http://localhost:8082/api/auth";
const TOKEN_KEY = "tthc.officer.token";
const USER = { id: "1", username: "canbo1", fullName: "Lê Văn Cường", role: "OFFICER", agency: "Công an phường Ba Đình" };
const ok = (route: Route) => route.fulfill({ json: { accessToken: "token-e2e", expiresAt: "2099-01-01T00:00:00Z", user: USER } });

const token = (page: Page) => page.evaluate((k) => localStorage.getItem(k), TOKEN_KEY);
const header = (page: Page) => page.getByRole("banner");

async function fillLogin(page: Page, username: string, password: string) {
  await page.getByLabel("Tên đăng nhập").fill(username);
  await page.getByLabel("Mật khẩu").fill(password);
  await page.getByRole("button", { name: "Đăng nhập" }).click();
}

async function login(page: Page, respond: (route: Route) => Promise<void> = ok) {
  await page.route(`${API}/login`, respond);
  await page.goto("/dang-nhap");
  await fillLogin(page, USER.username, "Canbo@123");
}

/** Trang chủ hiện đủ họ tên, vai trò và cơ quan. */
async function expectHome(page: Page) {
  await expect(page).toHaveURL(/:3001\/$/);
  await expect(page.getByRole("main")).toContainText(`Xin chào ${USER.fullName} (${USER.role} · ${USER.agency}).`);
}

test.describe("SCR-OFF-006 Đăng nhập cán bộ", () => {
  test("Đăng nhập thành công về trang chủ, hiện họ tên, vai trò, cơ quan", async ({ page }) => {
    await login(page);
    await expectHome(page);
    await expect(header(page)).toContainText(USER.fullName);
    expect(await token(page)).toBe("token-e2e");
  });

  test("UT-S33 đăng xuất về trang đăng nhập", async ({ page }) => {
    await login(page);
    await header(page).getByRole("button", { name: "Đăng xuất" }).click();
    await expect(page).toHaveURL(/\/dang-nhap$/);
    await expect(header(page)).not.toContainText(USER.fullName);
    expect(await token(page)).toBeNull();
  });

  test("UT-S34 sai mật khẩu và tài khoản người dân bị từ chối", async ({ page }) => {
    const wrong = "Sai tên đăng nhập hoặc mật khẩu";
    const forbidden = "Tài khoản không có quyền truy cập phân hệ này";
    await page.route(`${API}/login`, (r) =>
      r.request().postDataJSON().username === USER.username
        ? r.fulfill({ status: 401, json: { message: wrong } })
        : r.fulfill({ status: 403, json: { message: forbidden } }),
    );
    await page.goto("/dang-nhap");
    await fillLogin(page, USER.username, "sai-mat-khau");
    await expect(page.getByTestId("form-error")).toHaveText(wrong);
    await fillLogin(page, "001090000001", "Congdan@123");
    await expect(page.getByTestId("form-error")).toHaveText(forbidden);
    await expect(page).toHaveURL(/\/dang-nhap$/);
    expect(await token(page)).toBeNull();
  });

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
    await expectHome(page);
    await page.reload();
    await expectHome(page);
    expect(sent).toEqual(["Bearer token-e2e"]);
  });

  test("/me trả 401 thì xóa token và hiện header chưa đăng nhập", async ({ page }) => {
    await page.route(`${API}/me`, (r) => r.fulfill({ status: 401, json: { message: "Phiên đã hết hạn" } }));
    await login(page);
    await expectHome(page);
    await page.reload();
    await expect(header(page).getByRole("link", { name: "Đăng nhập" })).toBeVisible();
    await expect(header(page)).not.toContainText(USER.fullName);
    expect(await token(page)).toBeNull();
  });
});
