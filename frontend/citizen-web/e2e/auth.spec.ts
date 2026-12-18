/*
 * E2E danh mục thủ tục, đăng nhập, giữ phiên sau khi tải lại trang và đăng xuất của người dân. Đăng ký nằm ở
 * register.spec.ts.
 */
import { expect, test } from "@playwright/test";
import { evidence } from "./helpers";

test.describe("Phân hệ người dân - đăng nhập, đăng ký, danh mục thủ tục", () => {
  test("Trang chủ hiển thị 3 thủ tục khi chưa đăng nhập", async ({ page }) => {
    await page.goto("/");
    const cards = page.getByTestId("procedure-list").locator("li");
    await expect(cards).toHaveCount(3);
    await expect(page.getByRole("heading", { name: "Đăng ký tạm trú" })).toBeVisible();
    await expect(page.getByRole("heading", { name: "Khai báo tạm vắng" })).toBeVisible();
    await expect(page.getByRole("heading", { name: "Cấp đổi, cấp lại giấy phép lái xe" })).toBeVisible();
    await evidence(page, "01-danh-muc-thu-tuc");
  });

  test("Đăng nhập sai mật khẩu báo lỗi", async ({ page }) => {
    await page.goto("/dang-nhap");
    await page.getByLabel("Tên đăng nhập").fill("001090000001");
    await page.getByLabel("Mật khẩu").fill("sai-mat-khau");
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    await expect(page.getByTestId("form-error")).toHaveText("Sai tên đăng nhập hoặc mật khẩu");
    await evidence(page, "02-dang-nhap-sai-mat-khau");
  });

  test("Tài khoản cán bộ bị chặn ở cổng người dân", async ({ page }) => {
    await page.goto("/dang-nhap");
    await page.getByLabel("Tên đăng nhập").fill("canbo1");
    await page.getByLabel("Mật khẩu").fill("Canbo@123");
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    await expect(page.getByTestId("form-error")).toHaveText("Tài khoản không có quyền truy cập phân hệ này");
    await evidence(page, "03-can-bo-bi-chan");
  });

  test("Đăng nhập thành công, xem chi tiết thủ tục tạm trú, đăng xuất", async ({ page }) => {
    await page.goto("/dang-nhap");
    await page.getByLabel("Tên đăng nhập").fill("001090000001");
    await page.getByLabel("Mật khẩu").fill("Congdan@123");
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    await expect(page.getByTestId("auth-nav")).toContainText("Nguyễn Văn An");
    await evidence(page, "04-dang-nhap-thanh-cong");

    await page
      .getByTestId("procedure-list")
      .locator("li", { has: page.getByRole("heading", { name: "Đăng ký tạm trú" }) })
      .getByRole("link", { name: /Xem chi tiết/ })
      .click();
    await expect(page.getByRole("heading", { name: "Đăng ký tạm trú" })).toBeVisible();
    await expect(page.getByTestId("required-docs").locator("li")).toHaveCount(3);
    await evidence(page, "05-chi-tiet-tam-tru");

    await page.reload();
    await expect(page.getByTestId("auth-nav").filter({ visible: true })).toContainText("Nguyễn Văn An");

    await page.getByRole("button", { name: "Đăng xuất" }).click();
    await expect(page.getByTestId("auth-nav").filter({ visible: true })).toContainText("Đăng nhập");
  });

});
