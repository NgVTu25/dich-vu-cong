/* Test hồ sơ của tôi, chi tiết hồ sơ và thông tin cá nhân (SCR-CIT-004, 005, 006), giả lập API. */
import { expect, test, type Page } from "@playwright/test";

const USER = {
  id: "1",
  tenDangNhap: "001090000001",
  hoTen: "Nguyễn Văn An",
  vaiTro: "CITIZEN",
  soCccd: "001090000001",
  email: "an@example.com",
  soDienThoai: "0900000001",
  tenTinh: "Hà Nội",
  tenXa: "Phường Ba Đình",
  diaChiChiTiet: "Số 1",
};
const DA_NOP = {
  id: "h1",
  maHoSo: "HS-20261223-000001",
  maThuTuc: "TAM_TRU",
  tenThuTuc: "Đăng ký tạm trú",
  trangThai: "REJECTED",
  ngayNop: "2026-12-22T18:30:00Z",
  hanGiaiQuyet: "2026-12-28",
};
const NHAP = {
  ...DA_NOP,
  id: "h2",
  ngaySua: "2026-12-23T02:00:00Z",
  maHoSo: null,
  trangThai: "DRAFT",
  ngayNop: null,
  hanGiaiQuyet: null,
  choLuuNhap: true,
};
const CHI_TIET = {
  ...DA_NOP,
  bieuMau: { display: "form", components: [{ type: "textfield", key: "hoTen", label: "Họ tên", input: true }] },
  duLieuToKhai: { hoTen: "An" },
  giayToYeuCau: [
    { maGiayTo: "CT01", tenGiayTo: "Tờ khai CT01", batBuoc: true },
    { maGiayTo: "KHAC", tenGiayTo: "Giấy tờ khác", batBuoc: false },
  ],
  tepDinhKem: [
    { id: "t1", maGiayTo: "CT01", tenTep: "ct01.pdf", loaiTep: "application/pdf", dungLuong: 2048, ngayTai: "" },
  ],
  lichSu: [
    {
      thaoTac: "SUBMIT",
      trangThaiSau: "SUBMITTED",
      tenNguoiThucHien: "Nguyễn Văn An",
      ghiChu: null,
      ngayTao: "2026-12-22T18:30:00Z",
    },
    {
      thaoTac: "REJECT",
      trangThaiSau: "REJECTED",
      tenNguoiThucHien: "Cán bộ Bình",
      ghiChu: "Ảnh mờ",
      ngayTao: "2026-12-23T02:00:00Z",
    },
  ],
};

async function giaLap(page: Page, danhSach: object[] = [DA_NOP, NHAP]) {
  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: USER }));
  await page.route("**/api/thu-tuc", (r) =>
    r.fulfill({ json: [{ maThuTuc: "TAM_TRU", tenThuTuc: "Đăng ký tạm trú" }] }),
  );
  await page.route("**/api/ho-so?*", (r) => {
    const trang = Number(new URL(r.request().url()).searchParams.get("trang"));
    return r.fulfill({
      json: {
        danhSach: danhSach.slice(trang, trang + 2),
        trang,
        kichThuoc: 20,
        tongSo: danhSach.length,
        tongSoTrang: danhSach.length > 2 ? 2 : 1,
      },
    });
  });
  await page.route("**/api/ho-so/h1", (r) => r.fulfill({ json: CHI_TIET }));
  await page.route("**/api/ho-so/h1/tep/t1", (r) => r.fulfill({ body: "pdf", contentType: "application/pdf" }));
}

test("UT-S16 danh sách: mã, giờ Việt Nam, trạng thái; nháp có liên kết kê khai tiếp", async ({ page }) => {
  await giaLap(page);
  await page.goto("/ho-so");
  const dong = page.getByTestId("application-list").getByRole("row");
  await expect(dong.nth(1)).toContainText("HS-20261223-000001");
  await expect(dong.nth(1)).toContainText("23/12/2026, 01:30");
  await expect(dong.nth(1)).toContainText("28/12/2026");
  await expect(dong.nth(1).getByTestId("status-badge")).toHaveText("Từ chối");
  await expect(dong.nth(1).getByRole("link", { name: "Tiếp tục kê khai" })).toHaveCount(0);
  await expect(dong.nth(2)).toContainText("(chưa có)");
  await expect(dong.nth(2).getByRole("link", { name: "Tiếp tục kê khai" })).toHaveAttribute(
    "href",
    "/thu-tuc/TAM_TRU/nop-ho-so",
  );
});

