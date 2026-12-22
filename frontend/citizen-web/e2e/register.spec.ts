/*
 * DD-SCR-CIT-001 – Màn hình Đăng ký (UT-S01..UT-S10) và các giá trị biên. API-CM-001/002
 * (provinces.open-api.vn) và API-CIT-001 đều được giả lập.
 */
import { expect, test, type Page, type Route } from "@playwright/test";

const REGISTER = "http://localhost:8081/api/auth/register";
const PROVINCES = [
  { code: 1, name: "Thành phố Hà Nội" },
  { code: 4, name: "Tỉnh Cao Bằng" },
];
const WARDS: Record<string, { code: number; name: string }[]> = {
  "1": [{ code: 4, name: "Phường Ba Đình" }],
  "4": [{ code: 1279, name: "Phường Thục Phán" }],
};
const BUSY = "Hệ thống đang bận, vui lòng thử lại sau.";
const SUCCESS = "Đăng ký thành công. Tài khoản sẽ được cán bộ duyệt trước khi đăng nhập.";

type Mock = { provincesFail?: boolean; wardsFail?: boolean; holdWardsOf1?: Promise<void> };

/** Giả lập danh mục và API đăng ký; trả về danh sách body đã POST. */
async function setup(page: Page, mock: Mock = {}, respond = (route: Route) => route.fulfill({ status: 201, json: {} })) {
  const posted: Record<string, unknown>[] = [];
  await page.route("https://provinces.open-api.vn/**", async (route) => {
    const code = new URL(route.request().url()).pathname.match(/\/api\/v2\/p\/(\d+)$/)?.[1];
    if (code ? mock.wardsFail : mock.provincesFail) return route.fulfill({ status: 500, body: "" });
    if (code === "1") await mock.holdWardsOf1;
    return route.fulfill({ json: code ? { wards: WARDS[code] } : PROVINCES });
  });
  await page.route(REGISTER, (route) => {
    posted.push(route.request().postDataJSON());
    return respond(route);
  });
  await page.goto("/dang-ky");
  return posted;
}

const input = (page: Page, name: string) => page.locator(`[name="${name}"]`);
const fieldBox = (page: Page, name: string) => page.locator("label", { has: input(page, name) });
const submit = (page: Page) => page.getByRole("button", { name: "Đăng ký" }).click();

async function fillValid(page: Page, override: Record<string, string> = {}) {
  const values = {
    fullName: "Hoàng Thị E2E",
    citizenId: "001090000009",
    phone: "0912345678",
    email: "e2e@example.com",
    password: "Matkhau1",
    confirmPassword: override.password ?? "Matkhau1",
    addressDetail: "Số 1 Hoàng Hoa Thám",
    ...override,
  };
  for (const [name, value] of Object.entries(values)) await input(page, name).fill(value);
  await input(page, "provinceCode").selectOption("1");
  await input(page, "wardCode").selectOption("4");
}

