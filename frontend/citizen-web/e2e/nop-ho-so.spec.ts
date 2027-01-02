/* Test nộp hồ sơ của người dân (SCR-CIT-003), giả lập API; biểu mẫu Form.io là thật. */
import { expect, test, type Page, type Route } from "@playwright/test";

const USER = { id: "1", tenDangNhap: "001090000001", hoTen: "Nguyễn Văn An", vaiTro: "CITIZEN" };
const THU_TUC = {
  maThuTuc: "TAM_TRU",
  maQuocGia: "1.004194",
  tenThuTuc: "Đăng ký tạm trú",
  linhVuc: "Cư trú",
  coQuanGiaiQuyet: "Công an xã",
  soNgayXuLy: 3,
  lePhi: null,
  canCuPhapLy: null,
  moTa: null,
  giayToYeuCau: [
    { maGiayTo: "CT01", tenGiayTo: "Tờ khai CT01", batBuoc: true },
    { maGiayTo: "CHO_O_HOP_PHAP", tenGiayTo: "Giấy tờ chỗ ở", batBuoc: true, loaiTep: ["pdf"], dungLuongToiDaKb: 500 },
  ],
  bieuMau: {
    display: "form",
    components: [{ type: "textfield", key: "hoTen", label: "Họ tên (*)", input: true, validate: { required: true } }],
  },
};
const PNG = Buffer.from(
  "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==",
  "base64",
);
const LOI_THIEU_GIAY = {
  code: "MSG-E015",
  message: "Hồ sơ còn thiếu giấy tờ bắt buộc.",
  fields: { CHO_O_HOP_PHAP: "Vui lòng đính kèm Giấy tờ chỗ ở." },
};
const hoSo = (them: object = {}) => ({
  id: "h1",
  maHoSo: null,
  trangThai: "DRAFT",
  ...THU_TUC,
  duLieuToKhai: {},
  hanGiaiQuyet: null,
  tepDinhKem: [],
  ...them,
});
const oHoTen = (page: Page) => page.locator('input[name="data[hoTen]"]');
const nut = (page: Page, name: string) => page.getByRole("button", { name, exact: true });

/** Ghi lại các lời gọi làm thay đổi dữ liệu, theo dạng "POST /api/ho-so {body}". */
async function moTrang(
  page: Page,
  {
    nhap = null as object | null,
    nop = (r: Route) => r.fulfill({ json: {} }),
    bieuMau = THU_TUC.bieuMau as object,
    // Mặc định chạy luồng có nháp (như GPLX); false là thủ tục nộp một lần như cư trú.
    choLuuNhap = true,
  } = {},
) {
  const daGoi: string[] = [];
  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: USER }));
  await page.route("**/api/thu-tuc/TAM_TRU", (r) => r.fulfill({ json: { ...THU_TUC, bieuMau, choLuuNhap } }));
  await page.route(/\/api\/ho-so/, (r) => {
    const req = r.request();
    const { pathname, searchParams } = new URL(req.url());
    if (req.method() === "GET") {
      if (pathname.includes("/tep/")) return r.fulfill({ body: PNG, contentType: "image/png" });
      if (pathname === "/api/ho-so/h1") return r.fulfill({ json: nhap! });
      // Đọc lại sau khi nộp một lần hỏng: ID mới chưa có trên máy chủ.
      if (pathname !== "/api/ho-so") return r.fulfill({ status: 404, json: { code: "MSG-E010" } });
      expect(Object.fromEntries(searchParams)).toEqual({ trangThai: "DRAFT", maThuTuc: "TAM_TRU", kichThuoc: "1" });
      return r.fulfill({ json: { danhSach: nhap ? [nhap] : [], trang: 0, kichThuoc: 1, tongSo: 0, tongSoTrang: 0 } });
    }
    if (!choLuuNhap && pathname.endsWith("/nop")) {
      daGoi.push(`${req.method()} ${pathname} ${req.postDataBuffer()!.toString("utf8")}`);
      return nop(r);
    }
    const laTep = pathname.endsWith("/tep");
    daGoi.push([req.method(), pathname, laTep ? "" : (req.postData() ?? "")].join(" ").trim());
    if (pathname.endsWith("/nop")) return nop(r);
    if (req.method() === "DELETE") return r.fulfill({ status: 204 });
    if (!laTep) return r.fulfill({ json: hoSo() });
    const noiDung = req.postDataBuffer()!.toString("latin1");
    if (noiDung.includes("sai.docx"))
      return r.fulfill({ status: 400, json: { code: "MSG-E012", message: "Chỉ chấp nhận tệp PDF." } });
    return r.fulfill({
      status: 201,
      json: { id: "t1", maGiayTo: "CT01", tenTep: "anh.png", loaiTep: "image/png", dungLuong: 2048, ngayTai: "" },
    });
  });
  await page.goto("/thu-tuc/TAM_TRU/nop-ho-so");
  await expect(page.getByTestId("formio-form")).toHaveAttribute("data-ready", "true");
  return daGoi;
}
const chonTep = (page: Page, maGiayTo: string, name: string, mimeType: string) =>
  page.getByTestId(`file-input-${maGiayTo}`).setInputFiles({ name, mimeType, buffer: PNG });

