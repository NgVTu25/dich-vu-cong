/*
 * DD-SCR-CIT-003..005 – nộp hồ sơ tạm trú (UT-S12..UT-S17), điền sẵn và khóa trường (UT-S18..UT-S20). Cần docker
 * compose và citizen-api (8081). Chọn Xã sau khi Tỉnh xử lý xong vì schema xóa Xã khi Tỉnh đổi.
 */
import path from "node:path";
import { expect, test, type Page } from "@playwright/test";
import { evidence } from "./helpers";

const FIXTURES = path.resolve(__dirname, "fixtures");

const REST_OF_FORM = {
  tinhThanhPho: 1,
  coQuanThucHien: "Công an Phường Ba Đình",
  tinhTamTru: 1,
  diaChiTamTru: "Số 1 Hoàng Hoa Thám",
  hoTenChuHo: "Trần Văn Chủ",
  quanHeChuHo: "O_THUE_NHO",
  soDdcnChuHo: "001080000009",
  noiDungDeNghi: "Đăng ký tạm trú tại Phường Ba Đình - Thành phố Hà Nội",
  thoiHanTamTruDenNgay: "2027-12-31T00:00:00+07:00",
  thanhVienCungThayDoi: [
    { hoTen: "Nguyễn Thị Hoa", dinhDang: "DMY", ngaySinh: "1992-03-10T00:00:00+07:00", gioiTinh: "NU", soDdcn: "001192000002", quanHeChuHo: "VO_CHONG" },
  ],
  danhSachXinYKien: [{ hoTen: "Trần Văn Chủ", soDdcn: "001080000009", ngaySinh: "1980-01-01T00:00:00+07:00", vaiTro: "CHU_HO" }],
  camKet: true,
};

async function login(page: Page, username = "001090000001", fullName = "Nguyễn Văn An") {
  await page.goto("/dang-nhap");
  await page.getByLabel("Tên đăng nhập").fill(username);
  await page.getByLabel("Mật khẩu").fill("Congdan@123");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
  await expect(page.getByTestId("auth-nav")).toContainText(fullName);
}

async function fieldState(page: Page, keys: string[]) {
  return page.evaluate((ks) => {
    const w = window as unknown as {
      Formio: { forms: Record<string, { getComponent: (k: string) => { dataValue: unknown; disabled: boolean } }> };
    };
    const instance = Object.values(w.Formio.forms).at(-1)!;
    return Object.fromEntries(ks.map((k) => [k, { value: instance.getComponent(k).dataValue, locked: instance.getComponent(k).disabled }]));
  }, keys);
}

const SELF_KEYS = ["hoTen", "soDinhDanh", "ngaySinh", "gioiTinh"];

