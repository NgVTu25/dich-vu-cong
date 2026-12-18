/*
 * DD-SCR-CIT-001 – Màn hình Đăng ký (UT-S01..UT-S11). API-CM-001/002 (provinces.open-api.vn) được giả lập;
 * API-CIT-001 dùng citizen-api thật trừ khi ghi khác.
 */
import { expect, test, type Page } from "@playwright/test";
import { evidence } from "./helpers";

const PROVINCES = [
  { code: 1, name: "Thành phố Hà Nội", division_type: "thành phố trung ương", codename: "ha_noi", phone_code: 24, wards: [] },
  { code: 4, name: "Tỉnh Cao Bằng", division_type: "tỉnh", codename: "cao_bang", phone_code: 206, wards: [] },
];
const WARDS: Record<string, { code: number; name: string }[]> = {
  "1": [{ code: 4, name: "Phường Ba Đình" }],
  "4": [{ code: 1279, name: "Phường Thục Phán" }],
};
const ERR = {
  required: (f: string) => `Vui lòng nhập ${f}.`,
  choose: (f: string) => `Vui lòng chọn ${f}.`,
};

async function mockProvinces(page: Page, opts: { provincesFailOnce?: boolean; wardsFail?: boolean } = {}) {
  let provinceCalls = 0;
  await page.route("https://provinces.open-api.vn/**", async (route) => {
    const url = new URL(route.request().url());
    const m = url.pathname.match(/\/api\/v2\/p\/(\d+)$/);
    if (m) {
      if (opts.wardsFail) return route.fulfill({ status: 500, body: "" });
      const p = PROVINCES.find((x) => x.code === Number(m[1]))!;
      return route.fulfill({ json: { ...p, wards: WARDS[m[1]] } });
    }
    provinceCalls++;
    if (opts.provincesFailOnce && provinceCalls === 1) return route.fulfill({ status: 500, body: "" });
    return route.fulfill({ json: PROVINCES });
  });
}

function uniqueCitizen() {
  const n = Date.now() % 1_000_000_000;
  return { cccd: String(800_000_000_000 + n), email: `e2e${n}@example.com` };
}

async function fillValid(page: Page, cccd: string, email: string) {
  await page.getByLabel("Họ và tên").fill("Hoàng Thị E2E");
  await page.getByLabel("Số CCCD").fill(cccd);
  await page.getByLabel("Số điện thoại").fill("0912345678");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Mật khẩu", { exact: true }).fill("Matkhau1");
  await page.getByLabel("Xác nhận mật khẩu").fill("Matkhau1");
  await page.getByLabel("Tỉnh/Thành phố").selectOption({ label: "Thành phố Hà Nội" });
  await page.getByLabel("Phường/Xã").selectOption({ label: "Phường Ba Đình" });
  await page.getByLabel("Địa chỉ chi tiết").fill("Số 1 Hoàng Hoa Thám");
}

const submit = (page: Page) => page.getByRole("button", { name: "Đăng ký" }).click();

