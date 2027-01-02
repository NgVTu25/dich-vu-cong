/* Test danh mục và chi tiết thủ tục (UT-S60..UT-S69), giả lập API. */
import { expect, test, type Page, type Route } from "@playwright/test";

const giayTo = (maGiayTo: string, batBuoc: boolean, ghiChu?: string) => ({
  maGiayTo,
  tenGiayTo: `Giấy ${maGiayTo}`,
  batBuoc,
  ghiChu,
});
const TAM_TRU = {
  maThuTuc: "TAM_TRU",
  maQuocGia: "1.004194",
  tenThuTuc: "Đăng ký tạm trú",
  linhVuc: "Cư trú",
  coQuanGiaiQuyet: "Công an xã",
  soNgayXuLy: 3,
  lePhi: "15.000 đồng",
  canCuPhapLy: "Luật Cư trú",
  moTa: "Đăng ký nơi tạm trú",
  bieuMau: { components: [] },
  giayToYeuCau: [giayTo("CT01", true), giayTo("CHO_O_HOP_PHAP", true), giayTo("Y_KIEN_GIAM_HO", false)],
};
const GPLX = {
  ...TAM_TRU,
  maThuTuc: "GPLX",
  tenThuTuc: "Cấp đổi GPLX",
  lePhi: null,
  giayToYeuCau: [
    giayTo("A", true),
    giayTo("B", false, "Bắt buộc khi chọn Cấp đổi GPLX"),
    giayTo("C", true),
    giayTo("D", false),
  ],
};
const TAM_VANG = {
  ...TAM_TRU,
  maThuTuc: "TAM_VANG",
  tenThuTuc: "Khai báo tạm vắng",
  maQuocGia: null,
  lePhi: null,
  canCuPhapLy: null,
  moTa: null,
  soNgayXuLy: 1,
  giayToYeuCau: [],
};
const the = (page: Page) => page.getByTestId("procedure-list").getByRole("listitem");
const loiMotLan = (json: object, loi: (r: Route) => Promise<void>) => {
  let lan = 0;
  return (r: Route) => (lan++ === 0 ? loi(r) : r.fulfill({ json }));
};
const LOI: [string, (r: Route) => Promise<void>][] = [
  ["máy chủ lỗi", (r) => r.fulfill({ status: 503, json: {} })],
  ["mất mạng", (r) => r.abort()],
];

test("UT-S60 danh mục hiện đủ thông tin theo thứ tự API, bấm thẻ sang trang chi tiết", async ({ page }) => {
  await page.route("**/api/thu-tuc", (r) => r.fulfill({ json: [GPLX, TAM_TRU, TAM_VANG] }));
  await page.route("**/api/thu-tuc/TAM_TRU", (r) => r.fulfill({ json: TAM_TRU }));
  await page.goto("/");
  await expect(the(page).getByRole("heading")).toHaveText([GPLX.tenThuTuc, TAM_TRU.tenThuTuc, TAM_VANG.tenThuTuc]);
  for (const chu of ["1.004194", "3 ngày làm việc", "3 loại giấy tờ, 2 bắt buộc"])
    await expect(the(page).nth(1)).toContainText(chu);
  await page.getByRole("link", { name: "Xem chi tiết Đăng ký tạm trú" }).click();
  await expect(page).toHaveURL("/thu-tuc/TAM_TRU");
});

test("UT-S61 thiếu mã quốc gia, lệ phí, giấy tờ", async ({ page }) => {
  await page.route("**/api/thu-tuc", (r) => r.fulfill({ json: [TAM_VANG, GPLX] }));
  await page.goto("/");
  await expect(the(page).nth(0)).toContainText("Chưa có");
  await expect(the(page).nth(0)).toContainText("Không yêu cầu giấy tờ đính kèm");
  await expect(the(page).nth(1)).not.toContainText("Lệ phí");
});

test("UT-S62 không có thủ tục nào", async ({ page }) => {
  await page.route("**/api/thu-tuc", (r) => r.fulfill({ json: [] }));
  await page.goto("/");
  await expect(page.getByText("Hiện chưa có thủ tục nào đang áp dụng.")).toBeVisible();
});

for (const [ten, loi] of LOI) {
  test(`UT-S63 danh mục: ${ten} thì báo lỗi, Thử lại thì hiện thẻ`, async ({ page }) => {
    await page.route("**/api/thu-tuc", loiMotLan([TAM_TRU], loi));
    await page.goto("/");
    await expect(page.getByTestId("form-error")).toHaveText("Không tải được danh sách thủ tục, vui lòng thử lại.");
    await page.getByRole("button", { name: "Thử lại" }).click();
    await expect(the(page)).toHaveCount(1);
    await expect(page.getByTestId("form-error")).toHaveCount(0);
  });

  test(`UT-S68 chi tiết: ${ten} thì báo lỗi, Thử lại thì hiện thủ tục`, async ({ page }) => {
    await page.route("**/api/thu-tuc/TAM_TRU", loiMotLan(TAM_TRU, loi));
    await page.goto("/thu-tuc/TAM_TRU");
    await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
    await page.getByRole("button", { name: "Thử lại" }).click();
    await expect(page.getByRole("heading", { name: TAM_TRU.tenThuTuc })).toBeVisible();
  });
}