test("Công dân nộp hồ sơ Đăng ký tạm trú kèm 2 tệp PDF", async ({ page }) => {
  test.setTimeout(120_000);
  await login(page);

  await page.goto("/thu-tuc/TAM_TRU");
  await page.getByTestId("start-submit").click();
  await expect(page.getByRole("heading", { name: "Nộp hồ sơ: Đăng ký tạm trú" })).toBeVisible();
  const form = page.getByTestId("formio-form");
  await expect(form).toHaveAttribute("data-ready", "true", { timeout: 30_000 });
  await expect(form.getByText("CƠ QUAN THỰC HIỆN", { exact: true })).toBeVisible();
  await expect(page.getByTestId("document-list").locator("> li")).toHaveCount(3);

  const oldFiles = page.getByTestId("document-list").getByRole("button", { name: "Xóa" });
  while ((await oldFiles.count()) > 0) {
    await oldFiles.first().click();
    await expect(page.getByRole("button", { name: "Nộp hồ sơ" })).toBeEnabled();
  }

  await expect.poll(() => fieldState(page, SELF_KEYS)).toEqual({
    hoTen: { value: "Nguyễn Văn An", locked: true },
    soDinhDanh: { value: "001090000001", locked: true },
    ngaySinh: { value: "1990-05-20T00:00:00+07:00", locked: true },
    gioiTinh: { value: "NAM", locked: true },
  });
  await expect(form.locator('input[name="data[hoTen]"]')).toBeDisabled();
  await evidence(page, "14-nop-ho-so-dien-san");

  await form.locator('input[name^="data[doiTuongKhai]"][value="KHAI_HO"]').check({ force: true });
  await expect.poll(() => fieldState(page, ["hoTen", "soDinhDanh"])).toEqual({
    hoTen: { value: "", locked: false },
    soDinhDanh: { value: "", locked: false },
  });
  await expect(form.locator('input[name="data[hoTen]"]')).toBeEnabled();
  await evidence(page, "15-nop-ho-so-khai-ho");
  await form.locator('input[name^="data[doiTuongKhai]"][value="CHINH_CHU"]').check({ force: true });
  await expect.poll(() => fieldState(page, SELF_KEYS)).toMatchObject({
    hoTen: { value: "Nguyễn Văn An", locked: true },
    soDinhDanh: { value: "001090000001", locked: true },
  });

  await page.evaluate((rest) => {
    const w = window as unknown as { Formio: { forms: Record<string, { submission: { data: object } }> } };
    const instance = Object.values(w.Formio.forms).at(-1)!;
    instance.submission = { data: { ...instance.submission.data, ...rest } };
  }, REST_OF_FORM);
  await page.waitForTimeout(1500);
  await page.evaluate(() => {
    const w = window as unknown as { Formio: { forms: Record<string, { getComponent: (k: string) => { setValue: (v: unknown) => void } }> } };
    const instance = Object.values(w.Formio.forms).at(-1)!;
    instance.getComponent("xaPhuongDacKhu").setValue(4);
    instance.getComponent("xaTamTru").setValue(4);
  });

  await page.getByTestId("file-input-CT01").setInputFiles(path.join(FIXTURES, "to-khai-ct01.pdf"));
  await expect(page.getByTestId("doc-row-CT01")).toContainText("to-khai-ct01.pdf");

  await page.getByRole("button", { name: "Nộp hồ sơ" }).click();
  await expect(page.getByTestId("form-error")).toHaveText("Hồ sơ còn thiếu giấy tờ bắt buộc.");
  await expect(page.getByTestId("doc-error-CHO_O_HOP_PHAP")).toContainText("Vui lòng đính kèm Giấy tờ chứng minh chỗ ở hợp pháp");
  await evidence(page, "10-nop-ho-so-thieu-giay-to");

  await page.getByTestId("file-input-CHO_O_HOP_PHAP").setInputFiles(path.join(FIXTURES, "hop-dong-thue-nha.pdf"));
  await expect(page.getByTestId("doc-row-CHO_O_HOP_PHAP")).toContainText("hop-dong-thue-nha.pdf");
  await page.getByRole("button", { name: "Nộp hồ sơ" }).click();
  const success = page.getByTestId("submit-success");
  await expect(success).toContainText(/Nộp hồ sơ thành công\. Mã hồ sơ: HS-\d{8}-\d{6}\. Hạn giải quyết: \d{2}\/\d{2}\/\d{4}\./);
  const code = (await success.textContent())!.match(/HS-\d{8}-\d{6}/)![0];
  await evidence(page, "11-nop-ho-so-thanh-cong");

  await page.getByTestId("nav-my-applications").click();
  const row = page.getByTestId("application-row").filter({ hasText: code });
  await expect(row).toContainText("Đăng ký tạm trú");
  await expect(row.getByTestId("status-badge")).toHaveText("Đã nộp");
  await evidence(page, "12-ho-so-cua-toi");

  await row.getByRole("link", { name: code }).click();
  await expect(page.getByTestId("application-code")).toHaveText(code);
  await expect(page.getByTestId("document-list")).toContainText("to-khai-ct01.pdf");
  await expect(page.getByTestId("document-list")).toContainText("hop-dong-thue-nha.pdf");
  await expect(page.getByTestId("application-history")).toContainText("Tạo hồ sơ");
  await expect(page.getByTestId("application-history")).toContainText("Nộp hồ sơ");
  await expect(page.getByTestId("formio-form")).toHaveAttribute("data-ready", "true", { timeout: 30_000 });
  await expect(page.getByTestId("formio-form").locator('input[name="data[hoTen]"]')).toHaveValue("Nguyễn Văn An");
  await evidence(page, "13-chi-tiet-ho-so");
});

test("UT-S20 Tạm vắng: địa chỉ cư trú điền theo loại nơi cư trú đã chọn", async ({ page }) => {
  test.setTimeout(90_000);
  await login(page, "001090000002", "Trần Thị Bình");
  await page.goto("/thu-tuc/TAM_VANG/nop-ho-so");
  const form = page.getByTestId("formio-form");
  await expect(form).toHaveAttribute("data-ready", "true", { timeout: 30_000 });
  const keys = ["hoTen", "quocTich", "tinhCuTru", "xaCuTru", "diaChiCuTru"];
  const radio = (v: string) => form.locator(`input[name^="data[loaiNoiCuTru]"][value="${v}"]`);

  await expect.poll(() => fieldState(page, keys)).toMatchObject({
    hoTen: { value: "Trần Thị Bình", locked: true },
    quocTich: { locked: true },
    xaCuTru: { value: 4, locked: true },
    diaChiCuTru: { value: "Số 30 phố Kim Mã", locked: true },
  });

  await radio("TAM_TRU").check({ force: true });
  await expect.poll(() => fieldState(page, keys)).toMatchObject({
    hoTen: { locked: true },
    xaCuTru: { value: 8, locked: true },
    diaChiCuTru: { value: "Số 7 phố Đội Cấn", locked: true },
  });
  await evidence(page, "16-tam-vang-dien-san-tam-tru");

  await radio("KHAC").check({ force: true });
  await expect.poll(() => fieldState(page, keys)).toMatchObject({
    hoTen: { locked: true },
    quocTich: { locked: true },
    diaChiCuTru: { value: "", locked: false },
    xaCuTru: { locked: false },
  });
});
