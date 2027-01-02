/* Test điền sẵn và khóa ô tờ khai (F-CIT-009, UT-S18..UT-S20), giả lập API; biểu mẫu Form.io là thật. */
import { expect, test, type Page } from "@playwright/test";

const USER = { id: "1", tenDangNhap: "001090000001", hoTen: "Nguyễn Văn An", vaiTro: "CITIZEN" };
const radio = (key: string, values: [string, string][]) => ({
  type: "radio",
  key,
  label: key,
  input: true,
  values: values.map(([value, label]) => ({ value, label })),
});
const oChu = (key: string) => ({ type: "textfield", key, label: key, input: true });
const thuTuc = {
  maThuTuc: "TAM_TRU",
  choLuuNhap: true, // UT-S20 mở lại nháp
  maQuocGia: "1.004194",
  tenThuTuc: "Đăng ký tạm trú",
  linhVuc: "Cư trú",
  coQuanGiaiQuyet: "Công an xã",
  soNgayXuLy: 3,
  lePhi: null,
  canCuPhapLy: null,
  moTa: null,
  giayToYeuCau: [],
  bieuMau: {
    display: "form",
    components: [
      radio("doiTuongKhai", [
        ["CHINH_CHU", "Chính chủ"],
        ["KHAI_HO", "Khai hộ"],
      ]),
      radio("loaiNoiCuTru", [
        ["THUONG_TRU", "Thường trú"],
        ["TAM_TRU", "Tạm trú"],
        ["KHAC", "Khác"],
      ]),
      oChu("hoTen"),
      oChu("sdtLienHe"),
      oChu("diaChiCuTru"),
      { type: "checkbox", key: "nguoiNuocNgoai", label: "Người nước ngoài", input: true },
      { ...oChu("soCccd"), conditional: { show: false, when: "nguoiNuocNgoai", eq: true } },
    ],
  },
};
const truong = (khoa: string, giaTri: string, khoaSua: boolean, dieuKien: object | null = null) => ({
  khoa,
  giaTri,
  khoaSua,
  dienKhi: { khoa: "doiTuongKhai", bang: "CHINH_CHU" },
  dieuKien,
});
const DIEN_SAN = {
  truong: [
    truong("hoTen", "Nguyễn Văn An", true),
    truong("sdtLienHe", "0912345678", false),
    { ...truong("soCccd", "001090000001", true), dienKhi: null },
    truong("diaChiCuTru", "Số 12 Đội Cấn", true, { khoa: "loaiNoiCuTru", bang: "THUONG_TRU" }),
    truong("diaChiCuTru", "Số 7 Ngọc Hà", true, { khoa: "loaiNoiCuTru", bang: "TAM_TRU" }),
  ],
};
const o = (page: Page, key: string) => page.locator(`input[name="data[${key}]"]`);
const chon = (page: Page, name: string) => page.getByRole("radio", { name, exact: true }).check();

async function moTrang(page: Page, nhap: object | null = null) {
  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: USER }));
  await page.route("**/api/thu-tuc/TAM_TRU", (r) => r.fulfill({ json: thuTuc }));
  await page.route("**/api/du-lieu-dan-cu/toi/dien-san?*", (r) => r.fulfill({ json: DIEN_SAN }));
  await page.route(/\/api\/ho-so/, (r) => {
    if (new URL(r.request().url()).pathname === "/api/ho-so/h1") return r.fulfill({ json: nhap! });
    return r.fulfill({ json: { danhSach: nhap ? [nhap] : [], trang: 0, kichThuoc: 1, tongSo: 0, tongSoTrang: 0 } });
  });
  await page.goto("/thu-tuc/TAM_TRU/nop-ho-so");
  await expect(page.getByTestId("formio-form")).toHaveAttribute("data-ready", "true");
}

test("UT-S18 chính chủ thì điền và khóa; chuyển khai hộ thì xóa và mở khóa", async ({ page }) => {
  await moTrang(page);
  await chon(page, "Chính chủ");
  await expect(o(page, "hoTen")).toHaveValue("Nguyễn Văn An");
  await expect(o(page, "hoTen")).toBeDisabled();
  await expect(o(page, "sdtLienHe")).toHaveValue("0912345678");
  await expect(o(page, "sdtLienHe")).toBeEnabled();
  await chon(page, "Khai hộ");
  await expect(o(page, "hoTen")).toHaveValue("");
  await expect(o(page, "hoTen")).toBeEnabled();
  await expect(o(page, "sdtLienHe")).toHaveValue("");
});

test("UT-S19 địa chỉ đổi theo loại nơi cư trú", async ({ page }) => {
  await moTrang(page);
  await chon(page, "Chính chủ");
  await chon(page, "Thường trú");
  await expect(o(page, "diaChiCuTru")).toHaveValue("Số 12 Đội Cấn");
  await chon(page, "Tạm trú");
  await expect(o(page, "diaChiCuTru")).toHaveValue("Số 7 Ngọc Hà");
  await chon(page, "Khác");
  await expect(o(page, "diaChiCuTru")).toHaveValue("");
  await expect(o(page, "diaChiCuTru")).toBeEnabled();
});

test("UT-S20 mở lại nháp rồi khai hộ thì không còn liên hệ của chủ tài khoản", async ({ page }) => {
  await moTrang(page, {
    id: "h1",
    maHoSo: null,
    trangThai: "DRAFT",
    ...thuTuc,
    hanGiaiQuyet: null,
    tepDinhKem: [],
    duLieuToKhai: { doiTuongKhai: "CHINH_CHU", hoTen: "Nguyễn Văn An", sdtLienHe: "0912345678" },
  });
  await expect(o(page, "hoTen")).toBeDisabled();
  await chon(page, "Khai hộ");
  await expect(o(page, "sdtLienHe")).toHaveValue("");
});

test("Ô khóa bị ẩn theo điều kiện thì không điền lại liên tục; hiện lại thì có giá trị", async ({ page }) => {
  await page.addInitScript(() => {
    const goc = window.setTimeout.bind(window);
    Object.assign(window, { soLanHen: 0 });
    window.setTimeout = ((...thamSo: Parameters<typeof setTimeout>) => {
      (window as unknown as { soLanHen: number }).soLanHen++;
      return goc(...thamSo);
    }) as typeof window.setTimeout;
  });
  const demLanHen = () => page.evaluate(() => (window as unknown as { soLanHen: number }).soLanHen);
  await moTrang(page);
  await expect(o(page, "soCccd")).toHaveValue("001090000001");
  await page.getByLabel("Người nước ngoài").check();
  await expect(o(page, "soCccd")).toHaveCount(0);
  await page.waitForTimeout(1000);
  const truoc = await demLanHen();
  await page.waitForTimeout(2000);
  expect((await demLanHen()) - truoc).toBeLessThan(10);
  await page.getByLabel("Người nước ngoài").uncheck();
  await expect(o(page, "soCccd")).toHaveValue("001090000001");
  await expect(o(page, "soCccd")).toBeDisabled();
});