for (const [ma, duongDan, json] of [
  ["UT-S64", "/", [TAM_TRU]],
  ["UT-S69", "/thu-tuc/TAM_TRU", TAM_TRU],
] as const) {
  test(`${ma} hết phiên: chờ khôi phục phiên rồi mới gọi API`, async ({ page }) => {
    const thuTu: string[] = [];
    await page.route("**/api/xac-thuc/toi", async (r) => {
      await new Promise((xong) => setTimeout(xong, 500));
      thuTu.push("toi");
      await r.fulfill({ status: 401, json: {} });
    });
    await page.route(/\/api\/thu-tuc/, (r) => {
      thuTu.push("thu-tuc");
      return r.fulfill({ json });
    });
    await page.goto(duongDan);
    await expect(page.getByRole("heading", { name: TAM_TRU.tenThuTuc })).toBeVisible();
    expect(thuTu).toEqual(["toi", "thu-tuc"]);
  });
}

test("UT-S65 chi tiết hiện đủ thông tin và nhãn giấy tờ, chưa đăng nhập thì mời đăng nhập", async ({ page }) => {
  await page.route("**/api/thu-tuc/GPLX", (r) => r.fulfill({ json: { ...GPLX, lePhi: "115.000 đồng" } }));
  await page.goto("/thu-tuc/GPLX");
  for (const chu of [
    "1.004194",
    "Cư trú",
    "Công an xã",
    "3 ngày làm việc",
    "115.000 đồng",
    "Luật Cư trú",
    "Đăng ký nơi tạm trú",
  ]) {
    await expect(page.getByRole("article")).toContainText(chu);
  }
  await expect(page.getByTestId("required-docs").getByRole("listitem")).toHaveText([
    "Giấy A (bắt buộc)",
    "Giấy B (Bắt buộc khi chọn Cấp đổi GPLX)",
    "Giấy C (bắt buộc)",
    "Giấy D (nếu có)",
  ]);
  await expect(page.getByRole("main").getByRole("link", { name: "đăng nhập" })).toHaveAttribute("href", "/dang-nhap");
});

test("UT-S65b chỉ giấy tờ CT01 có liên kết tải mẫu", async ({ page }) => {
  await page.route("**/api/thu-tuc/TAM_TRU", (r) => r.fulfill({ json: TAM_TRU }));
  await page.goto("/thu-tuc/TAM_TRU");
  const lienKet = page.getByTestId("required-docs").getByRole("link");
  await expect(lienKet).toHaveText(["Tải mẫu CT01"]);
  await expect(lienKet).toHaveAttribute("href", "/mau/ct01.docx");
});

test("UT-S66 chi tiết ẩn các dòng không có dữ liệu", async ({ page }) => {
  await page.route("**/api/thu-tuc/TAM_VANG", (r) => r.fulfill({ json: TAM_VANG }));
  await page.goto("/thu-tuc/TAM_VANG");
  await expect(page.getByText("Thủ tục này không yêu cầu giấy tờ đính kèm.")).toBeVisible();
  await expect(page.getByRole("article")).toContainText("Chưa có");
  for (const nhan of ["Lệ phí", "Căn cứ pháp lý", "Mô tả"])
    await expect(page.getByText(nhan, { exact: true })).toHaveCount(0);
});

for (const ma of ["KHONG_CO", "A B?"]) {
  test(`UT-S67 mã "${ma}" không tồn tại: báo lỗi, không có Thử lại, mã được mã hóa đúng`, async ({ page }) => {
    let duongDan = "";
    await page.route(/\/api\/thu-tuc\//, (r) => {
      duongDan = new URL(r.request().url()).pathname;
      return r.fulfill({ status: 404, json: { code: "MSG-E010", message: "Không tìm thấy thủ tục." } });
    });
    await page.route("**/api/thu-tuc", (r) => r.fulfill({ json: [] }));
    await page.goto(`/thu-tuc/${encodeURIComponent(ma)}`);
    await expect(page.getByTestId("form-error")).toHaveText("Không tìm thấy thủ tục.");
    await expect(page.getByRole("button", { name: "Thử lại" })).toHaveCount(0);
    expect(duongDan).toBe(`/api/thu-tuc/${encodeURIComponent(ma)}`);
    await page.getByRole("link", { name: "Danh mục thủ tục" }).click();
    await expect(page).toHaveURL("/");
  });
}
