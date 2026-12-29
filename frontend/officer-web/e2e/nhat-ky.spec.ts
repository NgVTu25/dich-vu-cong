/* Test màn nhật ký thao tác (SCR-OFF-010), giả lập API. */
import { expect, test, type Page } from "@playwright/test";

const ADMIN = { id: "1", tenDangNhap: "admin", hoTen: "Quản trị hệ thống", vaiTro: "ADMIN", donVi: "Công an phường Ba Đình" };
const DONG = { id: "d0", thoiDiem: "2026-12-16T01:02:03Z", thaoTac: "LOGIN_SUCCESS", tenNguoiThucHien: "Lê Văn Cường", vaiTroNguoiThucHien: "OFFICER", loaiDoiTuong: "ACCOUNT", tenDoiTuong: "Lê Văn Cường", chiTiet: null };
const trangKetQua = (danhSach: object[], tongSoTrang = 1, trang = 0) =>
  ({ danhSach, trang, kichThuoc: 20, tongSo: danhSach.length, tongSoTrang });

/** Trả về danh sách URL các lần gọi API-OFF-020. */
async function moTrang(page: Page, user: object, traLoi: (url: URL) => { status?: number; json?: object }) {
  const daGoi: URL[] = [];
  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: user }));
  await page.route("**/api/nhat-ky?*", (r) => {
    const url = new URL(r.request().url());
    daGoi.push(url);
    return r.fulfill(traLoi(url));
  });
  await page.goto("/nhat-ky");
  return daGoi;
}

const ngayVn = (luiNgay: number) =>
  new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Ho_Chi_Minh" }).format(Date.now() - luiNgay * 86_400_000);

test("UT-S105 bảng hiện đúng nhãn, giờ Việt Nam và khoảng ngày mặc định", async ({ page }) => {
  const nhan = {
    LOGIN_SUCCESS: "Đăng nhập", LOGIN_FAILED: "Đăng nhập sai", LOGIN_BLOCKED: "Đăng nhập bị chặn",
    PASSWORD_CHANGE: "Đổi mật khẩu", PROFILE_UPDATE: "Sửa thông tin cá nhân", ACCOUNT_APPROVE: "Duyệt tài khoản",
    ACCOUNT_REJECT: "Từ chối tài khoản", ACCOUNT_AUTO_REJECT: "Tự động từ chối tài khoản",
    APPLICATION_VIEW: "Xem hồ sơ", ACCOUNT_VIEW: "Xem tài khoản", DOCUMENT_DOWNLOAD: "Tải tệp",
    APPLICATION_LIST: "Xem danh sách hồ sơ", ACCOUNT_LIST: "Xem danh sách tài khoản",
    DOCUMENT_UPLOAD: "Tải tệp lên", DOCUMENT_DELETE: "Xóa tệp",
  };
  const chiTiet: Record<string, string> = { LOGIN_BLOCKED: "WRONG_ROLE", PROFILE_UPDATE: "email,soDienThoai", DOCUMENT_DOWNLOAD: "t-1", APPLICATION_LIST: "tuKhoa", DOCUMENT_DELETE: "t-2 CT01" };
  const dong = Object.keys(nhan).map((thaoTac, i) => ({ ...DONG, id: `d${i}`, thaoTac, chiTiet: chiTiet[thaoTac] ?? null }));
  dong[1] = { ...dong[1], tenNguoiThucHien: null as unknown as string, tenDoiTuong: null as unknown as string };
  const daGoi = await moTrang(page, ADMIN, () => ({ json: trangKetQua(dong) }));

  const hang = page.getByTestId("audit-row");
  await expect(hang).toHaveCount(15);
  for (const [i, ten] of Object.values(nhan).entries()) await expect(hang.nth(i).locator("td").nth(2)).toHaveText(ten);
  await expect(hang.nth(0).locator("td").first()).toHaveText("16/12/2026 08:02:03");
  await expect(hang.nth(1).locator("td")).toContainText(["08:02:03", "—", "Đăng nhập sai", "—", "—"]);
  await expect(hang.nth(2)).toContainText("Sai phân hệ");
  await expect(hang.nth(4)).toContainText("Email, Số điện thoại");
  await expect(hang.nth(10)).toContainText("Tệp t-1");
  await expect(hang.nth(11)).toContainText("Có từ khóa tìm kiếm");
  await expect(hang.nth(14)).toContainText("Tệp t-2 CT01");
  expect(daGoi[0].searchParams.get("tuNgay")).toBe(ngayVn(6));
  expect(daGoi[0].searchParams.get("denNgay")).toBe(ngayVn(0));
  await expect(page.getByRole("link", { name: "Nhật ký" })).toBeVisible();
});