test("UT-S70 đã đăng nhập thì từ trang chi tiết sang trang nộp hồ sơ", async ({ page }) => {
  await moTrang(page);
  await page.getByRole("link", { name: "← Đăng ký tạm trú" }).click();
  await page.getByTestId("start-submit").click();
  await expect(page).toHaveURL("/thu-tuc/TAM_TRU/nop-ho-so");
});

test("Chưa đăng nhập thì mời đăng nhập", async ({ page }) => {
  await page.goto("/thu-tuc/TAM_TRU/nop-ho-so");
  await expect(page.getByRole("main").getByRole("link", { name: "đăng nhập" })).toHaveAttribute("href", "/dang-nhap");
});

test("UT-S12 mở trang không tạo nháp; lưu lần đầu tạo hồ sơ, lần sau cập nhật", async ({ page }) => {
  const daGoi = await moTrang(page);
  await expect(page.getByTestId("document-list").getByRole("listitem")).toHaveCount(2);
  await expect(page.getByTestId("formio-form")).not.toContainText("(*)");
  expect(daGoi).toEqual([]);
  await oHoTen(page).fill("An");
  await nut(page, "Lưu nháp").click();
  await expect(page.getByTestId("form-notice")).toHaveText("Đã lưu nháp hồ sơ.");
  await oHoTen(page).fill("Bình");
  await nut(page, "Lưu nháp").click();
  await expect.poll(() => daGoi).toHaveLength(2);
  expect(daGoi[0]).toMatch(/^POST \/api\/ho-so \{"maThuTuc":"TAM_TRU","duLieuToKhai":\{.*"hoTen":"An"/);
  expect(daGoi[1]).toMatch(/^PUT \/api\/ho-so\/h1 \{"duLieuToKhai":\{.*"hoTen":"Bình"/);
});

test("Có nháp cũ thì nạp lại tờ khai và tệp, không tạo hồ sơ mới", async ({ page }) => {
  const tep = {
    id: "t0",
    maGiayTo: "CT01",
    tenTep: "cu.pdf",
    loaiTep: "application/pdf",
    dungLuong: 1024,
    ngayTai: "",
  };
  const daGoi = await moTrang(page, { nhap: hoSo({ duLieuToKhai: { hoTen: "Đã lưu" }, tepDinhKem: [tep] }) });
  await expect(oHoTen(page)).toHaveValue("Đã lưu");
  await expect(page.getByText("Đang tiếp tục hồ sơ nháp đã lưu.")).toBeVisible();
  await page.getByRole("button", { name: "Xóa cu.pdf" }).click();
  await expect(page.getByTestId("doc-row-CT01")).not.toContainText("cu.pdf");
  expect(daGoi).toEqual(["DELETE /api/ho-so/h1/tep/t0"]);
});

test("UT-S13 tải ảnh: tự tạo nháp, xem trước, phóng to; tệp sai loại báo lỗi dưới dòng", async ({ page }) => {
  const daGoi = await moTrang(page);
  await chonTep(page, "CT01", "anh.png", "image/png");
  await expect(page.getByTestId("doc-row-CT01")).toContainText("anh.png");
  await page.getByRole("button", { name: "Phóng to ảnh anh.png" }).click();
  await expect(page.getByRole("dialog")).toBeVisible();
  await page.getByRole("button", { name: "Đóng" }).click();
  await chonTep(page, "CHO_O_HOP_PHAP", "sai.docx", "application/msword");
  await expect(page.getByTestId("doc-error-CHO_O_HOP_PHAP")).toHaveText("Chỉ chấp nhận tệp PDF.");
  expect(daGoi.map((d) => d.split(" {")[0])).toEqual([
    "POST /api/ho-so",
    "POST /api/ho-so/h1/tep",
    "POST /api/ho-so/h1/tep",
  ]);
});

test("UT-S75 đủ 5 tệp thì khóa nút chọn của loại giấy tờ đó; xóa bớt thì chọn lại được", async ({ page }) => {
  const tepDinhKem = [1, 2, 3, 4, 5].map((i) => ({
    id: `t${i}`,
    maGiayTo: "CT01",
    tenTep: `trang-${i}.pdf`,
    loaiTep: "application/pdf",
    dungLuong: 1024,
    ngayTai: "",
  }));
  await moTrang(page, { nhap: hoSo({ tepDinhKem }) });
  const dongCt01 = page.getByTestId("doc-row-CT01");
  await expect(dongCt01).toContainText("Đã đủ 5 tệp");
  await expect(page.getByTestId("file-input-CT01")).toBeDisabled();
  await expect(page.getByTestId("file-input-CHO_O_HOP_PHAP")).toBeEnabled();
  await page.getByRole("button", { name: "Xóa trang-5.pdf" }).click();
  await expect(page.getByTestId("file-input-CT01")).toBeEnabled();
  await expect(dongCt01).not.toContainText("Đã đủ 5 tệp");
});

test("Tờ khai thiếu ô bắt buộc thì không gọi API", async ({ page }) => {
  const daGoi = await moTrang(page);
  await nut(page, "Nộp hồ sơ").click();
  await expect(page.locator(".formio-errors").filter({ hasText: "Họ tên" }).first()).toBeVisible();
  await expect(nut(page, "Nộp hồ sơ")).toBeEnabled();
  expect(daGoi).toEqual([]);
});

test("UT-S14, UT-S15 thiếu giấy tờ thì báo lỗi dưới dòng; đủ thì hiện mã hồ sơ và hạn", async ({ page }) => {
  let lan = 0;
  const daNop = hoSo({ maHoSo: "HS-20261223-000001", trangThai: "SUBMITTED", hanGiaiQuyet: "2026-12-28" });
  const daGoi = await moTrang(page, {
    nop: (r) => (lan++ === 0 ? r.fulfill({ status: 400, json: LOI_THIEU_GIAY }) : r.fulfill({ json: daNop })),
  });
  await oHoTen(page).fill("An");
  await nut(page, "Nộp hồ sơ").click();
  await expect(page.getByTestId("form-error")).toHaveText(LOI_THIEU_GIAY.message);
  await expect(page.getByTestId("doc-error-CHO_O_HOP_PHAP")).toHaveText(LOI_THIEU_GIAY.fields.CHO_O_HOP_PHAP);
  await nut(page, "Nộp hồ sơ").click();
  await expect(page.getByTestId("submit-success")).toContainText(
    "Nộp hồ sơ thành công. Mã hồ sơ: HS-20261223-000001. Hạn giải quyết: 28/12/2026.",
  );
  expect(daGoi.map((d) => d.split(" {")[0])).toEqual([
    "POST /api/ho-so",
    "POST /api/ho-so/h1/nop",
    "PUT /api/ho-so/h1",
    "POST /api/ho-so/h1/nop",
  ]);
});

test("Nộp xong rồi mở lại cùng thủ tục thì được tờ khai trống; người khác đăng nhập không thấy dữ liệu cũ", async ({
  page,
}) => {
  const daNop = hoSo({ maHoSo: "HS-20261223-000001", trangThai: "SUBMITTED", hanGiaiQuyet: "2026-12-28" });
  await moTrang(page, { nop: (r) => r.fulfill({ json: daNop }) });
  await page.route("**/api/thu-tuc", (r) => r.fulfill({ json: [THU_TUC] }));
  const moLai = async () => {
    await page.getByRole("link", { name: "Xem chi tiết Đăng ký tạm trú" }).click();
    await page.getByTestId("start-submit").click();
    await expect(page.getByTestId("formio-form").filter({ visible: true })).toHaveAttribute("data-ready", "true");
    await expect(oHoTen(page).filter({ visible: true })).toHaveValue("");
  };
  await oHoTen(page).fill("An");
  await nut(page, "Nộp hồ sơ").click();
  await page.getByTestId("submit-success").getByRole("link", { name: "← Danh mục thủ tục" }).click();
  await moLai();

  await oHoTen(page).filter({ visible: true }).fill("Dữ liệu của An");
  await nut(page, "Đăng xuất").click();
  await page.route("**/api/xac-thuc/dang-nhap", (r) =>
    r.fulfill({
      json: {
        token: "token-khac",
        hetHanLuc: "2099-01-01T00:00:00Z",
        nguoiDung: { ...USER, id: "2", hoTen: "Trần Thị Bình" },
      },
    }),
  );
  await page.getByLabel("Tên đăng nhập").fill("001090000002");
  await page.getByLabel("Mật khẩu").fill("mat-khau-gia-lap");
  await nut(page, "Đăng nhập").click();
  await moLai();
});

test("Rời trang khi đang nộp, kết quả về muộn thì lần mở sau vẫn là tờ khai trống", async ({ page }) => {
  let traKetQua = () => {};
  const choPhepTra = new Promise<void>((xong) => (traKetQua = xong));
  const daNop = hoSo({ maHoSo: "HS-20261223-000001", trangThai: "SUBMITTED", hanGiaiQuyet: "2026-12-28" });
  const daGoi = await moTrang(page, {
    nop: async (r) => {
      await choPhepTra;
      await r.fulfill({ json: daNop });
    },
  });
  await oHoTen(page).fill("An");
  await nut(page, "Nộp hồ sơ").click();
  await expect.poll(() => daGoi).toHaveLength(2);
  await page.getByRole("link", { name: "← Đăng ký tạm trú" }).click();
  await expect(page.getByTestId("start-submit")).toBeVisible();
  const daTra = page.waitForResponse("**/nop");
  traKetQua();
  await (await daTra).finished();
  await page.getByTestId("start-submit").click();
  await expect(page.getByTestId("formio-form").filter({ visible: true })).toHaveAttribute("data-ready", "true");
  await expect(oHoTen(page).filter({ visible: true })).toHaveValue("");
});

test("Danh sách chọn mở lên trên không bị khung thẻ cắt, chọn được mục đầu", async ({ page }) => {
  const values = Array.from({ length: 30 }, (_, i) => ({ label: `Tỉnh ${i + 1}`, value: String(i + 1) }));
  const tinh = { type: "select", key: "tinh", label: "Tỉnh", input: true, data: { values } };
  const bieuMau = {
    display: "form",
    components: [
      { type: "content", key: "dem", html: '<div style="height:900px"></div>', input: false },
      { type: "panel", key: "the", title: "Thẻ", components: [tinh], input: false },
    ],
  };
  await moTrang(page, { nhap: hoSo({ bieuMau }) });
  const oTinh = page.locator(".formio-component-tinh");
  await oTinh.evaluate((e) => e.scrollIntoView({ block: "end" }));
  await oTinh.locator(".choices").click();
  await expect(oTinh.locator(".choices.is-flipped")).toBeVisible();
  await oTinh.locator(".choices__item--choice", { hasText: "Tỉnh 1" }).first().click();
  await expect(oTinh.locator(".choices__list--single")).toContainText("Tỉnh 1");
});

test("Mất mạng khi nộp thì báo MSG-E999 và cho nộp lại", async ({ page }) => {
  await moTrang(page, { nop: (r) => r.abort() });
  await oHoTen(page).fill("An");
  await nut(page, "Nộp hồ sơ").click();
  await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
  await expect(nut(page, "Nộp hồ sơ")).toBeEnabled();
});

test("Máy chủ đã nhận hồ sơ nhưng mất phản hồi thì bấm nộp lại hiện mã hồ sơ, không báo lỗi", async ({ page }) => {
  const daNop = hoSo({ maHoSo: "HS-20261223-000001", trangThai: "SUBMITTED", hanGiaiQuyet: "2026-12-28" });
  let coMang = false;
  await moTrang(page, { nop: (r) => r.abort() });
  await page.route("**/api/ho-so/h1", (r) => {
    if (!coMang) return r.abort();
    if (r.request().method() === "GET") return r.fulfill({ json: daNop });
    return r.fulfill({
      status: 409,
      json: { code: "MSG-E011", message: "Hồ sơ không ở trạng thái cho phép thao tác này." },
    });
  });
  await oHoTen(page).fill("An");
  await nut(page, "Nộp hồ sơ").click();
  await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
  coMang = true;
  await nut(page, "Nộp hồ sơ").click();
  await expect(page.getByTestId("submit-success")).toContainText("Mã hồ sơ: HS-20261223-000001.");
});

test("Rời trang khi tờ khai chưa lưu thì hỏi lại; đã lưu thì không hỏi", async ({ page }) => {
  await moTrang(page);
  const daHoi: string[] = [];
  let dongY = false;
  page.on("dialog", (d) => {
    daHoi.push(d.type());
    return dongY ? d.accept() : d.dismiss();
  });
  const veChiTiet = page.getByRole("link", { name: "← Đăng ký tạm trú" });

  await oHoTen(page).fill("An");
  await veChiTiet.click();
  await expect.poll(() => daHoi).toEqual(["confirm"]);
  await expect(oHoTen(page)).toHaveValue("An");

  await nut(page, "Lưu nháp").click();
  await expect(page.getByTestId("form-notice")).toBeVisible();
  await veChiTiet.click();
  await expect(page.getByTestId("start-submit")).toBeVisible();
  expect(daHoi).toEqual(["confirm"]);

  await page.getByTestId("start-submit").click();
  await expect(page.getByTestId("formio-form").filter({ visible: true })).toHaveAttribute("data-ready", "true");
  dongY = true;
  await oHoTen(page).filter({ visible: true }).fill("Bình");
  await page.reload();
  expect(daHoi).toEqual(["confirm", "beforeunload"]);
});

test("Phiên hết hạn khi đang kê khai: giữ tờ khai, đăng nhập ở thẻ khác rồi lưu lại được", async ({ page }) => {
  await moTrang(page);
  let conPhien = false;
  let soLanGui = 0;
  await page.route("**/api/ho-so", (r) => {
    soLanGui++;
    return conPhien ? r.fulfill({ json: hoSo() }) : r.fulfill({ status: 401 });
  });
  await oHoTen(page).fill("Nguyễn Văn An");
  await nut(page, "Lưu nháp").click();
  await expect(page.getByTestId("form-error")).toContainText("Phiên đăng nhập đã hết hạn.");
  await expect(page.getByTestId("form-error").getByRole("link", { name: "Đăng nhập ở thẻ mới" })).toHaveAttribute(
    "target",
    "_blank",
  );
  await expect(oHoTen(page)).toHaveValue("Nguyễn Văn An");

  await chonTep(page, "CT01", "anh.png", "image/png");
  await expect.poll(() => soLanGui).toBe(2);
  await expect(page.getByTestId("form-error")).toContainText("Phiên đăng nhập đã hết hạn.");

  conPhien = true;
  await nut(page, "Lưu nháp").click();
  await expect(page.getByTestId("form-notice")).toHaveText("Đã lưu nháp hồ sơ.");
});

test("UT-S96 lưu nháp gửi phiên bản đang xem; nháp cũ vẫn hiện biểu mẫu của phiên bản đã khai", async ({ page }) => {
  await page.route("**/api/thu-tuc/TAM_TRU", (r) =>
    r.fulfill({ json: { ...THU_TUC, choLuuNhap: true, phienBanBieuMau: 3 } }),
  );
  const daGoi = await moTrang(page);
  // moTrang đăng ký sau nên ghi đè: đặt lại thủ tục có phiên bản rồi tải lại trang.
  await page.route("**/api/thu-tuc/TAM_TRU", (r) =>
    r.fulfill({ json: { ...THU_TUC, choLuuNhap: true, phienBanBieuMau: 3 } }),
  );
  await page.reload();
  await expect(page.getByTestId("formio-form")).toHaveAttribute("data-ready", "true");
  await oHoTen(page).fill("An");
  await nut(page, "Lưu nháp").click();
  await expect.poll(() => daGoi).toHaveLength(1);
  expect(JSON.parse(daGoi[0].slice("POST /api/ho-so ".length)).phienBanBieuMau).toBe(3);

  // Thủ tục đã sang phiên bản 4 (thêm trường), nháp vẫn khai theo phiên bản 3.
  const phienBan4 = {
    ...THU_TUC,
    choLuuNhap: true,
    phienBanBieuMau: 4,
    bieuMau: {
      display: "form",
      components: [{ type: "textfield", key: "truongMoi", label: "Trường mới", input: true }],
    },
  };
  const nhap = hoSo({ phienBanBieuMau: 3, duLieuToKhai: { hoTen: "Đã lưu" } });
  await page.route("**/api/thu-tuc/TAM_TRU", (r) => r.fulfill({ json: phienBan4 }));
  await page.route(/\/api\/ho-so(\?|\/h1$)/, (r) =>
    r.fulfill({
      json: r.request().url().includes("?")
        ? { danhSach: [nhap], trang: 0, kichThuoc: 1, tongSo: 1, tongSoTrang: 1 }
        : nhap,
    }),
  );
  await page.reload();
  await expect(oHoTen(page)).toHaveValue("Đã lưu");
  await expect(page.locator('input[name="data[truongMoi]"]')).toHaveCount(0);
});

test("Máy chủ từ chối tờ khai thì kể tên từng ô sai", async ({ page }) => {
  const loi = {
    code: "MSG-E006",
    message: "Dữ liệu không hợp lệ.",
    fields: { "duLieuToKhai.tamVangDenNgay": "Tạm vắng đến ngày không được trước ngày bắt đầu." },
  };
  await moTrang(page, { nop: (r) => r.fulfill({ status: 400, json: loi }) });
  await oHoTen(page).fill("An");
  await nut(page, "Nộp hồ sơ").click();
  await expect(page.getByTestId("form-error")).toHaveText(
    `${loi.message} ${loi.fields["duLieuToKhai.tamVangDenNgay"]}`,
  );
});

test("Tệp của giấy tờ đã bỏ khỏi danh mục vẫn xem và xóa được, không cho tải thêm", async ({ page }) => {
  const tep = {
    id: "t9",
    maGiayTo: "CHO_O_SO_HUU",
    tenTep: "so-do.pdf",
    loaiTep: "application/pdf",
    dungLuong: 2048,
    ngayTai: "",
  };
  const daGoi = await moTrang(page, { nhap: hoSo({ tepDinhKem: [tep] }) });
  const dong = page.getByTestId("doc-row-CHO_O_SO_HUU");
  await expect(dong).toContainText("không còn trong danh mục");
  await expect(dong.getByRole("button", { name: "so-do.pdf", exact: true })).toBeVisible();
  await expect(page.getByTestId("file-input-CHO_O_SO_HUU")).toHaveCount(0);
  await expect(page.getByTestId("file-input-CT01")).toHaveCount(1);
  await dong.getByRole("button", { name: "Xóa so-do.pdf" }).click();
  await expect(dong).toHaveCount(0);
  expect(daGoi.some((goi) => goi.startsWith("DELETE /api/ho-so/h1/tep/t9"))).toBe(true);
});

test("Ô Tỉnh, Xã của biểu mẫu lấy danh mục qua /tinh-thanh của trang, lỗi thì vẫn mở được tờ khai", async ({
  page,
}) => {
  const oChon = (key: string, url: string, them: object = {}) => ({
    type: "select",
    key,
    label: key,
    input: true,
    widget: "html5",
    dataSrc: "url",
    data: { url, headers: [] },
    valueProperty: "code",
    template: "<span>{{ item.name }}</span>",
    disableLimit: true,
    authenticate: false,
    ...them,
  });
  const components = [
    oChon("tinh", "/tinh-thanh"),
    oChon("xa", "/tinh-thanh/{{ data.tinh }}", { selectValues: "wards", refreshOn: "tinh", clearOnRefresh: true }),
  ];
  const noiKhac: string[] = [];
  page.on("request", (r) => {
    if (r.url().includes("form.io")) noiKhac.push(r.url());
  });
  await page.route(/\/tinh-thanh(\/\d*)?$/, (r) =>
    r.request().url().endsWith("/1")
      ? r.fulfill({ json: { wards: [{ code: 4, name: "Phường Ba Đình" }] } })
      : r.request().url().endsWith("/tinh-thanh")
        ? r.fulfill({ json: [{ code: 1, name: "Thành phố Hà Nội" }] })
        : r.fulfill({ status: 502, json: {} }),
  );
  await moTrang(page, { bieuMau: { display: "form", components } });
  await page.locator('select[name="data[tinh]"]').selectOption({ label: "Thành phố Hà Nội" });
  await page.locator('select[name="data[xa]"]').selectOption({ label: "Phường Ba Đình" });
  // Chữ không bị cắt: ô không thấp hơn chiều cao tự nhiên của nó.
  const duCao = (e: HTMLElement | SVGElement) => {
    const cao = e.clientHeight;
    e.style.height = "auto";
    return cao >= e.clientHeight;
  };
  expect(await page.locator('select[name="data[xa]"]').evaluate(duCao)).toBe(true);
  expect(noiKhac).toEqual([]);
});

const moTrangMotLan = (page: Page, nop?: (r: Route) => Promise<void>) => moTrang(page, { choLuuNhap: false, nop });
const DA_NOP = hoSo({ maHoSo: "HS-20261223-000001", trangThai: "SUBMITTED", hanGiaiQuyet: "2026-12-28" });

test("UT-287 cư trú: chọn tệp không gọi API, nộp một request gồm tờ khai và tệp", async ({ page }) => {
  const daGoi = await moTrangMotLan(page, (r) => r.fulfill({ json: DA_NOP }));
  await expect(nut(page, "Lưu nháp")).toHaveCount(0);
  await chonTep(page, "CT01", "anh.png", "image/png");
  await page.getByRole("button", { name: "Phóng to ảnh anh.png" }).click();
  await page.getByRole("button", { name: "Đóng" }).click();
  await chonTep(page, "CT01", "bo.png", "image/png");
  await page.getByRole("button", { name: "Xóa bo.png" }).click();
  await expect(page.getByTestId("doc-row-CT01")).not.toContainText("bo.png");
  expect(daGoi).toEqual([]);

  await oHoTen(page).fill("An");
  await nut(page, "Nộp hồ sơ").click();
  await expect(page.getByTestId("submit-success")).toContainText("Mã hồ sơ: HS-20261223-000001.");
  expect(daGoi).toHaveLength(1);
  expect(daGoi[0]).toMatch(/^POST \/api\/ho-so\/[0-9a-f-]{36}\/nop /);
  expect(daGoi[0]).toContain('"maThuTuc":"TAM_TRU"');
  expect(daGoi[0]).toContain('name="CT01"; filename="anh.png"');
  expect(daGoi[0]).not.toContain("bo.png");
});

test("UT-289 tệp sai đuôi, quá dung lượng, tổng quá 25 MB: báo dưới dòng, không thêm", async ({ page }) => {
  const daGoi = await moTrangMotLan(page);
  const chon = (maGiayTo: string, name: string, soByte: number) =>
    page
      .getByTestId(`file-input-${maGiayTo}`)
      .setInputFiles({ name, mimeType: "application/pdf", buffer: Buffer.alloc(soByte) });
  const loi = page.getByTestId("doc-error-CT01");

  await chon("CT01", "sai.docx", 10);
  await expect(loi).toHaveText("Chỉ chấp nhận tệp PDF, JPG, JPEG, PNG.");
  await chon("CHO_O_HOP_PHAP", "to.pdf", 500 * 1024 + 1);
  await expect(page.getByTestId("doc-error-CHO_O_HOP_PHAP")).toHaveText("Tệp không được vượt quá 500 KB.");
  await chon("CT01", "a.pdf", 9 * 1024 * 1024);
  await expect(loi).toHaveCount(0);
  await chon("CT01", "b.pdf", 9 * 1024 * 1024);
  await chon("CT01", "c.pdf", 9 * 1024 * 1024);
  await expect(loi).toHaveText("Tổng dung lượng tệp mỗi lần gửi không được vượt quá 25 MB.");
  await expect(page.getByTestId("doc-row-CT01")).not.toContainText("c.pdf");
  expect(daGoi).toEqual([]);
});

test("UT-290 cư trú: máy chủ từ chối thì giữ tờ khai và tệp; nộp lại dùng đúng ID cũ", async ({ page }) => {
  let lan = 0;
  const daGoi = await moTrangMotLan(page, (r) =>
    lan++ === 0 ? r.fulfill({ status: 400, json: LOI_THIEU_GIAY }) : r.fulfill({ json: DA_NOP }),
  );
  await chonTep(page, "CT01", "anh.png", "image/png");
  await oHoTen(page).fill("An");
  await nut(page, "Nộp hồ sơ").click();
  await expect(page.getByTestId("form-error")).toHaveText(LOI_THIEU_GIAY.message);
  await expect(page.getByTestId("doc-error-CHO_O_HOP_PHAP")).toHaveText(LOI_THIEU_GIAY.fields.CHO_O_HOP_PHAP);
  await expect(oHoTen(page)).toHaveValue("An");
  await expect(page.getByTestId("doc-row-CT01")).toContainText("anh.png");

  await nut(page, "Nộp hồ sơ").click();
  await expect(page.getByTestId("submit-success")).toBeVisible();
  expect(daGoi.map((d) => d.split(" ")[1])).toEqual([daGoi[0].split(" ")[1], daGoi[0].split(" ")[1]]);
});

test("Cư trú: đã chọn tệp mà rời trang thì hỏi lại", async ({ page }) => {
  await moTrangMotLan(page);
  const daHoi: string[] = [];
  page.on("dialog", (d) => {
    daHoi.push(d.type());
    return d.dismiss();
  });
  await chonTep(page, "CT01", "anh.png", "image/png");
  await page.getByRole("link", { name: "← Đăng ký tạm trú" }).click();
  await expect.poll(() => daHoi).toEqual(["confirm"]);
});
