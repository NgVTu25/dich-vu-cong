/* DD-SCR-CIT-001 – Test màn hình Đăng ký (UT-S01..UT-S10). */
import { expect, test, type Page, type Route } from "@playwright/test";

const DON_VI: Record<string, { code: number; name: string }[]> = {
  "": [
    { code: 1, name: "Thành phố Hà Nội" },
    { code: 4, name: "Tỉnh Cao Bằng" },
  ],
  "1": [{ code: 4, name: "Phường Ba Đình" }],
  "4": [{ code: 1279, name: "Phường Thục Phán" }],
};
const VALID = {
  hoTen: "Hoàng Thị E2E",
  soCccd: "001090000009",
  soDienThoai: "0912345678",
  email: "e2e@example.com",
  matKhau: "Matkhau1",
  diaChiChiTiet: "Số 1 Hoàng Hoa Thám",
};
const BUSY = "Hệ thống đang bận, vui lòng thử lại sau.";
const MISMATCH = "Mật khẩu xác nhận không khớp.";
type Mock = { fail?: "tinh" | "xa"; choXaCuaTinh1?: Promise<void> };

const input = (page: Page, name: string) => page.locator(`[name="${name}"]`);
const field = (page: Page, name: string) => page.locator("label", { has: input(page, name) });
const luaChonXa = (page: Page, name: string) => input(page, "maXa").locator("option", { hasText: name });
const submit = (page: Page) => page.getByRole("button", { name: "Đăng ký" }).click();

async function setup(page: Page, mock: Mock = {}, respond = (r: Route) => r.fulfill({ status: 201, json: {} })) {
  const posted: unknown[] = [];
  await page.route(/\/tinh-thanh(\/\d*)?$/, async (r) => {
    const maTinh =
      r
        .request()
        .url()
        .match(/\/tinh-thanh\/(\d+)/)?.[1] ?? "";
    if (mock.fail === (maTinh ? "xa" : "tinh")) return r.fulfill({ status: 500 });
    if (maTinh === "1") await mock.choXaCuaTinh1;
    return r.fulfill({ json: maTinh ? { wards: DON_VI[maTinh] } : DON_VI[""] });
  });
  await page.route("**/api/xac-thuc/dang-ky", (r) => {
    posted.push(r.request().postDataJSON());
    return respond(r);
  });
  await page.goto("/dang-ky");
  return posted;
}

async function fillAndSubmit(page: Page, override: Record<string, string> = {}) {
  const values = { ...VALID, xacNhanMatKhau: override.matKhau ?? VALID.matKhau, ...override };
  for (const [name, value] of Object.entries(values)) await input(page, name).fill(value);
  await input(page, "maTinh").selectOption("1");
  await input(page, "maXa").selectOption("4");
  await submit(page);
}

test("UT-S01 đăng ký hợp lệ gửi đúng dữ liệu, chuyển sang đăng nhập và hiện MSG-I005", async ({ page }) => {
  const posted = await setup(page);
  await fillAndSubmit(page, { hoTen: `  ${VALID.hoTen}  `, email: "E2E@Example.COM" });
  await expect(page).toHaveURL("/dang-nhap?daDangKy=1");
  await expect(page.getByTestId("form-notice")).toContainText("Đăng ký thành công.");
  const diaChi = { maTinh: 1, tenTinh: "Thành phố Hà Nội", maXa: 4, tenXa: "Phường Ba Đình" };
  expect(posted).toEqual([{ ...VALID, ...diaChi }]);
});

test("UT-S02 đổi tỉnh thì xóa xã đã chọn; phản hồi muộn của tỉnh cũ không ghi đè", async ({ page }) => {
  const mock: Mock = {};
  await setup(page, mock);
  const [tinh, xa] = [input(page, "maTinh"), input(page, "maXa")];
  await expect(xa).toBeDisabled();
  await tinh.selectOption("1");
  await xa.selectOption("4");
  await tinh.selectOption("4");
  await expect(xa).toHaveValue("");
  await expect(luaChonXa(page, "Phường Thục Phán")).toHaveCount(1);

  let release!: () => void;
  mock.choXaCuaTinh1 = new Promise((resolve) => (release = resolve));
  await tinh.selectOption("1");
  await tinh.selectOption("4");
  await expect(luaChonXa(page, "Phường Thục Phán")).toHaveCount(1);
  const late = page.waitForResponse(/\/tinh-thanh\/1/);
  release();
  await (await late).finished();
  await page.evaluate(() => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r))));
  await expect(luaChonXa(page, "Phường Ba Đình")).toHaveCount(0);
});

