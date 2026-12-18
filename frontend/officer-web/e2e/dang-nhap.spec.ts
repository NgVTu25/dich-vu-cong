/* DD-SCR-OFF-006 – đăng nhập cán bộ (UT-S33, UT-S34). */
import { expect, test } from "@playwright/test";
import { evidence, loginOfficer } from "./helpers";

test.describe("SCR-OFF-006 Đăng nhập cán bộ", () => {
  test("UT-S33 đăng nhập canbo1 vào danh sách hồ sơ, đăng xuất về trang đăng nhập", async ({ page }) => {
    await loginOfficer(page);
    await expect(page).toHaveURL(/\/ho-so$/);
    await page.getByRole("button", { name: "Đăng xuất" }).click();
    await expect(page).toHaveURL(/\/dang-nhap$/);
    await expect(page.getByTestId("auth-nav")).not.toContainText("Lê Văn Cường");
  });

  test("UT-S34 sai mật khẩu và tài khoản người dân bị từ chối", async ({ page }) => {
    await page.goto("/dang-nhap");
    await page.getByLabel("Tên đăng nhập").fill("canbo1");
    await page.getByLabel("Mật khẩu").fill("sai-mat-khau");
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    await expect(page.getByTestId("form-error")).toHaveText("Sai tên đăng nhập hoặc mật khẩu");

    await page.getByLabel("Tên đăng nhập").fill("001090000001");
    await page.getByLabel("Mật khẩu").fill("Congdan@123");
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    await expect(page.getByTestId("form-error")).toHaveText("Tài khoản không có quyền truy cập phân hệ này");
    await expect(page).toHaveURL(/\/dang-nhap$/);
    await evidence(page, "18-can-bo-dang-nhap-sai");
  });
});
