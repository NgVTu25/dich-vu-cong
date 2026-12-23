/* DD-SCR-CIT-001 – Test màn hình Đăng ký (UT-S01..UT-S10). */
import { expect, test, type Page, type Route } from "@playwright/test";

const PLACES: Record<string, { code: number; name: string }[]> = {
  "": [{ code: 1, name: "Thành phố Hà Nội" }, { code: 4, name: "Tỉnh Cao Bằng" }],
  "1": [{ code: 4, name: "Phường Ba Đình" }],
  "4": [{ code: 1279, name: "Phường Thục Phán" }],
};
const VALID = {
  fullName: "Hoàng Thị E2E", citizenId: "001090000009", phone: "0912345678", email: "e2e@example.com",
  password: "Matkhau1", addressDetail: "Số 1 Hoàng Hoa Thám",
};
const BUSY = "Hệ thống đang bận, vui lòng thử lại sau.";
const MISMATCH = "Mật khẩu xác nhận không khớp.";
type Mock = { fail?: "provinces" | "wards"; holdWardsOf1?: Promise<void> };

const input = (page: Page, name: string) => page.locator(`[name="${name}"]`);
const field = (page: Page, name: string) => page.locator("label", { has: input(page, name) });
const wardOption = (page: Page, name: string) => input(page, "wardCode").locator("option", { hasText: name });
const submit = (page: Page) => page.getByRole("button", { name: "Đăng ký" }).click();

async function setup(page: Page, mock: Mock = {}, respond = (r: Route) => r.fulfill({ status: 201, json: {} })) {
  const posted: unknown[] = [];
  await page.route(/\/p(\/\d*)?(\?.*)?$/, async (r) => {
    const code = r.request().url().match(/\/p\/(\d+)/)?.[1] ?? "";
    if (mock.fail === (code ? "wards" : "provinces")) return r.fulfill({ status: 500 });
    if (code === "1") await mock.holdWardsOf1;
    return r.fulfill({ json: code ? { wards: PLACES[code] } : PLACES[""] });
  });
  await page.route("**/api/auth/register", (r) => {
    posted.push(r.request().postDataJSON());
    return respond(r);
  });
  await page.goto("/dang-ky");
  return posted;
}

async function fillAndSubmit(page: Page, override: Record<string, string> = {}) {
  const values = { ...VALID, confirmPassword: override.password ?? VALID.password, ...override };
  for (const [name, value] of Object.entries(values)) await input(page, name).fill(value);
  await input(page, "provinceCode").selectOption("1");
  await input(page, "wardCode").selectOption("4");
  await submit(page);
}

test("UT-S01 đăng ký hợp lệ gửi đúng dữ liệu, chuyển sang đăng nhập và hiện MSG-I005", async ({ page }) => {
  const posted = await setup(page);
  await fillAndSubmit(page, { fullName: `  ${VALID.fullName}  `, email: "E2E@Example.COM" });
  await expect(page).toHaveURL("/dang-nhap?registered=1");
  await expect(page.getByTestId("form-notice")).toContainText("Đăng ký thành công.");
  const address = { provinceCode: 1, provinceName: "Thành phố Hà Nội", wardCode: 4, wardName: "Phường Ba Đình" };
  expect(posted).toEqual([{ ...VALID, ...address }]);
});

test("UT-S02 đổi tỉnh thì xóa xã đã chọn; phản hồi muộn của tỉnh cũ không ghi đè", async ({ page }) => {
  const mock: Mock = {};
  await setup(page, mock);
  const [province, ward] = [input(page, "provinceCode"), input(page, "wardCode")];
  await expect(ward).toBeDisabled();
  await province.selectOption("1");
  await ward.selectOption("4");
  await province.selectOption("4");
  await expect(ward).toHaveValue("");
  await expect(wardOption(page, "Phường Thục Phán")).toHaveCount(1);

  let release!: () => void;
  mock.holdWardsOf1 = new Promise((resolve) => (release = resolve));
  await province.selectOption("1");
  await province.selectOption("4");
  await expect(wardOption(page, "Phường Thục Phán")).toHaveCount(1);
  const late = page.waitForResponse(/\/p\/1/);
  release();
  await (await late).finished();
  await page.evaluate(() => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r))));
  await expect(wardOption(page, "Phường Ba Đình")).toHaveCount(0);
});

for (const [id, fail, label] of [["UT-S03", "provinces", "Tỉnh/Thành phố"], ["UT-S04", "wards", "Phường/Xã"]] as const) {
  test(`${id} lỗi tải ${label} hiện MSG-E009, Thử lại thì chọn được`, async ({ page }) => {
    const mock: Mock = { fail };
    await setup(page, mock);
    if (fail === "wards") await input(page, "provinceCode").selectOption("1");
    const error = page.getByText(`Không tải được danh sách ${label}, vui lòng thử lại.`);
    await expect(error).toBeVisible();
    await expect(input(page, "wardCode")).toBeDisabled();
    mock.fail = undefined;
    await page.getByRole("button", { name: "Thử lại" }).click();
    await input(page, fail === "wards" ? "wardCode" : "provinceCode").selectOption("4");
    await expect(error).toHaveCount(0);
  });
}

