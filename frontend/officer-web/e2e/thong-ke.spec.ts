/* Test thống kê hồ sơ (F-OFF-009, UT-S110..UT-S112), giả lập API. */
import { expect, test, type Page } from "@playwright/test";

const ADMIN = { id: "9", tenDangNhap: "admin", hoTen: "Quản trị hệ thống", vaiTro: "ADMIN", donVi: null };
const dong = (maThuTuc: string, tenThuTuc: string, so: number[]) => ({
  maThuTuc,
  tenThuTuc,
  theoTrangThai: {
    DRAFT: so[0],
    SUBMITTED: so[1],
    IN_REVIEW: so[2],
    NEED_SUPPLEMENT: so[3],
    APPROVED: so[4],
    REJECTED: so[5],
  },
  tongSo: so.reduce((a, b) => a + b, 0),
});
const DU_LIEU = {
  danhSach: [
    dong("TAM_TRU", "Đăng ký tạm trú", [2, 1, 0, 0, 3, 0]),
    dong("TAM_VANG", "Khai báo tạm vắng", [1, 0, 1, 0, 0, 1]),
  ],
};

async function dangNhap(page: Page, user: object = ADMIN) {
  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: user }));
}

test("UT-S110 bảng đủ cột và dòng tổng cộng đúng", async ({ page }) => {
  await dangNhap(page);
  let soLan = 0;
  await page.route("**/api/thong-ke/ho-so", (r) => {
    soLan++;
    return r.fulfill({ json: DU_LIEU });
  });
  await page.goto("/");
  await page.getByRole("link", { name: "Thống kê" }).click();
  await expect(page.getByTestId("bang-thong-ke").locator("th")).toHaveCount(8);
  await expect(page.getByTestId("dong-thu-tuc")).toHaveCount(2);
  await expect(page.getByTestId("dong-tong").locator("td")).toHaveText([
    "Tổng cộng",
    "3",
    "1",
    "1",
    "0",
    "3",
    "1",
    "9",
  ]);
  await page.screenshot({ path: "test-results/anh/thong-ke.png", fullPage: true });
  await page.getByRole("button", { name: "Tải lại" }).click();
  await expect.poll(() => soLan).toBe(2);
});

test("UT-S111 cán bộ thường không xem được", async ({ page }) => {
  await dangNhap(page, { ...ADMIN, vaiTro: "OFFICER" });
  let soLan = 0;
  await page.route("**/api/thong-ke/**", (r) => {
    soLan++;
    return r.fulfill({ json: DU_LIEU });
  });
  await page.goto("/thong-ke");
  await expect(page.getByTestId("form-error")).toHaveText("Bạn không có quyền sử dụng chức năng này.");
  await expect(page.getByRole("link", { name: "Thống kê" })).toHaveCount(0);
  expect(soLan).toBe(0);
});

test("UT-S112 lỗi API thì tải lại được; chưa đăng nhập thì sang trang đăng nhập", async ({ page }) => {
  await page.goto("/thong-ke");
  await expect(page).toHaveURL("/dang-nhap");
  await dangNhap(page);
  let hong = true;
  await page.route("**/api/thong-ke/ho-so", (r) =>
    hong ? r.fulfill({ status: 503, json: {} }) : r.fulfill({ json: DU_LIEU }),
  );
  await page.goto("/thong-ke");
  await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
  hong = false;
  await page.getByRole("button", { name: "Tải lại" }).click();
  await expect(page.getByTestId("dong-thu-tuc")).toHaveCount(2);
});