test("UT-291 nháp của thủ tục không cho lưu nháp chỉ còn Xem và Xóa", async ({ page }) => {
  await giaLap(page);
  await page.route(/\/api\/ho-so\?/, (r) =>
    r.fulfill({
      json: { danhSach: [{ ...NHAP, choLuuNhap: false }], trang: 0, kichThuoc: 20, tongSo: 1, tongSoTrang: 1 },
    }),
  );
  await page.goto("/ho-so");
  const dong = page.getByTestId("application-list").getByRole("row").nth(1);
  await expect(dong.getByRole("link", { name: "Xem nháp Đăng ký tạm trú" })).toBeVisible();
  await expect(dong.getByRole("button", { name: "Xóa nháp Đăng ký tạm trú" })).toBeVisible();
  await expect(dong.getByRole("link", { name: "Tiếp tục kê khai" })).toHaveCount(0);
});

test("Phân trang; không có hồ sơ; API lỗi", async ({ page }) => {
  await giaLap(
    page,
    [DA_NOP, DA_NOP, NHAP].map((h, i) => ({ ...h, id: `x${i}` })),
  );
  await page.goto("/ho-so");
  await page.getByRole("button", { name: "Sau", exact: true }).click();
  await expect(page.getByText("Trang 2 / 2")).toBeVisible();
  await expect(page.getByRole("button", { name: "Sau", exact: true })).toBeDisabled();
  await giaLap(page, []);
  await page.reload();
  await expect(page.getByText("Bạn chưa có hồ sơ nào.")).toBeVisible();
  await page.route("**/api/ho-so?*", (r) => r.abort());
  await page.reload();
  await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
});

test("Lọc theo trạng thái, thủ tục, mã hồ sơ và về trang đầu; không có kết quả thì báo", async ({ page }) => {
  await giaLap(
    page,
    [DA_NOP, DA_NOP, NHAP].map((h, i) => ({ ...h, id: `x${i}` })),
  );
  await page.goto("/ho-so");
  await page.getByRole("button", { name: "Sau", exact: true }).click();
  await expect(page.getByText("Trang 2 / 2")).toBeVisible();
  const daGoi: string[] = [];
  await page.route("**/api/ho-so?*", (r) => {
    daGoi.push(new URL(r.request().url()).search);
    return r.fulfill({ json: { danhSach: [], trang: 0, kichThuoc: 20, tongSo: 0, tongSoTrang: 0 } });
  });
  await page.getByLabel("Trạng thái").selectOption("Từ chối");
  await expect(page.getByText("Không có hồ sơ phù hợp.")).toBeVisible();
  await page.getByLabel("Thủ tục").selectOption("Đăng ký tạm trú");
  await page.getByLabel("Mã hồ sơ").fill("HS-1");
  await page.getByLabel("Mã hồ sơ").press("Enter");
  await expect
    .poll(() => daGoi)
    .toEqual([
      "?trangThai=REJECTED&trang=0",
      "?trangThai=REJECTED&maThuTuc=TAM_TRU&trang=0",
      "?trangThai=REJECTED&maThuTuc=TAM_TRU&maHoSo=HS-1&trang=0",
    ]);
});