test.describe("SCR-CIT-001 Đăng ký tài khoản", () => {
  test("UT-S01 đăng ký hợp lệ gửi đúng dữ liệu, chuyển sang đăng nhập và hiện MSG-I005", async ({ page }) => {
    const posted = await setup(page);
    await fillValid(page, {
      fullName: "  Hoàng Thị E2E  ",
      email: "E2E.User@Example.COM",
      addressDetail: "  Số 1 Hoàng Hoa Thám  ",
    });
    await submit(page);
    await expect(page).toHaveURL(/\/dang-nhap\?registered=1$/);
    await expect(page.getByTestId("form-notice")).toHaveText(SUCCESS);
    expect(posted).toEqual([{
      fullName: "Hoàng Thị E2E",
      citizenId: "001090000009",
      phone: "0912345678",
      email: "e2e.user@example.com",
      password: "Matkhau1",
      provinceCode: 1,
      provinceName: "Thành phố Hà Nội",
      wardCode: 4,
      wardName: "Phường Ba Đình",
      addressDetail: "Số 1 Hoàng Hoa Thám",
    }]);
  });

  test("UT-S02 đổi tỉnh xóa lựa chọn xã và tải xã của tỉnh mới", async ({ page }) => {
    await setup(page);
    const ward = input(page, "wardCode");
    await expect(ward).toBeDisabled();
    await input(page, "provinceCode").selectOption("1");
    await ward.selectOption("4");
    await input(page, "provinceCode").selectOption("4");
    await expect(ward).toHaveValue("");
    await expect(ward.locator("option", { hasText: "Phường Thục Phán" })).toHaveCount(1);
    await expect(ward.locator("option", { hasText: "Phường Ba Đình" })).toHaveCount(0);
  });

  test("Phản hồi xã đến muộn của tỉnh cũ không ghi đè xã của tỉnh mới", async ({ page }) => {
    let release!: () => void;
    await setup(page, { holdWardsOf1: new Promise<void>((r) => (release = r)) });
    const ward = input(page, "wardCode");
    await input(page, "provinceCode").selectOption("1");
    await input(page, "provinceCode").selectOption("4");
    await expect(ward.locator("option", { hasText: "Phường Thục Phán" })).toHaveCount(1);
    const late = page.waitForResponse((r) => r.url().includes("/p/1?"));
    release();
    await (await late).finished();
    // Chờ trang xử lý xong phản hồi muộn (json + render) trước khi kiểm tra.
    await page.evaluate(() => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r))));
    await expect(ward.locator("option", { hasText: "Phường Thục Phán" })).toHaveCount(1);
    await expect(ward.locator("option", { hasText: "Phường Ba Đình" })).toHaveCount(0);
  });

  test("UT-S03 lỗi tải tỉnh hiện MSG-E009, Thử lại thì có danh sách", async ({ page }) => {
    const mock: Mock = { provincesFail: true };
    await setup(page, mock);
    await expect(page.getByText("Không tải được danh sách Tỉnh/Thành phố, vui lòng thử lại.")).toBeVisible();
    mock.provincesFail = false;
    await page.getByRole("button", { name: "Thử lại" }).click();
    await expect(input(page, "provinceCode").locator("option", { hasText: "Thành phố Hà Nội" })).toHaveCount(1);
    await expect(page.getByRole("button", { name: "Thử lại" })).toHaveCount(0);
  });

  test("UT-S04 lỗi tải xã khóa combobox xã, Thử lại thì chọn được", async ({ page }) => {
    const mock: Mock = { wardsFail: true };
    await setup(page, mock);
    const error = page.getByText("Không tải được danh sách Phường/Xã, vui lòng thử lại.");
    await input(page, "provinceCode").selectOption("1");
    await expect(error).toBeVisible();
    await expect(input(page, "wardCode")).toBeDisabled();
    mock.wardsFail = false;
    await page.getByRole("button", { name: "Thử lại" }).click();
    await expect(input(page, "wardCode")).toBeEnabled();
    await input(page, "wardCode").selectOption("4");
    await expect(error).toHaveCount(0);
  });

  test("UT-S05 bỏ trống toàn bộ: lỗi từng ô, không gọi API, focus ô đầu", async ({ page }) => {
    const posted = await setup(page);
    await submit(page);
    const texts = ["Họ và tên", "Số CCCD", "Số điện thoại", "Email", "Mật khẩu", "Xác nhận mật khẩu", "Địa chỉ chi tiết"];
    for (const f of texts) await expect(page.getByText(`Vui lòng nhập ${f}.`, { exact: true })).toBeVisible();
    for (const f of ["Tỉnh/Thành phố", "Phường/Xã"]) {
      await expect(page.getByText(`Vui lòng chọn ${f}.`, { exact: true })).toBeVisible();
    }
    await expect(input(page, "fullName")).toBeFocused();
    expect(posted).toHaveLength(0);
  });

  const E003 = "Mật khẩu phải từ 8 đến 72 ký tự, gồm chữ hoa, chữ thường và chữ số.";
  const format = (label: string) => `${label} không đúng định dạng.`;
  const tooLong = (label: string, max: number) => `${label} không được vượt quá ${max} ký tự.`;
  const invalid: [string, string, string, string][] = [
    ["họ tên 151 ký tự", "fullName", "a".repeat(151), tooLong("Họ và tên", 150)],
    ["CCCD 11 số", "citizenId", "1".repeat(11), format("Số CCCD")],
    ["CCCD 13 số", "citizenId", "1".repeat(13), format("Số CCCD")],
    ["CCCD có chữ", "citizenId", "00109000000a", format("Số CCCD")],
    ["điện thoại không bắt đầu bằng 0", "phone", "9912345678", format("Số điện thoại")],
    ["điện thoại 9 số", "phone", "091234567", format("Số điện thoại")],
    ["email thiếu tên miền", "email", "e2e@", format("Email")],
    ["email 151 ký tự", "email", `${"a".repeat(139)}@example.com`, tooLong("Email", 150)],
    ["mật khẩu 7 ký tự", "password", "Matkha1", E003],
    ["mật khẩu 73 ký tự", "password", `Aa1${"a".repeat(70)}`, E003],
    ["mật khẩu thiếu chữ hoa", "password", "matkhau1", E003],
    ["mật khẩu thiếu chữ thường", "password", "MATKHAU1", E003],
    ["mật khẩu thiếu chữ số", "password", "Matkhauu", E003],
    ["địa chỉ 256 ký tự", "addressDetail", "a".repeat(256), tooLong("Địa chỉ chi tiết", 255)],
  ];
  for (const [title, name, value, message] of invalid) {
    test(`Giá trị biên bị từ chối: ${title}`, async ({ page }) => {
      const posted = await setup(page);
      await fillValid(page, { [name]: value });
      await submit(page);
      await expect(fieldBox(page, name)).toContainText(message);
      await expect(page.locator("[aria-invalid]")).toHaveCount(1);
      expect(posted).toHaveLength(0);
    });
  }

  test("Giá trị đúng bằng biên được chấp nhận (họ tên 150, mật khẩu 72, địa chỉ 255)", async ({ page }) => {
    const posted = await setup(page);
    const edge = { fullName: "a".repeat(150), password: `Aa1${"a".repeat(69)}`, addressDetail: "b".repeat(255) };
    await fillValid(page, edge);
    await submit(page);
    await expect(page).toHaveURL(/\/dang-nhap\?registered=1$/);
    expect(posted).toEqual([expect.objectContaining(edge)]);
  });

  test("UT-S06 xác nhận mật khẩu khác thì báo MSG-E004", async ({ page }) => {
    const posted = await setup(page);
    await fillValid(page, { confirmPassword: "Matkhau2" });
    await submit(page);
    await expect(fieldBox(page, "confirmPassword")).toContainText("Mật khẩu xác nhận không khớp.");
    expect(posted).toHaveLength(0);
  });

  test("Họ tên bỏ trống và mật khẩu xác nhận không khớp: hiện cả hai lỗi", async ({ page }) => {
    const posted = await setup(page);
    await fillValid(page, { fullName: "", confirmPassword: "Matkhau2" });
    await submit(page);
    await expect(fieldBox(page, "fullName")).toContainText("Vui lòng nhập Họ và tên.");
    await expect(fieldBox(page, "confirmPassword")).toContainText("Mật khẩu xác nhận không khớp.");
    await expect(page.locator("[aria-invalid]")).toHaveCount(2);
    expect(posted).toHaveLength(0);
  });

  const apiErrors = [
    { title: "UT-S07 trùng CCCD (409) hiện message và ở lại trang", status: 409, message: "Số CCCD hoặc Email đã được đăng ký trong hệ thống" },
    { title: "UT-S08 API trả 503 hiện message và mở khóa nút", status: 503, message: BUSY },
  ];
  for (const { title, status, message } of apiErrors) {
    test(title, async ({ page }) => {
      await setup(page, {}, (r) => r.fulfill({ status, json: { message } }));
      await fillValid(page);
      await submit(page);
      await expect(page.getByTestId("form-error")).toHaveText(message);
      await expect(page.getByRole("button", { name: "Đăng ký" })).toBeEnabled();
      await expect(page).toHaveURL(/\/dang-ky$/);
    });
  }

  test("UT-S09 API trả 400 có fields: lỗi dưới ô, không có thông báo chung", async ({ page }) => {
    const message = "Số CCCD không đúng định dạng.";
    await setup(page, {}, (r) =>
      r.fulfill({ status: 400, json: { message: "Dữ liệu không hợp lệ.", fields: { citizenId: message } } }),
    );
    await fillValid(page);
    await submit(page);
    await expect(fieldBox(page, "citizenId")).toContainText(message);
    await expect(page.getByTestId("form-error")).toHaveCount(0);
  });

  test("UT-S10 lỗi mạng hiện MSG-E999", async ({ page }) => {
    await setup(page, {}, (r) => r.abort());
    await fillValid(page);
    await submit(page);
    await expect(page.getByTestId("form-error")).toHaveText(BUSY);
  });

  test("Đang gửi thì nút bị khóa và hiện Đang xử lý...", async ({ page }) => {
    let release!: () => void;
    const held = new Promise<void>((r) => (release = r));
    await setup(page, {}, async (r) => {
      await held;
      await r.fulfill({ status: 201, json: {} });
    });
    await fillValid(page);
    await submit(page);
    await expect(page.getByRole("button", { name: "Đang xử lý..." })).toBeDisabled();
    release();
    await expect(page).toHaveURL(/\/dang-nhap\?registered=1$/);
  });
});
