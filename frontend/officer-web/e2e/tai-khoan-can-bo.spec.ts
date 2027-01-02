/* Test màn quản trị tài khoản cán bộ (SCR-OFF-014), giả lập API. */
import { expect, test, type Page } from "@playwright/test";

const ADMIN = {
  id: "1",
  tenDangNhap: "admin",
  hoTen: "Quản trị hệ thống",
  vaiTro: "ADMIN",
  donVi: "Công an phường Ba Đình",
};
const CAN_BO = {
  id: "c1",
  tenDangNhap: "canbo1",
  hoTen: "Lê Văn Cường",
  donVi: "Công an phường Ba Đình",
  trangThai: "ACTIVE",
  ngayTao: "2026-12-16T01:00:00Z",
};
const trangKetQua = (...danhSach: object[]) => ({
  danhSach,
  trang: 0,
  kichThuoc: 20,
  tongSo: danhSach.length,
  tongSoTrang: danhSach.length ? 1 : 0,
});
type TraLoi = { status?: number; json?: object };

/** Trả về các lần gọi ghi (POST) và số lần tải danh sách. */
async function moTrang(
  page: Page,
  danhSach: () => TraLoi,
  ghi: (duongDan: string) => TraLoi = () => ({ status: 204 }),
) {
  const daGui: { duongDan: string; than: unknown }[] = [];
  const dem = { tai: 0 };
  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: ADMIN }));
  await page.route(/\/api\/tai-khoan-can-bo/, (r) => {
    const yeuCau = r.request();
    const duongDan = new URL(yeuCau.url()).pathname;
    if (yeuCau.method() === "GET") {
      dem.tai++;
      return r.fulfill(danhSach());
    }
    daGui.push({ duongDan, than: yeuCau.postData() ? yeuCau.postDataJSON() : null });
    return r.fulfill(ghi(duongDan));
  });
  await page.goto("/tai-khoan-can-bo");
  return { daGui, dem };
}

test("UT-S120 tạo tài khoản: xác nhận không khớp, lỗi từ API, rồi thành công", async ({ page }) => {
  let lan = 0;
  const { daGui } = await moTrang(
    page,
    () => ({ json: trangKetQua(CAN_BO) }),
    () => {
      lan++;
      if (lan === 1)
        return { status: 400, json: { message: "Dữ liệu không hợp lệ.", fields: { matKhau: "Mật khẩu yếu." } } };
      if (lan === 2) return { status: 409, json: { message: "Tên đăng nhập đã tồn tại." } };
      return { status: 204 };
    },
  );
  const form = page.getByTestId("create-form");
  const nhap = async (xacNhan: string) => {
    await form.getByLabel("Tên đăng nhập").fill("CanBo2");
    await form.getByLabel("Họ và tên").fill("Trần Thị B");
    await form.locator("[name=matKhau]").fill("Matkhau@123");
    await form.getByLabel("Xác nhận mật khẩu").fill(xacNhan);
    await form.getByRole("button", { name: "Tạo tài khoản" }).click();
  };

  await nhap("khac");
  await expect(form.getByText("Mật khẩu xác nhận không khớp.")).toBeVisible();
  expect(daGui).toHaveLength(0);
  await nhap("Matkhau@123");
  await expect(form.getByText("Mật khẩu yếu.")).toBeVisible();
  await nhap("Matkhau@123");
  await expect(page.getByText("Tên đăng nhập đã tồn tại.")).toBeVisible();
  await nhap("Matkhau@123");
  await expect(page.getByTestId("form-notice")).toHaveText("Đã tạo tài khoản canbo2.");
  await expect(form.getByLabel("Tên đăng nhập")).toHaveValue("");
  expect(daGui[2]).toEqual({
    duongDan: "/api/tai-khoan-can-bo",
    than: { tenDangNhap: "CanBo2", hoTen: "Trần Thị B", donVi: "", matKhau: "Matkhau@123" },
  });
});