test("Xóa nháp: hỏi lại, hủy thì giữ, đồng ý thì dòng biến mất; hồ sơ đã nộp không có nút xóa", async ({ page }) => {
  await giaLap(page);
  let soLanXoa = 0;
  await page.route("**/api/ho-so/h2", async (r) => {
    soLanXoa++;
    await giaLap(page, [DA_NOP]);
    return r.fulfill({ status: 204 });
  });
  await page.goto("/ho-so");
  const bang = page.getByTestId("application-list");
  await expect(bang.getByRole("button", { name: /^Xóa/ })).toHaveCount(1);
  const xoa = bang.getByRole("button", { name: "Xóa nháp Đăng ký tạm trú" });
  await expect(bang.getByRole("row").nth(2)).toContainText("Sửa lần cuối 23/12/2026, 09:00");
  page.once("dialog", (d) => {
    expect(d.message()).toContain("23/12/2026, 09:00");
    return d.dismiss();
  });
  await xoa.click();
  await expect(bang.getByRole("row")).toHaveCount(3);
  expect(soLanXoa).toBe(0);
  await page.screenshot({ path: "test-results/xoa-nhap.png", fullPage: true });
  page.once("dialog", (d) => d.accept());
  await xoa.click();
  await expect(bang.getByRole("row")).toHaveCount(2);
  expect(soLanXoa).toBe(1);
});

test("Xóa nháp lỗi thì hiện thông báo của API và giữ dòng", async ({ page }) => {
  await giaLap(page);
  await page.route("**/api/ho-so/h2", (r) =>
    r.fulfill({ status: 409, json: { code: "MSG-E011", message: "Hồ sơ đã nộp." } }),
  );
  await page.goto("/ho-so");
  page.once("dialog", (d) => d.accept());
  await page.getByRole("button", { name: "Xóa nháp Đăng ký tạm trú" }).click();
  await expect(page.getByTestId("form-error")).toHaveText("Hồ sơ đã nộp.");
  await expect(page.getByTestId("application-list").getByRole("row")).toHaveCount(3);
});

test("UT-S17 chi tiết: tờ khai chỉ đọc, tải được tệp, thấy lý do từ chối", async ({ page }) => {
  await giaLap(page);
  await page.goto("/ho-so");
  await page.getByRole("link", { name: "Xem HS-20261223-000001" }).click();
  await expect(page.getByTestId("application-info")).toContainText("HS-20261223-000001");
  await expect(page.getByTestId("application-history")).toContainText("Ảnh mờ");
  await expect(page.locator('input[name="data[hoTen]"]')).toHaveValue("An");
  await expect(page.locator('input[name="data[hoTen]"]')).toBeDisabled();
  await expect(page.getByTestId("doc-row-KHAC")).toContainText("Không có tệp");
  await expect(page.locator("input[type=file]")).toHaveCount(0);
  await expect(page.getByRole("button", { name: /^Xóa/ })).toHaveCount(0);
  const taiVe = page.waitForEvent("download");
  await page.getByRole("button", { name: "ct01.pdf" }).click();
  expect((await taiVe).suggestedFilename()).toBe("ct01.pdf");
});

test("Hồ sơ không tồn tại thì hiện thông báo của API", async ({ page }) => {
  await giaLap(page);
  await page.route("**/api/ho-so/h1", (r) =>
    r.fulfill({ status: 404, json: { code: "MSG-E010", message: "Không tìm thấy hồ sơ." } }),
  );
  await page.goto("/ho-so/h1");
  await expect(page.getByTestId("form-error")).toHaveText("Không tìm thấy hồ sơ.");
});

test("Thông tin cá nhân mở từ tên trên tiêu đề", async ({ page }) => {
  await giaLap(page);
  await page.goto("/ho-so");
  await page.getByRole("link", { name: "Nguyễn Văn An" }).click();
  await expect(page).toHaveURL("/thong-tin-ca-nhan");
  for (const giaTri of ["001090000001", "Số 1, Phường Ba Đình, Hà Nội"]) {
    await expect(page.getByRole("main")).toContainText(giaTri);
  }
  await expect(page.getByLabel("Email")).toHaveValue("an@example.com");
  await expect(page.getByLabel("Số điện thoại")).toHaveValue("0900000001");
});

for (const duongDan of ["/ho-so", "/ho-so/h1", "/thong-tin-ca-nhan"]) {
  test(`Chưa đăng nhập mở ${duongDan} thì sang trang đăng nhập`, async ({ page }) => {
    await page.goto(duongDan);
    await expect(page).toHaveURL("/dang-nhap");
  });
}