for (const [id, fail, label] of [
  ["UT-S03", "tinh", "Tỉnh/Thành phố"],
  ["UT-S04", "xa", "Phường/Xã"],
] as const) {
  test(`${id} lỗi tải ${label} hiện MSG-E009, Thử lại thì chọn được`, async ({ page }) => {
    const mock: Mock = { fail };
    await setup(page, mock);
    if (fail === "xa") await input(page, "maTinh").selectOption("1");
    const error = page.getByText(`Không tải được danh sách ${label}, vui lòng thử lại.`);
    await expect(error).toBeVisible();
    await expect(input(page, "maXa")).toBeDisabled();
    mock.fail = undefined;
    await page.getByRole("button", { name: "Thử lại" }).click();
    await input(page, fail === "xa" ? "maXa" : "maTinh").selectOption("4");
    await expect(error).toHaveCount(0);
  });
}

test("UT-S05 bỏ trống toàn bộ: lỗi từng ô, không gọi API, focus ô đầu", async ({ page }) => {
  const posted = await setup(page);
  await submit(page);
  for (const f of [
    "Họ và tên",
    "Số CCCD",
    "Số điện thoại",
    "Email",
    "Mật khẩu",
    "Xác nhận mật khẩu",
    "Địa chỉ chi tiết",
  ])
    await expect(page.getByText(`Vui lòng nhập ${f}.`, { exact: true })).toBeVisible();
  for (const f of ["Tỉnh/Thành phố", "Phường/Xã"]) await expect(page.getByText(`Vui lòng chọn ${f}.`)).toBeVisible();
  await expect(input(page, "hoTen")).toBeFocused();
  expect(posted).toHaveLength(0);
});

const PASSWORD = "Mật khẩu phải từ 8 đến 72 ký tự, gồm chữ hoa, chữ thường và chữ số, không dùng chữ có dấu.";
const invalid: [string, Record<string, string>, Record<string, string>][] = [
  ["họ tên 151 ký tự", { hoTen: "a".repeat(151) }, { hoTen: "Họ và tên không được vượt quá 150 ký tự." }],
  ["CCCD 11 số", { soCccd: "1".repeat(11) }, { soCccd: "Số CCCD không đúng định dạng." }],
  ["CCCD 13 số", { soCccd: "1".repeat(13) }, { soCccd: "Số CCCD không đúng định dạng." }],
  ["CCCD có chữ", { soCccd: "00109000000a" }, { soCccd: "Số CCCD không đúng định dạng." }],
  [
    "điện thoại không bắt đầu bằng 0",
    { soDienThoai: "9912345678" },
    { soDienThoai: "Số điện thoại không đúng định dạng." },
  ],
  ["điện thoại 9 số", { soDienThoai: "091234567" }, { soDienThoai: "Số điện thoại không đúng định dạng." }],
  ["email thiếu tên miền", { email: "e2e@" }, { email: "Email không đúng định dạng." }],
  ["email 151 ký tự", { email: `${"a".repeat(139)}@example.com` }, { email: "Email không được vượt quá 150 ký tự." }],
  ["mật khẩu 7 ký tự", { matKhau: "Matkha1" }, { matKhau: PASSWORD }],
  ["mật khẩu 73 ký tự", { matKhau: `Aa1${"a".repeat(70)}` }, { matKhau: PASSWORD }],
  ["mật khẩu thiếu chữ hoa", { matKhau: "matkhau1" }, { matKhau: PASSWORD }],
  ["mật khẩu thiếu chữ thường", { matKhau: "MATKHAU1" }, { matKhau: PASSWORD }],
  ["mật khẩu thiếu chữ số", { matKhau: "Matkhauu" }, { matKhau: PASSWORD }],
  ["mật khẩu có dấu", { matKhau: "Mậtkhẩu1" }, { matKhau: PASSWORD }],
  [
    "địa chỉ 256 ký tự",
    { diaChiChiTiet: "a".repeat(256) },
    { diaChiChiTiet: "Địa chỉ chi tiết không được vượt quá 255 ký tự." },
  ],
  ["UT-S06 xác nhận mật khẩu khác", { xacNhanMatKhau: "Matkhau2" }, { xacNhanMatKhau: MISMATCH }],
  [
    "thiếu họ tên và xác nhận mật khẩu khác",
    { hoTen: "", xacNhanMatKhau: "Matkhau2" },
    { hoTen: "Vui lòng nhập Họ và tên.", xacNhanMatKhau: MISMATCH },
  ],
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
  const edge = { hoTen: "a".repeat(150), matKhau: `Aa1${"a".repeat(69)}`, diaChiChiTiet: "b".repeat(255) };
  await fillAndSubmit(page, edge);
  await expect(page.getByRole("button", { name: "Đang xử lý..." })).toBeDisabled();
  release();
  await expect(page).toHaveURL("/dang-nhap?daDangKy=1");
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
  const fields = { soCccd: "Số CCCD không đúng định dạng." };
  await setup(page, {}, (r) => r.fulfill({ status: 400, json: { message: "Dữ liệu không hợp lệ.", fields } }));
  await fillAndSubmit(page);
  await expect(field(page, "soCccd")).toContainText(fields.soCccd);
  await expect(page.getByTestId("form-error")).toHaveCount(0);
});
