/* Test nộp bổ sung hồ sơ (SCR-CIT-005, SCR-CIT-009), giả lập API; biểu mẫu Form.io là thật. */
import { expect, test, type Page, type Route } from "@playwright/test";

const USER = { id: "1", tenDangNhap: "001090000001", hoTen: "Nguyễn Văn An", vaiTro: "CITIZEN" };
const MA_HO_SO = "HS-20261223-000001";
const HO_SO = {
  id: "h1",
  maHoSo: MA_HO_SO,
  maThuTuc: "TAM_TRU",
  tenThuTuc: "Đăng ký tạm trú",
  trangThai: "NEED_SUPPLEMENT",
  ngayNop: "2026-12-23T01:00:00Z",
  hanGiaiQuyet: "2026-12-28",
  bieuMau: {
    display: "form",
    components: [{ type: "textfield", key: "hoTen", label: "Họ tên", input: true, validate: { required: true } }],
  },
  duLieuToKhai: { hoTen: "An" },
  giayToYeuCau: [{ maGiayTo: "CT01", tenGiayTo: "Tờ khai CT01", batBuoc: true }],
  tepDinhKem: [
    {
      id: "t1",
      maGiayTo: "CT01",
      tenTep: "cu.pdf",
      loaiTep: "application/pdf",
      dungLuong: 2048,
      ngayTai: "2026-12-23T00:30:00Z",
    },
  ],
  lichSu: [
    {
      thaoTac: "SUBMIT",
      trangThaiSau: "SUBMITTED",
      tenNguoiThucHien: "Nguyễn Văn An",
      ghiChu: null,
      ngayTao: "2026-12-23T01:00:00Z",
    },
    {
      thaoTac: "REQUEST_SUPPLEMENT",
      trangThaiSau: "NEED_SUPPLEMENT",
      tenNguoiThucHien: "Cán bộ Bình",
      ghiChu: "Tờ khai CT01 bị mờ",
      ngayTao: "2026-12-24T01:00:00Z",
    },
  ],
};
const DA_BO_SUNG = { ...HO_SO, trangThai: "SUBMITTED", hanGiaiQuyet: "2026-12-31" };
const THANH_CONG = `Nộp bổ sung hồ sơ thành công. Mã hồ sơ: ${MA_HO_SO}. Hạn giải quyết mới: 31/12/2026.`;
const oHoTen = (page: Page) => page.locator('input[name="data[hoTen]"]').filter({ visible: true });
const nutGui = (page: Page) => page.getByRole("button", { name: "Gửi bổ sung" });

/** Ghi lại các lời gọi làm thay đổi dữ liệu; docHoSo trả hồ sơ cho mỗi lần đọc. */
async function giaLap(page: Page, docHoSo: () => object, nop = (r: Route) => r.fulfill({ json: DA_BO_SUNG })) {
  const daGoi: string[] = [];
  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: USER }));
  await page.route(/\/api\/ho-so/, (r) => {
    const req = r.request();
    const { pathname, search } = new URL(req.url());
    if (req.method() === "GET") {
      return r.fulfill({
        json: search ? { danhSach: [HO_SO], trang: 0, kichThuoc: 20, tongSo: 1, tongSoTrang: 1 } : docHoSo(),
      });
    }
    const laTep = pathname.endsWith("/tep");
    daGoi.push([req.method(), pathname, laTep ? "" : (req.postData() ?? "")].join(" ").trim());
    if (pathname.endsWith("/nop-bo-sung")) return nop(r);
    if (!laTep) return r.fulfill({ json: HO_SO });
    return r.fulfill({
      status: 201,
      json: { ...HO_SO.tepDinhKem[0], id: "t2", tenTep: "moi.pdf", ngayTai: "2026-12-25T01:00:00Z" },
    });
  });
  return daGoi;
}

test("UT-S97 chi tiết hiện yêu cầu của cán bộ; hồ sơ khác trạng thái thì không có nút bổ sung", async ({ page }) => {
  let hoSo: object = HO_SO;
  await giaLap(page, () => hoSo);
  await page.goto("/ho-so");
  await expect(page.getByRole("link", { name: "Bổ sung hồ sơ" })).toHaveAttribute("href", "/ho-so/h1/bo-sung");
  await page.goto("/ho-so/h1");
  await expect(page.getByTestId("supplement-request")).toContainText("Tờ khai CT01 bị mờ");
  hoSo = { ...HO_SO, trangThai: "REJECTED" };
  await page.reload();
  await expect(page.getByTestId("application-info")).toContainText("Từ chối");
  await expect(page.getByRole("link", { name: "Bổ sung hồ sơ" })).toHaveCount(0);
});

test("UT-S98 sửa tờ khai, thêm tệp, ghi chú rồi gửi bổ sung", async ({ page }) => {
  const daGoi = await giaLap(page, () => HO_SO);
  await page.goto("/ho-so/h1");
  await page.getByRole("link", { name: "Bổ sung hồ sơ" }).click();
  await expect(page).toHaveURL("/ho-so/h1/bo-sung");
  await expect(page.getByTestId("supplement-request").filter({ visible: true })).toContainText("Tờ khai CT01 bị mờ");
  await expect(oHoTen(page)).toHaveValue("An");
  await expect(oHoTen(page)).toBeEnabled();

  const dongCt01 = page.getByTestId("doc-row-CT01").filter({ visible: true });
  await expect(dongCt01).toContainText("Đã nộp trước đó");
  await expect(page.getByRole("button", { name: "Xóa cu.pdf" })).toHaveCount(0);
  await page
    .getByTestId("file-input-CT01")
    .setInputFiles({ name: "moi.pdf", mimeType: "application/pdf", buffer: Buffer.from("%PDF-1.4") });
  await expect(page.getByRole("button", { name: "Xóa moi.pdf" })).toBeVisible();

  await oHoTen(page).fill("Nguyễn Văn An");
  await page.getByLabel("Ghi chú phản hồi").fill("Đã chụp lại");
  await nutGui(page).click();
  await expect(page.getByTestId("submit-success")).toContainText(THANH_CONG);
  expect(daGoi).toHaveLength(3);
  expect(daGoi[0]).toBe("POST /api/ho-so/h1/tep");
  expect(daGoi[1]).toMatch(/^PUT \/api\/ho-so\/h1 \{"duLieuToKhai":\{.*"hoTen":"Nguyễn Văn An"/);
  expect(daGoi[2]).toBe('POST /api/ho-so/h1/nop-bo-sung {"ghiChu":"Đã chụp lại"}');
});

test("UT-S99 hồ sơ không ở trạng thái cần bổ sung thì không cho sửa", async ({ page }) => {
  await giaLap(page, () => DA_BO_SUNG);
  await page.goto("/ho-so/h1/bo-sung");
  await expect(page.getByTestId("form-error")).toHaveText("Hồ sơ không ở trạng thái cần bổ sung.");
  await expect(nutGui(page)).toHaveCount(0);
  await expect(page.getByTestId("formio-form")).toHaveCount(0);
});

test("UT-S100 mất phản hồi khi gửi: chưa nhận thì cho gửi lại, đã nhận thì báo thành công", async ({ page }) => {
  let hoSo: object = HO_SO;
  await giaLap(
    page,
    () => hoSo,
    (r) => r.abort(),
  );
  await page.goto("/ho-so/h1/bo-sung");
  await nutGui(page).click();
  await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
  hoSo = DA_BO_SUNG;
  await nutGui(page).click();
  await expect(page.getByTestId("submit-success")).toContainText(THANH_CONG);
});
