/* Test sửa thông tin liên hệ và đổi mật khẩu (SCR-OFF-007, UT-S44), API được giả lập. */
import { expect, test } from "@playwright/test";

const USER = {
  id: "3",
  tenDangNhap: "canbo1",
  hoTen: "Lê Văn Cường",
  vaiTro: "OFFICER",
  email: "canbo1@example.vn",
  soDienThoai: "0912345600",
  donVi: "Công an phường Ba Đình",
};

test.beforeEach(async ({ page }) => {
  await page.route("**/api/**", (r) => r.fulfill({ json: [] }));
  await page.route("**/api/xac-thuc/toi", async (r) => {
    if (r.request().method() === "GET") return r.fulfill({ json: USER });
    const body = r.request().postDataJSON();
    if (body.email === "trung@example.vn")
      return r.fulfill({ status: 409, json: { message: "Email đã được sử dụng bởi tài khoản khác." } });
    return r.fulfill({ json: { ...USER, ...body } });
  });
  await page.route("**/api/xac-thuc/toi/mat-khau", (r) =>
    r.request().postDataJSON().matKhauHienTai === "sai"
      ? r.fulfill({
          status: 400,
          json: { message: "Dữ liệu không hợp lệ.", fields: { matKhauHienTai: "Mật khẩu hiện tại không đúng." } },
        })
      : r.fulfill({ status: 204 }),
  );
  await page.route("**/api/xac-thuc/dang-xuat", (r) => r.fulfill({ status: 204 }));
  await page.goto("/thong-tin-ca-nhan");
});

test("lưu thông tin liên hệ, báo lỗi khi email đã có người dùng", async ({ page }) => {
  await page.getByLabel("Email").fill("moi@example.vn");
  await page.getByRole("button", { name: "Lưu thay đổi" }).click();
  await expect(page.getByTestId("form-notice")).toHaveText("Đã cập nhật thông tin liên hệ.");
  await page.getByLabel("Email").fill("trung@example.vn");
  await page.getByRole("button", { name: "Lưu thay đổi" }).click();
  await expect(page.getByTestId("form-error")).toHaveText("Email đã được sử dụng bởi tài khoản khác.");
});

test("đổi mật khẩu: xác nhận sai, mật khẩu hiện tại sai, rồi thành công", async ({ page }) => {
  const dien = async (hienTai: string, moi: string, xacNhan: string) => {
    await page.getByLabel("Mật khẩu hiện tại").fill(hienTai);
    await page.getByLabel("Mật khẩu mới", { exact: true }).fill(moi);
    await page.getByLabel("Xác nhận mật khẩu mới").fill(xacNhan);
    await page.getByRole("button", { name: "Đổi mật khẩu" }).click();
  };
  await dien("Cu@12345", "MatKhauMoi@9", "khac");
  await expect(page.getByText("Mật khẩu xác nhận không khớp.")).toBeVisible();
  await dien("sai", "MatKhauMoi@9", "MatKhauMoi@9");
  await expect(page.getByText("Mật khẩu hiện tại không đúng.")).toBeVisible();
  await dien("Cu@12345", "MatKhauMoi@9", "MatKhauMoi@9");
  await expect(page).toHaveURL(/\/dang-nhap\?daDoiMatKhau=1$/);
  await expect(page.getByTestId("form-notice")).toHaveText("Đổi mật khẩu thành công. Vui lòng đăng nhập lại.");
});