test("UT-S121 khóa, mở khóa và đặt lại mật khẩu", async ({ page }) => {
  let trangThai = "ACTIVE";
  const { daGui, dem } = await moTrang(
    page,
    () => ({ json: trangKetQua({ ...CAN_BO, trangThai }) }),
    (duongDan) => {
      if (duongDan.endsWith("/mo-khoa")) trangThai = "ACTIVE";
      else if (duongDan.endsWith("/khoa")) trangThai = "LOCKED";
      return { status: 204 };
    },
  );
  const hang = page.getByTestId("officer-row");
  await expect(hang).toContainText("Đang hoạt động");

  page.once("dialog", (d) => d.dismiss());
  await hang.getByRole("button", { name: "Khóa", exact: true }).click();
  expect(daGui).toHaveLength(0);
  page.once("dialog", (d) => d.accept());
  await hang.getByRole("button", { name: "Khóa", exact: true }).click();
  await expect(hang).toContainText("Đã khóa");
  await expect(page.getByTestId("form-notice")).toHaveText("Đã khóa tài khoản canbo1.");
  await hang.getByRole("button", { name: "Mở khóa" }).click();
  await expect(hang).toContainText("Đang hoạt động");

  await hang.getByRole("button", { name: "Đặt lại mật khẩu" }).click();
  const form = page.getByTestId("reset-form");
  await form.getByLabel("Mật khẩu mới", { exact: true }).fill("Matkhau@456");
  await form.getByLabel("Xác nhận mật khẩu mới").fill("Matkhau@456");
  await form.getByRole("button", { name: "Lưu mật khẩu" }).click();
  await expect(form).toHaveCount(0);
  await expect(page.getByTestId("form-notice")).toHaveText("Đã đặt lại mật khẩu của tài khoản canbo1.");

  expect(daGui).toEqual([
    { duongDan: "/api/tai-khoan-can-bo/c1/khoa", than: null },
    { duongDan: "/api/tai-khoan-can-bo/c1/mo-khoa", than: null },
    { duongDan: "/api/tai-khoan-can-bo/c1/dat-lai-mat-khau", than: { matKhau: "Matkhau@456" } },
  ]);
  await expect.poll(() => dem.tai).toBeGreaterThanOrEqual(4);
});

test("Đặt lại mật khẩu: xác nhận không khớp và mật khẩu yếu thì giữ form, lỗi không hiện ở form tạo", async ({
  page,
}) => {
  const { daGui } = await moTrang(
    page,
    () => ({ json: trangKetQua(CAN_BO) }),
    () => ({ status: 400, json: { message: "Dữ liệu không hợp lệ.", fields: { matKhau: "Mật khẩu yếu." } } }),
  );
  await page.getByTestId("officer-row").getByRole("button", { name: "Đặt lại mật khẩu" }).click();
  const form = page.getByTestId("reset-form");
  await form.locator("[name=matKhau]").fill("yeu");
  await form.locator("[name=xacNhan]").fill("khac");
  await form.getByRole("button", { name: "Lưu mật khẩu" }).click();
  await expect(form.getByText("Mật khẩu xác nhận không khớp.")).toBeVisible();
  expect(daGui).toHaveLength(0);

  await form.locator("[name=xacNhan]").fill("yeu");
  await form.getByRole("button", { name: "Lưu mật khẩu" }).click();
  await expect(form.getByText("Mật khẩu yếu.")).toBeVisible();
  await expect(page.getByTestId("create-form").getByText("Mật khẩu yếu.")).toHaveCount(0);

  page.once("dialog", (d) => d.dismiss());
  await page.getByTestId("officer-row").getByRole("button", { name: "Khóa", exact: true }).click();
  await expect(form).toHaveCount(0);
  await expect(page.getByText("Mật khẩu yếu.")).toHaveCount(0);
});

test("Khóa tài khoản vừa bị quản trị khác khóa: báo lỗi và tải lại trạng thái", async ({ page }) => {
  let trangThai = "ACTIVE";
  await moTrang(
    page,
    () => ({ json: trangKetQua({ ...CAN_BO, trangThai }) }),
    () => {
      trangThai = "LOCKED";
      return { status: 409, json: { message: "Tài khoản không ở trạng thái cho phép thao tác này." } };
    },
  );
  page.once("dialog", (d) => d.accept());
  await page.getByTestId("officer-row").getByRole("button", { name: "Khóa", exact: true }).click();
  await expect(page.getByText("Tài khoản không ở trạng thái cho phép thao tác này.")).toBeVisible();
  await expect(page.getByTestId("officer-row")).toContainText("Đã khóa");
});

test("UT-S122 chưa đăng nhập hoặc không phải ADMIN thì không gọi API", async ({ page }) => {
  let soLanGoi = 0;
  await page.route(/\/api\/tai-khoan-can-bo/, (r) => (soLanGoi++, r.fulfill({ json: trangKetQua() })));
  await page.goto("/tai-khoan-can-bo");
  await expect(page.getByRole("main").getByRole("link", { name: "đăng nhập" })).toBeVisible();

  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: { ...ADMIN, vaiTro: "OFFICER" } }));
  await page.goto("/tai-khoan-can-bo");
  await expect(page.getByText("Bạn không có quyền sử dụng chức năng này.")).toBeVisible();
  await expect(page.getByRole("link", { name: "Cán bộ", exact: true })).toHaveCount(0);
  expect(soLanGoi).toBe(0);
});

for (const [ten, traLoi, hien] of [
  [
    "500",
    { status: 500, json: { message: "Hệ thống đang bận, vui lòng thử lại sau.", traceId: "ma-loi-0003" } },
    "Hệ thống đang bận, vui lòng thử lại sau. Mã tra cứu: ma-loi-0003",
  ],
  ["403", { status: 403 }, "Bạn không có quyền sử dụng chức năng này."],
  ["rỗng", { json: trangKetQua() }, "Không có tài khoản."],
] as const) {
  test(`UT-S123 API danh sách trả ${ten}`, async ({ page }) => {
    await moTrang(page, () => traLoi);
    await expect(page.getByText(hien)).toBeVisible();
  });
}