test("UT-S106 chưa đăng nhập hoặc không phải ADMIN thì không gọi API", async ({ page }) => {
  let soLanGoi = 0;
  await page.route("**/api/nhat-ky?*", (r) => (soLanGoi++, r.fulfill({ json: trangKetQua([]) })));
  await page.goto("/nhat-ky");
  await expect(page).toHaveURL("/dang-nhap");

  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: { ...ADMIN, vaiTro: "OFFICER" } }));
  await page.goto("/nhat-ky");
  await expect(page.getByText("Bạn không có quyền sử dụng chức năng này.")).toBeVisible();
  await expect(page.getByRole("link", { name: "Nhật ký" })).toHaveCount(0);
  expect(soLanGoi).toBe(0);
});

test("UT-S107 lọc về trang đầu, chuyển trang giữ bộ lọc đã áp dụng", async ({ page }) => {
  const daGoi = await moTrang(page, ADMIN, (url) => ({ json: trangKetQua([DONG], 2, Number(url.searchParams.get("trang"))) }));
  await expect(page.getByTestId("audit-row")).toHaveCount(1);
  await page.getByRole("button", { name: "Sau" }).click();
  await expect.poll(() => daGoi.length).toBe(2);
  await page.getByLabel("Người").fill("  canbo1 ");
  await page.getByLabel("Loại thao tác").selectOption("LOGIN_FAILED");
  await page.getByLabel("Từ ngày").fill("2026-12-01");
  await page.getByLabel("Đến ngày").fill("2026-12-10");
  await page.getByRole("button", { name: "Lọc" }).click();
  await expect.poll(() => daGoi.length).toBe(3);
  expect(Object.fromEntries(daGoi[2].searchParams)).toEqual(
    { nguoi: "canbo1", thaoTac: "LOGIN_FAILED", tuNgay: "2026-12-01", denNgay: "2026-12-10", trang: "0" });

  await page.getByRole("button", { name: "Sau" }).click();
  await expect.poll(() => daGoi.length).toBe(4);
  await page.getByLabel("Người").fill("nguoi khac");
  await page.getByRole("button", { name: "Trước" }).click();
  await expect.poll(() => daGoi.length).toBe(5);
  expect(daGoi[4].searchParams.get("nguoi")).toBe("canbo1");
  expect(daGoi[4].searchParams.get("trang")).toBe("0");
});

test("UT-S108 bộ lọc sai thì báo dưới ô và không gọi API", async ({ page }) => {
  const daGoi = await moTrang(page, ADMIN, () => ({ json: trangKetQua([]) }));
  await expect.poll(() => daGoi.length).toBe(1);
  const nguoi = page.getByLabel("Người");
  const loc = () => page.getByRole("button", { name: "Lọc" }).click();

  await nguoi.fill("001090000001");
  await loc();
  await expect(page.getByTestId("nguoi-error")).toHaveText("Người không đúng định dạng.");
  await nguoi.fill("a".repeat(101));
  await loc();
  await expect(page.getByTestId("nguoi-error")).toHaveText("Người không được vượt quá 100 ký tự.");
  await nguoi.fill("");
  await page.getByLabel("Từ ngày").fill("");
  await loc();
  await expect(page.getByTestId("tuNgay-error")).toHaveText("Từ ngày không đúng định dạng.");
  await page.getByLabel("Từ ngày").fill("2026-12-10");
  await page.getByLabel("Đến ngày").fill("2026-12-09");
  await loc();
  await expect(page.getByTestId("denNgay-error")).toHaveText("Đến ngày không được trước Từ ngày.");
  expect(daGoi).toHaveLength(1);
  expect(page.url()).not.toContain("001090000001");
});

for (const [ten, traLoi, hien] of [
  ["500", { status: 500, json: { message: "Hệ thống đang bận, vui lòng thử lại sau.", traceId: "ma-loi-0002" } },
    "Hệ thống đang bận, vui lòng thử lại sau. Mã tra cứu: ma-loi-0002"],
  ["403", { status: 403 }, "Bạn không có quyền sử dụng chức năng này."],
  ["rỗng", { json: trangKetQua([], 0) }, "Không có nhật ký nào trong khoảng đã chọn."],
] as const) {
  test(`UT-S109 API trả ${ten}`, async ({ page }) => {
    await moTrang(page, ADMIN, () => traLoi);
    await expect(page.getByText(hien)).toBeVisible();
  });
}