test.describe("SCR-CIT-001 Đăng ký tài khoản", () => {
  test("UT-S01 đăng ký hợp lệ chuyển sang đăng nhập và hiện MSG-I005", async ({ page }) => {
    await mockProvinces(page);
    const { cccd, email } = uniqueCitizen();
    await page.goto("/dang-ky");
    await fillValid(page, cccd, email);
    await evidence(page, "06-dang-ky-nhap-du-lieu");
    await submit(page);
    await expect(page).toHaveURL(/\/dang-nhap\?registered=1$/);
    await expect(page.getByTestId("form-notice")).toHaveText("Đăng ký thành công. Tài khoản sẽ được cán bộ duyệt trước khi đăng nhập.");
    await evidence(page, "07-dang-ky-thanh-cong");
  });

  test("UT-S29 tài khoản vừa đăng ký chưa đăng nhập được (chờ duyệt)", async ({ page }) => {
    await mockProvinces(page);
    const { cccd, email } = uniqueCitizen();
    await page.goto("/dang-ky");
    await fillValid(page, cccd, email);
    await submit(page);
    await expect(page.getByTestId("form-notice")).toHaveText("Đăng ký thành công. Tài khoản sẽ được cán bộ duyệt trước khi đăng nhập.");
    await expect(page).toHaveURL(/\/dang-nhap\?registered=1$/);
    await page.getByLabel("Tên đăng nhập").fill(cccd);
    await page.locator('input[autocomplete="current-password"]').fill("Matkhau1");
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    await expect(page.getByTestId("form-error")).toHaveText("Tài khoản đang chờ cán bộ duyệt. Vui lòng thử lại sau.");
    await evidence(page, "17-dang-nhap-cho-duyet");
  });

  test("UT-S02 đổi tỉnh xóa lựa chọn xã và tải xã của tỉnh mới", async ({ page }) => {
    await mockProvinces(page);
    await page.goto("/dang-ky");
    const ward = page.getByLabel("Phường/Xã");
    await expect(ward).toBeDisabled();
    await page.getByLabel("Tỉnh/Thành phố").selectOption({ label: "Thành phố Hà Nội" });
    await ward.selectOption({ label: "Phường Ba Đình" });
    await page.getByLabel("Tỉnh/Thành phố").selectOption({ label: "Tỉnh Cao Bằng" });
    await expect(ward).toHaveValue("");
    await expect(ward.locator("option", { hasText: "Phường Thục Phán" })).toHaveCount(1);
    await expect(ward.locator("option", { hasText: "Phường Ba Đình" })).toHaveCount(0);
  });

  test("UT-S03 lỗi tải tỉnh hiện MSG-E009, Thử lại thì có danh sách", async ({ page }) => {
    await mockProvinces(page, { provincesFailOnce: true });
    await page.goto("/dang-ky");
    await expect(page.getByText("Không tải được danh sách Tỉnh/Thành phố, vui lòng thử lại.")).toBeVisible();
    await page.getByRole("button", { name: "Thử lại" }).click();
    await expect(page.getByLabel("Tỉnh/Thành phố").locator("option", { hasText: "Thành phố Hà Nội" })).toHaveCount(1);
  });

  test("UT-S04 lỗi tải xã hiện MSG-E009 và combobox xã vẫn khóa", async ({ page }) => {
    await mockProvinces(page, { wardsFail: true });
    await page.goto("/dang-ky");
    await page.getByLabel("Tỉnh/Thành phố").selectOption({ label: "Thành phố Hà Nội" });
    await expect(page.getByText("Không tải được danh sách Phường/Xã, vui lòng thử lại.")).toBeVisible();
    await expect(page.getByLabel("Phường/Xã")).toBeDisabled();
  });

  test("UT-S05 bỏ trống toàn bộ: lỗi từng ô, không gọi API", async ({ page }) => {
    await mockProvinces(page);
    let calls = 0;
    page.on("request", (r) => r.url().includes("/api/auth/register") && calls++);
    await page.goto("/dang-ky");
    await submit(page);
    for (const f of ["Họ và tên", "Số CCCD", "Số điện thoại", "Email", "Mật khẩu", "Địa chỉ chi tiết"]) {
      await expect(page.getByText(ERR.required(f), { exact: true })).toBeVisible();
    }
    await expect(page.getByText("Vui lòng nhập Xác nhận mật khẩu.")).toBeVisible();
    await expect(page.getByText(ERR.choose("Tỉnh/Thành phố"))).toBeVisible();
    await expect(page.getByText(ERR.choose("Phường/Xã"))).toBeVisible();
    await expect(page.getByLabel("Họ và tên")).toBeFocused();
    await evidence(page, "08-dang-ky-loi-du-lieu");
    expect(calls).toBe(0);
  });

  test("UT-S06 xác nhận mật khẩu khác thì báo MSG-E004", async ({ page }) => {
    await mockProvinces(page);
    let calls = 0;
    page.on("request", (r) => r.url().includes("/api/auth/register") && calls++);
    const { cccd, email } = uniqueCitizen();
    await page.goto("/dang-ky");
    await fillValid(page, cccd, email);
    await page.getByLabel("Xác nhận mật khẩu").fill("Matkhau2");
    await submit(page);
    await expect(page.getByText("Mật khẩu xác nhận không khớp.")).toBeVisible();
    expect(calls).toBe(0);
  });

  test("UT-S07 trùng CCCD hiện MSG-E005 và ở lại trang", async ({ page }) => {
    await mockProvinces(page);
    await page.goto("/dang-ky");
    await fillValid(page, "001090000001", uniqueCitizen().email);
    await submit(page);
    await expect(page.getByTestId("form-error")).toHaveText("Số CCCD hoặc Email đã được đăng ký trong hệ thống");
    await expect(page).toHaveURL(/\/dang-ky$/);
  });

  test("UT-S08 API trả 503 hiện message và mở khóa nút", async ({ page }) => {
    await mockProvinces(page);
    await page.route("**/api/auth/register", (r) =>
      r.fulfill({ status: 503, json: { status: 503, code: "MSG-E999", message: "Hệ thống đang bận, vui lòng thử lại sau." } }),
    );
    const { cccd, email } = uniqueCitizen();
    await page.goto("/dang-ky");
    await fillValid(page, cccd, email);
    await submit(page);
    await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
    await expect(page.getByRole("button", { name: "Đăng ký" })).toBeEnabled();
  });

  test("UT-S09 API trả 400 có fields: lỗi dưới ô, không có thông báo chung", async ({ page }) => {
    await mockProvinces(page);
    await page.route("**/api/auth/register", (r) =>
      r.fulfill({
        status: 400,
        json: { status: 400, code: "MSG-E006", message: "Dữ liệu không hợp lệ.", fields: { citizenId: "Số CCCD không đúng định dạng." } },
      }),
    );
    const { cccd, email } = uniqueCitizen();
    await page.goto("/dang-ky");
    await fillValid(page, cccd, email);
    await submit(page);
    await expect(page.getByText("Số CCCD không đúng định dạng.")).toBeVisible();
    await expect(page.getByTestId("form-error")).toHaveCount(0);
  });

  test("UT-S10 lỗi mạng hiện MSG-E999", async ({ page }) => {
    await mockProvinces(page);
    await page.route("**/api/auth/register", (r) => r.abort());
    const { cccd, email } = uniqueCitizen();
    await page.goto("/dang-ky");
    await fillValid(page, cccd, email);
    await submit(page);
    await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
  });

  test("UT-S11 trang đăng nhập không có tham số thì không hiện MSG-I005", async ({ page }) => {
    await page.goto("/dang-nhap");
    await expect(page.getByRole("heading", { name: "Đăng nhập" })).toBeVisible();
    await expect(page.getByTestId("form-notice")).toHaveCount(0);
  });
});
