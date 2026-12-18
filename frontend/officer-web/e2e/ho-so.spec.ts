/*
 * DD-SCR-OFF-001, 002 – danh sách, chi tiết hồ sơ, khối đối chiếu (UT-S21..S28). Dùng hồ sơ Tạm trú do
 * citizen-web/e2e/nop-ho-so.spec.ts nộp (chủ hộ khai lệch tên với dữ liệu dân cư).
 */
import { expect, test } from "@playwright/test";
import { evidence, loginOfficer, sql } from "./helpers";

function latestTamTru(): { id: string; code: string } {
  const row = sql(`SELECT a.ID || '|' || a.MA_HO_SO FROM HO_SO a JOIN THU_TUC p ON p.ID = a.ID_THU_TUC
     JOIN NGUOI_DUNG u ON u.ID = a.ID_NGUOI_NOP
    WHERE p.MA_THU_TUC = 'TAM_TRU' AND u.TEN_DANG_NHAP = '001090000001' AND a.TRANG_THAI = 'SUBMITTED'
    ORDER BY a.NGAY_NOP DESC LIMIT 1`);
  const [id, code] = row.split("|");
  return { id, code };
}

test("UT-S25 chưa đăng nhập mở /ho-so thì chuyển trang đăng nhập", async ({ page }) => {
  await page.goto("/ho-so");
  await expect(page).toHaveURL(/\/dang-nhap$/);
});

test("UT-S28 mở hồ sơ không tồn tại báo Không tìm thấy hồ sơ", async ({ page }) => {
  await loginOfficer(page);
  await page.goto("/ho-so/abc");
  await expect(page.getByTestId("form-error")).toHaveText("Không tìm thấy hồ sơ.");
});

test("UT-S24, S26, S27, S21, S22 danh sách → chi tiết → tải tệp → đối chiếu → kiểm tra lại", async ({ page }) => {
  test.setTimeout(120_000);
  const app = latestTamTru();
  expect(app.code).toMatch(/^HS-\d{8}-\d{6}$/);
  await loginOfficer(page);

  const row = page.getByTestId("application-row").filter({ hasText: app.code });
  const pager = page.getByRole("button", { name: "Sau" });
  while ((await row.count()) === 0 && (await pager.isVisible()) && (await pager.isEnabled())) await pager.click();
  await expect(row).toContainText("Nguyễn Văn An");
  await expect(row.getByTestId("status-badge")).toHaveText("Đã nộp");
  await evidence(page, "19-can-bo-danh-sach-ho-so");

  await row.getByRole("link", { name: app.code }).click();
  await expect(page.getByTestId("application-code")).toHaveText(app.code);
  await expect(page.getByTestId("applicant")).toContainText("Nguyễn Văn An");
  await expect(page.getByTestId("formio-form")).toHaveAttribute("data-ready", "true", { timeout: 30_000 });
  await expect(page.getByTestId("formio-form").locator('input[name="data[hoTen]"]')).toHaveValue("Nguyễn Văn An");
  await expect(page.getByTestId("document-list")).toContainText("to-khai-ct01.pdf");
  await expect(page.getByTestId("document-list")).toContainText("hop-dong-thue-nha.pdf");
  await expect(page.getByTestId("application-history")).toContainText("Nộp hồ sơ");

  const download = page.waitForEvent("download");
  await page.getByTestId("document-list").getByRole("button", { name: "to-khai-ct01.pdf" }).click();
  expect((await download).suggestedFilename()).toBe("to-khai-ct01.pdf");

  const block = page.getByTestId("registry-verification");
  await expect(block.getByTestId("verification-summary")).toContainText("Lệch 2");
  await expect(block.getByTestId("verification-row").filter({ hasText: "Họ và tên người xin ý kiến #1" })).toHaveAttribute("data-result", "MISMATCH");
  const headName = block.getByTestId("verification-row").filter({ hasText: "Họ tên chủ hộ" });
  await expect(headName).toHaveAttribute("data-result", "MISMATCH");
  await expect(headName).toContainText("Trần Văn Chủ");
  await expect(headName).toContainText("Trần Minh Chủ");
  await expect(block.getByTestId("verification-row").filter({ hasText: "Đứng tên chủ hộ" })).toHaveAttribute("data-result", "MATCH");
  await block.scrollIntoViewIfNeeded();
  await evidence(page, "20-can-bo-chi-tiet-doi-chieu");

  sql("UPDATE CONG_DAN SET HO_TEN = 'Trần Văn Chủ' WHERE SO_CCCD = '001080000009'");
  try {
    await block.getByRole("button", { name: "Kiểm tra lại" }).click();
    await expect(block.getByTestId("verification-summary")).toContainText("Lệch 0");
    await expect(block.locator('[data-result="MISMATCH"]')).toHaveCount(0);
  } finally {
    sql("UPDATE CONG_DAN SET HO_TEN = 'Trần Minh Chủ' WHERE SO_CCCD = '001080000009'");
  }
});

test("UT-S23 thủ tục không có ánh xạ thì không có khối đối chiếu", async ({ page }) => {
  const app = latestTamTru();
  const mapping = sql("SELECT ANH_XA_DIEN_SAN::text FROM THU_TUC WHERE MA_THU_TUC = 'TAM_TRU'");
  sql("UPDATE THU_TUC SET ANH_XA_DIEN_SAN = NULL WHERE MA_THU_TUC = 'TAM_TRU'");
  try {
    await loginOfficer(page);
    await page.goto(`/ho-so/${app.id}`);
    await expect(page.getByTestId("application-code")).toHaveText(app.code);
    await expect(page.getByTestId("formio-form")).toHaveAttribute("data-ready", "true", { timeout: 30_000 });
    await expect(page.getByTestId("registry-verification")).toHaveCount(0);
  } finally {
    sql(`UPDATE THU_TUC SET ANH_XA_DIEN_SAN = '${mapping.replace(/'/g, "''")}'::jsonb WHERE MA_THU_TUC = 'TAM_TRU'`);
  }
});