test("UT-S05 bỏ trống toàn bộ: lỗi từng ô, không gọi API, focus ô đầu", async ({ page }) => {
  const posted = await setup(page);
  await submit(page);
  for (const f of ["Họ và tên", "Số CCCD", "Số điện thoại", "Email", "Mật khẩu", "Xác nhận mật khẩu", "Địa chỉ chi tiết"])
    await expect(page.getByText(`Vui lòng nhập ${f}.`, { exact: true })).toBeVisible();
  for (const f of ["Tỉnh/Thành phố", "Phường/Xã"]) await expect(page.getByText(`Vui lòng chọn ${f}.`)).toBeVisible();
  await expect(input(page, "fullName")).toBeFocused();
  expect(posted).toHaveLength(0);
});

const PASSWORD = "Mật khẩu phải từ 8 đến 72 ký tự, gồm chữ hoa, chữ thường và chữ số, không dùng chữ có dấu.";
const invalid: [string, Record<string, string>, Record<string, string>][] = [
  ["họ tên 151 ký tự", { fullName: "a".repeat(151) }, { fullName: "Họ và tên không được vượt quá 150 ký tự." }],
  ["CCCD 11 số", { citizenId: "1".repeat(11) }, { citizenId: "Số CCCD không đúng định dạng." }],
  ["CCCD 13 số", { citizenId: "1".repeat(13) }, { citizenId: "Số CCCD không đúng định dạng." }],
  ["CCCD có chữ", { citizenId: "00109000000a" }, { citizenId: "Số CCCD không đúng định dạng." }],
  ["điện thoại không bắt đầu bằng 0", { phone: "9912345678" }, { phone: "Số điện thoại không đúng định dạng." }],
  ["điện thoại 9 số", { phone: "091234567" }, { phone: "Số điện thoại không đúng định dạng." }],
  ["email thiếu tên miền", { email: "e2e@" }, { email: "Email không đúng định dạng." }],
  ["email 151 ký tự", { email: `${"a".repeat(139)}@example.com` }, { email: "Email không được vượt quá 150 ký tự." }],
  ["mật khẩu 7 ký tự", { password: "Matkha1" }, { password: PASSWORD }],
  ["mật khẩu 73 ký tự", { password: `Aa1${"a".repeat(70)}` }, { password: PASSWORD }],
  ["mật khẩu thiếu chữ hoa", { password: "matkhau1" }, { password: PASSWORD }],
  ["mật khẩu thiếu chữ thường", { password: "MATKHAU1" }, { password: PASSWORD }],
  ["mật khẩu thiếu chữ số", { password: "Matkhauu" }, { password: PASSWORD }],
  ["mật khẩu có dấu", { password: "Mậtkhẩu1" }, { password: PASSWORD }],
  ["địa chỉ 256 ký tự", { addressDetail: "a".repeat(256) }, { addressDetail: "Địa chỉ chi tiết không được vượt quá 255 ký tự." }],
  ["UT-S06 xác nhận mật khẩu khác", { confirmPassword: "Matkhau2" }, { confirmPassword: MISMATCH }],
  ["thiếu họ tên và xác nhận mật khẩu khác", { fullName: "", confirmPassword: "Matkhau2" },
    { fullName: "Vui lòng nhập Họ và tên.", confirmPassword: MISMATCH }],
];
for (const [title, values, errors] of invalid) {
  test(`Bị từ chối, không gọi API: ${title}`, async ({ page }) => {
    const posted = await setup(page);
    await fillAndSubmit(page, values);
    for (const [name, message] of Object.entries(errors)) await expect(field(page, name)).toContainText(message);
    await expect(page.locator("[aria-invalid]")).toHaveCount(Object.keys(errors).length);
    expect(posted).toHaveLength(0);
  });
}

test("Giá trị đúng bằng biên được chấp nhận; nút bị khóa khi đang gửi", async ({ page }) => {
  let release!: () => void;
  const held = new Promise<void>((resolve) => (release = resolve));
  const posted = await setup(page, {}, (r) => held.then(() => r.fulfill({ status: 201, json: {} })));
  const edge = { fullName: "a".repeat(150), password: `Aa1${"a".repeat(69)}`, addressDetail: "b".repeat(255) };
  await fillAndSubmit(page, edge);
  await expect(page.getByRole("button", { name: "Đang xử lý..." })).toBeDisabled();
  release();
  await expect(page).toHaveURL("/dang-nhap?registered=1");
  expect(posted).toEqual([expect.objectContaining(edge)]);
});

const apiErrors: [string, number, string][] = [
  ["UT-S07 trùng CCCD (409)", 409, "Số CCCD hoặc Email đã được đăng ký trong hệ thống"],
  ["UT-S08 API trả 503", 503, BUSY],
  ["UT-S10 lỗi mạng", 0, BUSY],
];
for (const [title, status, message] of apiErrors) {
  test(`${title} hiện thông báo, ở lại trang và mở khóa nút`, async ({ page }) => {
    await setup(page, {}, (r) => (status ? r.fulfill({ status, json: { message } }) : r.abort()));
    await fillAndSubmit(page);
    await expect(page.getByTestId("form-error")).toHaveText(message);
    await expect(page.getByRole("button", { name: "Đăng ký" })).toBeEnabled();
    await expect(page).toHaveURL("/dang-ky");
  });
}

test("UT-S09 API trả 400 có fields: lỗi dưới ô, không có thông báo chung", async ({ page }) => {
  const fields = { citizenId: "Số CCCD không đúng định dạng." };
  await setup(page, {}, (r) => r.fulfill({ status: 400, json: { message: "Dữ liệu không hợp lệ.", fields } }));
  await fillAndSubmit(page);
  await expect(field(page, "citizenId")).toContainText(fields.citizenId);
  await expect(page.getByTestId("form-error")).toHaveCount(0);
});
