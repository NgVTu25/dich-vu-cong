/* Test danh sách và chi tiết hồ sơ của cán bộ (SCR-OFF-001, SCR-OFF-002), giả lập API; biểu mẫu Form.io là thật. */
import { readFile } from "node:fs/promises";
import { expect, test, type Page } from "@playwright/test";

const USER = {
  id: "1",
  tenDangNhap: "canbo1",
  hoTen: "Lê Văn Cường",
  vaiTro: "OFFICER",
  donVi: "Công an phường Ba Đình",
};
const HO_SO = {
  id: "h1",
  maHoSo: "HS-20261223-000001",
  maThuTuc: "TAM_TRU",
  tenThuTuc: "Đăng ký tạm trú",
  hoTenNguoiNop: "Nguyễn Văn An",
  soCccdNguoiNop: "001090000001",
  ngayNop: "2026-12-23T01:00:00Z",
  hanGiaiQuyet: "2099-12-28",
  trangThai: "SUBMITTED",
  tenCanBoXuLy: null,
};
const PNG = Buffer.from(
  "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==",
  "base64",
);
const tep = (id: string, tenTep: string, loaiTep: string) => ({
  id,
  maGiayTo: "CT01",
  tenTep,
  loaiTep,
  dungLuong: 2048,
  ngayTai: "",
});
const CHI_TIET = {
  ...HO_SO,
  ghiChuCanBo: null,
  duLieuToKhai: { hoTen: "Nguyễn Văn An" },
  bieuMau: { display: "form", components: [{ type: "textfield", key: "hoTen", label: "Họ tên", input: true }] },
  giayToYeuCau: [
    { maGiayTo: "CT01", tenGiayTo: "Tờ khai CT01", batBuoc: true },
    { maGiayTo: "Y_KIEN", tenGiayTo: "Ý kiến", batBuoc: false },
  ],
  tepDinhKem: [tep("t1", "Tờ khai CT01.pdf", "application/pdf"), tep("t2", "anh.png", "image/png")],
  lichSu: [
    {
      thaoTac: "CREATE",
      trangThaiTruoc: null,
      trangThaiSau: "DRAFT",
      tenNguoiThucHien: "Nguyễn Văn An",
      ghiChu: null,
      ngayTao: "2026-12-23T00:30:00Z",
    },
    {
      thaoTac: "SUBMIT",
      trangThaiTruoc: "DRAFT",
      trangThaiSau: "SUBMITTED",
      tenNguoiThucHien: "Nguyễn Văn An",
      ghiChu: null,
      ngayTao: "2026-12-23T01:00:00Z",
    },
  ],
};
const muc = (
  khoa: string,
  nhan: string,
  giaTriKhai: string,
  giaTriDanCu: string | null,
  ketQua: string,
  doiTuong = "NGUOI_DE_NGHI",
) => ({ doiTuong, khoa, nhan, kieu: "TEXT", giaTriKhai, giaTriDanCu, ketQua });
const DOI_CHIEU = {
  idHoSo: "h1",
  thoiDiemDoiChieu: "2026-12-24T02:00:00Z",
  coAnhXa: true,
  tongHop: { khop: 1, lech: 1, rong: 0, khongCoDuLieu: 0 },
  danhSachDoiTuong: [{ maDoiTuong: "NGUOI_DE_NGHI", nhan: "Người đề nghị", soCccd: "001090000001", coDuLieu: true }],
  mucDoiChieu: [
    muc("hoTen", "Họ và tên", "Nguyễn Văn An", "Nguyễn Văn An", "MATCH"),
    muc("sdtLienHe", "SĐT liên hệ", "0900000000", "0912345601", "MISMATCH"),
  ],
  khopThongTinCoBan: false,
  truongLech: ["Số điện thoại"],
};
const trangKetQua = (danhSach: object[], tongSoTrang = 1) => ({
  danhSach,
  trang: 0,
  kichThuoc: 20,
  tongSo: danhSach.length,
  tongSoTrang,
});
const dong = (page: Page) => page.getByTestId("application-row");

async function dangNhap(page: Page) {
  await page.addInitScript(() => localStorage.setItem("tthc.officer.token", "token-e2e"));
  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: USER }));
  // Mặc định thủ tục không có ánh xạ; test đối chiếu khai route riêng đè lên.
  await page.route("**/api/ho-so/*/doi-chieu", (r) =>
    r.fulfill({ json: { ...DOI_CHIEU, coAnhXa: false, khopThongTinCoBan: true, truongLech: [] } }),
  );
}

test("UT-S25 chưa đăng nhập thì chuyển về trang đăng nhập", async ({ page }) => {
  for (const duongDan of ["/ho-so", "/ho-so/h1"]) {
    await page.goto(duongDan);
    await expect(page).toHaveURL("/dang-nhap");
  }
});

test("UT-S24, UT-S26 từ danh sách mở chi tiết: tờ khai chỉ đọc, tệp, lịch sử", async ({ page }) => {
  await dangNhap(page);
  await page.route("**/api/ho-so?*", (r) => r.fulfill({ json: trangKetQua([HO_SO]) }));
  await page.route("**/api/ho-so/h1", (r) => r.fulfill({ json: CHI_TIET }));
  await page.route("**/api/ho-so/h1/tep/*", (r) => r.fulfill({ body: PNG, contentType: "image/png" }));
  await page.goto("/");
  await page.getByRole("link", { name: "Hồ sơ", exact: true }).click();
  for (const chu of ["Nguyễn Văn An", "001090000001", "23/12/2026 08:00", "28/12/2099", "Đã nộp", "Chưa tiếp nhận"]) {
    await expect(dong(page)).toContainText(chu);
  }
  await page.getByRole("link", { name: HO_SO.maHoSo }).click();
  await expect(page.getByTestId("application-info")).toContainText("Nguyễn Văn An – CCCD 001090000001");
  await expect(page.getByTestId("formio-form")).toHaveAttribute("data-ready", "true");
  const oHoTen = page.locator('input[name="data[hoTen]"]');
  await expect(oHoTen).toHaveValue("Nguyễn Văn An");
  await expect(oHoTen).toBeDisabled();
  await expect(page.getByTestId("document-list").getByRole("listitem").nth(1)).toContainText("Không có tệp");
  await expect(page.getByTestId("application-history").getByRole("row")).toContainText([
    "Thao tác",
    "Tạo hồ sơ",
    "Nộp hồ sơ",
  ]);
  await page.getByRole("button", { name: "Phóng to ảnh anh.png" }).click();
  await expect(page.getByRole("dialog")).toBeVisible();
  await page.keyboard.press("Escape");

  const [taiVe] = await Promise.all([
    page.waitForEvent("download"),
    page.getByRole("button", { name: "Tờ khai CT01.pdf" }).click(),
  ]);
  expect(taiVe.suggestedFilename()).toBe("Tờ khai CT01.pdf");
  expect(await readFile(await taiVe.path())).toEqual(PNG);
});

test("Lọc trạng thái về trang đầu; chỉ hồ sơ chưa kết thúc mới báo quá hạn", async ({ page }) => {
  await dangNhap(page);
  const daGoi: string[] = [];
  await page.route("**/api/ho-so?*", (r) => {
    const { searchParams } = new URL(r.request().url());
    daGoi.push(`${searchParams.get("trangThai")}:${searchParams.get("trang")}`);
    if (searchParams.get("trangThai") === "REJECTED") return r.fulfill({ json: trangKetQua([]) });
    const hanGiaiQuyet = "2020-01-01";
    return r.fulfill({
      json: trangKetQua(
        [
          { ...HO_SO, hanGiaiQuyet },
          { ...HO_SO, id: "h2", hanGiaiQuyet, trangThai: "APPROVED", tenCanBoXuLy: "Lê Văn Cường" },
        ],
        2,
      ),
    });
  });
  await page.goto("/ho-so");
  await expect(dong(page).nth(0)).toContainText("quá hạn");
  await expect(dong(page).nth(1)).not.toContainText("quá hạn");
  await expect(dong(page).nth(1)).toContainText("Lê Văn Cường");
  await page.getByRole("button", { name: "Sau" }).click();
  await expect(page.getByText("Trang 2 / 2")).toBeVisible();
  await page.getByTestId("status-filter").selectOption("REJECTED");
  await expect(page.getByText("Không có hồ sơ.")).toBeVisible();
  expect(daGoi).toEqual(["SUBMITTED:0", "SUBMITTED:1", "REJECTED:0"]);
});

test("Lọc thủ tục và từ khóa gửi cùng trạng thái, về trang đầu", async ({ page }) => {
  await dangNhap(page);
  const daGoi: object[] = [];
  await page.route("**/api/ho-so?*", (r) => {
    daGoi.push(Object.fromEntries(new URL(r.request().url()).searchParams));
    return r.fulfill({ json: trangKetQua([HO_SO], 2) });
  });
  await page.goto("/ho-so");
  await page.getByRole("button", { name: "Sau" }).click();
  await expect(page.getByText("Trang 2 / 2")).toBeVisible();
  await page.getByLabel("Thủ tục").selectOption("Khai báo tạm vắng");
  await expect(page.getByText("Trang 1 / 2")).toBeVisible();
  await page.getByLabel("Tìm hồ sơ").fill("Nguyễn & An");
  await page.getByRole("button", { name: "Tìm" }).click();
  await expect
    .poll(() => daGoi.slice(2))
    .toEqual([
      { trangThai: "SUBMITTED", maThuTuc: "TAM_VANG", tuKhoa: "", trang: "0" },
      { trangThai: "SUBMITTED", maThuTuc: "TAM_VANG", tuKhoa: "Nguyễn & An", trang: "0" },
    ]);
});

test("Lỗi API và mất mạng hiện thông báo; UT-S28 hồ sơ không tồn tại có liên kết quay lại", async ({ page }) => {
  await dangNhap(page);
  await page.route("**/api/ho-so?*", (r) => r.abort());
  await page.route("**/api/ho-so/abc", (r) =>
    r.fulfill({ status: 404, json: { code: "MSG-E010", message: "Không tìm thấy hồ sơ." } }),
  );
  await page.goto("/ho-so/abc");
  await expect(page.getByTestId("form-error")).toHaveText("Không tìm thấy hồ sơ.");
  await page.getByRole("link", { name: "← Danh sách hồ sơ" }).click();
  await expect(page.getByTestId("form-error").filter({ visible: true })).toHaveText(
    "Hệ thống đang bận, vui lòng thử lại sau.",
  );
});

test("Tải tệp lỗi thì báo lỗi và cuộn tới thông báo, vẫn giữ nội dung hồ sơ", async ({ page }) => {
  await page.setViewportSize({ width: 1280, height: 300 });
  await dangNhap(page);
  await page.route("**/api/ho-so/h1", (r) => r.fulfill({ json: CHI_TIET }));
  await page.route("**/api/ho-so/h1/tep/*", (r) =>
    r.fulfill({ status: 503, json: { message: "Hệ thống đang bận, vui lòng thử lại sau." } }),
  );
  await page.goto("/ho-so/h1");
  await expect(page.getByText("Không tải được ảnh xem trước")).toBeVisible();
  await page.getByRole("button", { name: "Tờ khai CT01.pdf" }).click();
  await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
  await expect(page.getByTestId("form-error")).toBeInViewport();
  await expect(page.getByTestId("application-info")).toBeVisible();
});

test("UT-S79 tệp thuộc giấy tờ không còn trong danh mục vẫn hiện để cán bộ xem", async ({ page }) => {
  await dangNhap(page);
  const tepCu = { ...tep("t3", "anh-3x4-cu.pdf", "application/pdf"), maGiayTo: "ANH_3X4" };
  await page.route("**/api/ho-so/h1", (r) => r.fulfill({ json: { ...CHI_TIET, tepDinhKem: [tepCu] } }));
  await page.goto("/ho-so/h1");
  const dongCu = page.getByTestId("document-list").getByRole("listitem").filter({ hasText: "ANH_3X4" });
  await expect(dongCu).toContainText("không còn trong danh mục");
  await expect(dongCu.getByRole("button", { name: "anh-3x4-cu.pdf" })).toBeVisible();
});

test("UT-S80 lỗi tải tệp đến sau khi đã rời trang thì không hiện lại ở lần mở sau", async ({ page }) => {
  await dangNhap(page);
  let traLoi = () => {};
  const choTraLoi = new Promise<void>((xong) => (traLoi = xong));
  await page.route("**/api/ho-so?*", (r) => r.fulfill({ json: trangKetQua([HO_SO]) }));
  await page.route("**/api/ho-so/h1", (r) =>
    r.fulfill({ json: { ...CHI_TIET, tepDinhKem: [CHI_TIET.tepDinhKem[0]] } }),
  );
  await page.route("**/api/ho-so/h1/tep/*", async (r) => {
    await choTraLoi;
    await r.fulfill({ status: 503, json: { message: "Hệ thống đang bận, vui lòng thử lại sau." } });
  });
  await page.goto("/ho-so");
  await page.getByRole("link", { name: HO_SO.maHoSo }).click();
  await page.getByRole("button", { name: "Tờ khai CT01.pdf" }).click();
  await page.getByRole("link", { name: "← Danh sách hồ sơ" }).click();
  await expect(dong(page)).toBeVisible();
  const daNhanLoi = page.waitForResponse("**/tep/*");
  traLoi();
  await (await daNhanLoi).finished();
  await page.getByRole("link", { name: HO_SO.maHoSo }).click();
  await expect(page.getByTestId("application-info").filter({ visible: true })).toBeVisible();
  await expect(page.getByTestId("form-error").filter({ visible: true })).toHaveCount(0);
});

const DA_TIEP_NHAN = {
  ...CHI_TIET,
  trangThai: "IN_REVIEW",
  tenCanBoXuLy: USER.hoTen,
  lichSu: [
    ...CHI_TIET.lichSu,
    {
      thaoTac: "RECEIVE",
      trangThaiTruoc: "SUBMITTED",
      trangThaiSau: "IN_REVIEW",
      tenNguoiThucHien: USER.hoTen,
      ghiChu: null,
      ngayTao: "2026-12-24T01:00:00Z",
    },
  ],
};
const LOI_TRANG_THAI = { code: "MSG-E011", message: "Hồ sơ không ở trạng thái cho phép thao tác này." };

test("UT-S35 tiếp nhận ở trang chi tiết: hỏi xác nhận, hiện MSG-I008 và trạng thái mới", async ({ page }) => {
  await dangNhap(page);
  let soLanGoi = 0;
  await page.route("**/api/ho-so/h1/tep/*", (r) => r.fulfill({ body: PNG, contentType: "image/png" }));
  await page.route("**/api/ho-so/h1", (r) => r.fulfill({ json: CHI_TIET }));
  await page.route("**/api/ho-so/h1/tiep-nhan", (r) => {
    soLanGoi++;
    expect(r.request().method()).toBe("POST");
    return r.fulfill({ json: DA_TIEP_NHAN });
  });
  await page.goto("/ho-so/h1");
  const nutTiepNhan = page.getByRole("button", { name: "Tiếp nhận xử lý" });
  page.once("dialog", (d) => d.dismiss());
  await nutTiepNhan.click();
  expect(soLanGoi).toBe(0);

  page.once("dialog", (d) => d.accept());
  await nutTiepNhan.click();
  await expect(page.getByTestId("form-notice")).toHaveText("Đã tiếp nhận xử lý hồ sơ.");
  await expect(page.getByTestId("application-info")).toContainText("Đang xử lý");
  await expect(page.getByTestId("application-info")).toContainText("Cán bộ phụ tráchLê Văn Cường");
  await expect(page.getByTestId("application-history")).toContainText("Tiếp nhận xử lý");
  await expect(nutTiepNhan).toHaveCount(0);
  expect(soLanGoi).toBe(1);
});

test("UT-S76 cán bộ khác đã tiếp nhận trước (409): báo MSG-E011 và tải lại hồ sơ", async ({ page }) => {
  await dangNhap(page);
  let daCoNguoiNhan = false;
  await page.route("**/api/ho-so/h1/tep/*", (r) => r.fulfill({ body: PNG, contentType: "image/png" }));
  await page.route("**/api/ho-so/h1", (r) =>
    r.fulfill({ json: daCoNguoiNhan ? { ...DA_TIEP_NHAN, tenCanBoXuLy: "Trần Thị Mai" } : CHI_TIET }),
  );
  await page.route("**/api/ho-so/h1/tiep-nhan", (r) => {
    daCoNguoiNhan = true;
    return r.fulfill({ status: 409, json: LOI_TRANG_THAI });
  });
  await page.goto("/ho-so/h1");
  page.once("dialog", (d) => d.accept());
  await page.getByRole("button", { name: "Tiếp nhận xử lý" }).click();
  await expect(page.getByTestId("form-error")).toHaveText(LOI_TRANG_THAI.message);
  await expect(page.getByTestId("application-info")).toContainText("Trần Thị Mai");
  await expect(page.getByRole("button", { name: "Tiếp nhận xử lý" })).toHaveCount(0);
});

test("UT-S39 tiếp nhận ngay trên danh sách rồi tải lại bảng; 409 thì báo lỗi và tải lại", async ({ page }) => {
  await dangNhap(page);
  const daNhan = { ...HO_SO, trangThai: "IN_REVIEW", tenCanBoXuLy: USER.hoTen };
  const daDuyet = { ...daNhan, id: "h3", trangThai: "APPROVED" };
  let danhSach: object[] = [HO_SO, { ...HO_SO, id: "h2" }, daDuyet];
  await page.route("**/api/ho-so?*", (r) => r.fulfill({ json: trangKetQua(danhSach) }));
  await page.route("**/api/ho-so/h1/tiep-nhan", (r) => {
    danhSach = [daNhan, { ...HO_SO, id: "h2" }, daDuyet];
    return r.fulfill({ json: DA_TIEP_NHAN });
  });
  await page.route("**/api/ho-so/h2/tiep-nhan", (r) => {
    danhSach = [daNhan, { ...daNhan, id: "h2", tenCanBoXuLy: "Trần Thị Mai" }, daDuyet];
    return r.fulfill({ status: 409, json: LOI_TRANG_THAI });
  });
  await page.goto("/ho-so");
  await page.getByTestId("status-filter").selectOption("ALL");
  await expect(dong(page).nth(0)).toContainText("Chưa tiếp nhận");
  await expect(dong(page).nth(2).getByRole("button")).toHaveCount(0);
  await expect(dong(page).nth(2).getByRole("link", { name: "Xem" })).toHaveAttribute("href", "/ho-so/h3");

  page.on("dialog", (d) => d.accept());
  await dong(page).nth(0).getByRole("button", { name: "Tiếp nhận" }).click();
  await expect(page.getByTestId("form-notice")).toHaveText("Đã tiếp nhận xử lý hồ sơ.");
  for (const chu of ["Đang xử lý", "Đã tiếp nhận", "Lê Văn Cường"]) await expect(dong(page).nth(0)).toContainText(chu);
  await expect(dong(page).nth(0).getByRole("link", { name: "Xử lý" })).toHaveAttribute("href", "/ho-so/h1");

  await dong(page).nth(1).getByRole("button", { name: "Tiếp nhận" }).click();
  await expect(page.getByTestId("form-error")).toHaveText(LOI_TRANG_THAI.message);
  await expect(page.getByTestId("form-notice")).toHaveCount(0);
  await expect(dong(page).nth(1)).toContainText("Trần Thị Mai");
});

test("UT-S77 tiếp nhận hồ sơ cuối cùng của trang cuối thì lùi về trang còn dữ liệu", async ({ page }) => {
  await dangNhap(page);
  let daNhan = false;
  await page.route("**/api/ho-so?*", (r) => {
    const trang = new URL(r.request().url()).searchParams.get("trang");
    if (trang === "1") return r.fulfill({ json: daNhan ? trangKetQua([]) : trangKetQua([{ ...HO_SO, id: "h9" }], 2) });
    return r.fulfill({ json: trangKetQua([HO_SO], daNhan ? 1 : 2) });
  });
  await page.route("**/api/ho-so/h9/tiep-nhan", (r) => {
    daNhan = true;
    return r.fulfill({ json: DA_TIEP_NHAN });
  });
  await page.goto("/ho-so");
  await page.getByRole("button", { name: "Sau" }).click();
  await expect(page.getByText("Trang 2 / 2")).toBeVisible();
  page.once("dialog", (d) => d.accept());
  await dong(page).getByRole("button", { name: "Tiếp nhận" }).click();
  await expect(dong(page).getByRole("link", { name: HO_SO.maHoSo })).toHaveAttribute("href", "/ho-so/h1");
  await expect(page.getByTestId("form-notice")).toHaveText("Đã tiếp nhận xử lý hồ sơ.");
});

async function moHoSoDangXuLy(
  page: Page,
  traLoi: (body: { quyetDinh: string; ghiChu: string }) => { status?: number; json: object },
) {
  await dangNhap(page);
  const daGui: object[] = [];
  let hoSo: object = DA_TIEP_NHAN;
  await page.route("**/api/ho-so/h1/tep/*", (r) => r.fulfill({ body: PNG, contentType: "image/png" }));
  await page.route("**/api/ho-so/h1", (r) => r.fulfill({ json: hoSo }));
  await page.route("**/api/ho-so/h1/quyet-dinh", (r) => {
    const body = r.request().postDataJSON();
    daGui.push(body);
    return r.fulfill(traLoi(body));
  });
  await page.goto("/ho-so/h1");
  return { daGui, doiHoSo: (moi: object) => (hoSo = moi) };
}
const sauQuyetDinh = (trangThai: string, thaoTac: string, ghiChu: string | null) => ({
  ...DA_TIEP_NHAN,
  trangThai,
  ghiChuCanBo: ghiChu,
  lichSu: [
    ...DA_TIEP_NHAN.lichSu,
    {
      thaoTac,
      trangThaiTruoc: "IN_REVIEW",
      trangThaiSau: trangThai,
      tenNguoiThucHien: USER.hoTen,
      ghiChu,
      ngayTao: "2026-12-25T01:00:00Z",
    },
  ],
});
const nut = (page: Page, name: string) => page.getByTestId("decision-form").getByRole("button", { name, exact: true });

test("UT-S36 phê duyệt: hủy thì không gọi API; đồng ý thì hiện MSG-I009 và ẩn khối quyết định", async ({ page }) => {
  const { daGui } = await moHoSoDangXuLy(page, () => ({ json: sauQuyetDinh("APPROVED", "APPROVE", null) }));
  page.once("dialog", (d) => d.dismiss());
  await nut(page, "Phê duyệt").click();
  await expect(nut(page, "Phê duyệt")).toBeEnabled();
  expect(daGui).toEqual([]);

  page.once("dialog", (d) => d.accept());
  await nut(page, "Phê duyệt").click();
  await expect(page.getByTestId("form-notice")).toHaveText("Đã phê duyệt hồ sơ.");
  await expect(page.getByTestId("application-info")).toContainText("Đã duyệt");
  await expect(page.getByTestId("decision-form")).toHaveCount(0);
  await expect(page.getByTestId("application-history")).toContainText("Phê duyệt");
  expect(daGui).toEqual([{ quyetDinh: "APPROVE", ghiChu: "" }]);
});

for (const [ten, quyetDinh, trangThai, nhanTrangThai, batBuoc, thongBao] of [
  ["Từ chối", "REJECT", "REJECTED", "Từ chối", "Lý do từ chối", "Đã từ chối hồ sơ."],
  [
    "Yêu cầu bổ sung",
    "REQUEST_SUPPLEMENT",
    "NEED_SUPPLEMENT",
    "Cần bổ sung",
    "Nội dung yêu cầu bổ sung",
    "Đã gửi yêu cầu bổ sung hồ sơ.",
  ],
]) {
  test(`UT-S37 ${ten}: thiếu hoặc quá 1000 ký tự ghi chú thì không gọi API; đủ thì gửi`, async ({ page }) => {
    const { daGui } = await moHoSoDangXuLy(page, (b) => ({ json: sauQuyetDinh(trangThai, quyetDinh, b.ghiChu) }));
    const oGhiChu = page.locator('textarea[name="ghiChu"]');
    await oGhiChu.fill("   ");
    await nut(page, ten).click();
    await expect(page.getByTestId("note-error")).toHaveText(`Vui lòng nhập ${batBuoc}.`);
    await oGhiChu.fill("a".repeat(1001));
    await nut(page, ten).click();
    await expect(page.getByTestId("note-error")).toHaveText("Ghi chú / lý do không được vượt quá 1000 ký tự.");
    expect(daGui).toEqual([]);

    page.once("dialog", (d) => d.accept());
    await oGhiChu.fill(` ${"b".repeat(1000)} `);
    await nut(page, ten).click();
    await expect(page.getByTestId("form-notice")).toHaveText(thongBao);
    await expect(page.getByTestId("application-info")).toContainText(nhanTrangThai);
    expect(daGui).toEqual([{ quyetDinh, ghiChu: "b".repeat(1000) }]);
  });
}

test("UT-S81 phê duyệt bị từ chối vì lệch dữ liệu dân cư: báo MSG-E021, giữ ghi chú và khối quyết định", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1280, height: 300 });
  const message = "Không thể phê duyệt do thông tin cơ bản không khớp dữ liệu dân cư: Số điện thoại.";
  await moHoSoDangXuLy(page, () => ({ status: 400, json: { code: "MSG-E021", message } }));
  page.on("dialog", (d) => d.accept());
  await page.locator('textarea[name="ghiChu"]').fill("Số điện thoại lệch");
  await nut(page, "Phê duyệt").click();
  await expect(page.getByTestId("form-error")).toHaveText(message);
  await expect(page.getByTestId("form-error")).toBeInViewport();
  await expect(page.locator('textarea[name="ghiChu"]')).toHaveValue("Số điện thoại lệch");
  await expect(nut(page, "Yêu cầu bổ sung")).toBeEnabled();
});

test("UT-S82 cán bộ khác đã ra quyết định trước (409): báo MSG-E011 và tải lại hồ sơ", async ({ page }) => {
  const { doiHoSo } = await moHoSoDangXuLy(page, () => ({ status: 409, json: LOI_TRANG_THAI }));
  await expect(nut(page, "Phê duyệt")).toBeVisible();
  doiHoSo(sauQuyetDinh("REJECTED", "REJECT", "Thiếu giấy tờ"));
  page.once("dialog", (d) => d.accept());
  await nut(page, "Phê duyệt").click();
  await expect(page.getByTestId("form-error")).toHaveText(LOI_TRANG_THAI.message);
  await expect(page.getByTestId("application-info")).toContainText("Thiếu giấy tờ");
  await expect(page.getByTestId("decision-form")).toHaveCount(0);
});

test("UT-S101 tệp tải sau lần nộp đầu có nhãn Bổ sung; lịch sử hiện lần nộp bổ sung", async ({ page }) => {
  await dangNhap(page);
  const tepDinhKem = [
    { ...tep("t1", "cu.pdf", "application/pdf"), ngayTai: "2026-12-23T00:45:00Z" },
    { ...tep("t2", "moi.pdf", "application/pdf"), ngayTai: "2026-12-25T01:00:00Z" },
  ];
  const nopBoSung = {
    thaoTac: "RESUBMIT",
    trangThaiTruoc: "NEED_SUPPLEMENT",
    trangThaiSau: "SUBMITTED",
    tenNguoiThucHien: "Nguyễn Văn An",
    ghiChu: "Đã chụp lại",
    ngayTao: "2026-12-25T01:05:00Z",
  };
  await page.route("**/api/ho-so/h1", (r) =>
    r.fulfill({ json: { ...CHI_TIET, tepDinhKem, lichSu: [...CHI_TIET.lichSu, nopBoSung] } }),
  );
  await page.goto("/ho-so/h1");
  const nhan = page.getByTestId("document-list").getByText(/^Bổ sung /);
  await expect(nhan).toHaveCount(1);
  await expect(nhan).toHaveText("Bổ sung 25/12/2026 08:00");
  await expect(page.getByTestId("application-history")).toContainText("Nộp bổ sung");
  await expect(page.getByTestId("application-history")).toContainText("Đã chụp lại");
});

test("UT-S21, UT-S22, UT-S41 khối đối chiếu: dòng lệch, khóa phê duyệt, [Kiểm tra lại] lấy kết quả mới", async ({
  page,
}) => {
  await moHoSoDangXuLy(page, () => ({ status: 500, json: {} }));
  let ketQua: object = DOI_CHIEU;
  await page.route("**/api/ho-so/h1/doi-chieu", (r) => r.fulfill({ json: ketQua }));
  await page.reload();
  const khoi = page.getByTestId("verification");
  await expect(khoi).toContainText("Đối chiếu lúc");
  await expect(khoi.getByTestId("verification-summary")).toContainText("Khớp 1 · Lệch 1");
  await expect(khoi.getByRole("heading", { name: "Người đề nghị – 001090000001" })).toBeVisible();
  await expect(khoi.locator('[data-result="MISMATCH"]')).toContainText(["SĐT liên hệ"]);
  await expect(page.getByTestId("decision-form").getByRole("alert")).toContainText("Số điện thoại");
  await expect(nut(page, "Phê duyệt")).toBeDisabled();
  await expect(nut(page, "Yêu cầu bổ sung")).toBeEnabled();
  await expect(nut(page, "Từ chối")).toBeEnabled();
  await page.screenshot({ path: "test-results/officer-doi-chieu-lech.png", fullPage: true });

  ketQua = {
    ...DOI_CHIEU,
    tongHop: { khop: 2, lech: 0, rong: 0, khongCoDuLieu: 0 },
    mucDoiChieu: [DOI_CHIEU.mucDoiChieu[0]],
    khopThongTinCoBan: true,
    truongLech: [],
  };
  await khoi.getByRole("button", { name: "Kiểm tra lại" }).click();
  await expect(khoi.getByTestId("verification-summary")).toContainText("Khớp 2 · Lệch 0");
  await expect(khoi.locator('[data-result="MISMATCH"]')).toHaveCount(0);
  await expect(nut(page, "Phê duyệt")).toBeEnabled();
});

test("Đối tượng không có dữ liệu dân cư hiện MSG-I004; UT-S23 không có ánh xạ thì ẩn khối", async ({ page }) => {
  await dangNhap(page);
  await page.route("**/api/ho-so/h1/tep/*", (r) => r.fulfill({ body: PNG, contentType: "image/png" }));
  await page.route("**/api/ho-so/h1", (r) => r.fulfill({ json: CHI_TIET }));
  await page.goto("/ho-so/h1");
  await expect(page.getByTestId("application-history")).toBeVisible();
  await expect(page.getByTestId("verification")).toHaveCount(0);

  await page.route("**/api/ho-so/h1/doi-chieu", (r) =>
    r.fulfill({
      json: {
        ...DOI_CHIEU,
        danhSachDoiTuong: [{ ...DOI_CHIEU.danhSachDoiTuong[0], coDuLieu: false }],
        mucDoiChieu: [muc("hoTen", "Họ và tên", "Ai Đó", null, "NOT_FOUND")],
      },
    }),
  );
  await page.reload();
  await expect(page.getByTestId("verification")).toContainText("Không có dữ liệu dân cư của Người đề nghị.");
});

test("API đối chiếu lỗi chỉ báo trong khối, hồ sơ vẫn xem được và thử lại được", async ({ page }) => {
  await dangNhap(page);
  await page.route("**/api/ho-so/h1/tep/*", (r) => r.fulfill({ body: PNG, contentType: "image/png" }));
  await page.route("**/api/ho-so/h1", (r) => r.fulfill({ json: CHI_TIET }));
  let loi = true;
  await page.route("**/api/ho-so/h1/doi-chieu", (r) =>
    r.fulfill(
      loi ? { status: 503, json: { message: "Hệ thống đang bận, vui lòng thử lại sau." } } : { json: DOI_CHIEU },
    ),
  );
  await page.goto("/ho-so/h1");
  const khoi = page.getByTestId("verification");
  await expect(khoi.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
  await expect(page.getByTestId("application-info")).toBeVisible();
  loi = false;
  await khoi.getByRole("button", { name: "Kiểm tra lại" }).click();
  await expect(khoi.getByTestId("verification-table")).toBeVisible();
  await expect(khoi.getByTestId("form-error")).toHaveCount(0);
});

test("Quản trị không thấy menu và không mở được hồ sơ, tài khoản người dân", async ({ page }) => {
  const daGoi: string[] = [];
  page.on("request", (r) => {
    if (/\/api\/(ho-so|tai-khoan-cong-dan)/.test(r.url())) daGoi.push(r.url());
  });
  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: { ...USER, vaiTro: "ADMIN" } }));
  for (const duongDan of ["/ho-so", "/ho-so/h1", "/tai-khoan", "/tai-khoan/u1"]) {
    await page.goto(duongDan);
    await expect(page.getByTestId("form-error")).toHaveText("Bạn không có quyền sử dụng chức năng này.");
  }
  await expect(page.getByRole("link", { name: "Thống kê" })).toBeVisible();
  await expect(page.getByRole("link", { name: "Hồ sơ", exact: true })).toHaveCount(0);
  await expect(page.getByRole("link", { name: "Duyệt tài khoản" })).toHaveCount(0);
  expect(daGoi).toEqual([]);
});

test("Ô Tỉnh, Xã của tờ khai hiện tên từ /tinh-thanh của trang", async ({ page }) => {
  await dangNhap(page);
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
    r.fulfill({
      json: r.request().url().endsWith("/1")
        ? { wards: [{ code: 4, name: "Phường Ba Đình" }] }
        : [{ code: 1, name: "Thành phố Hà Nội" }],
    }),
  );
  await page.route("**/api/ho-so/h1", (r) =>
    r.fulfill({ json: { ...CHI_TIET, duLieuToKhai: { tinh: 1, xa: 4 }, bieuMau: { display: "form", components } } }),
  );
  await page.goto("/ho-so/h1");
  await expect(page.getByTestId("formio-form")).toHaveAttribute("data-ready", "true");
  await expect(page.getByTestId("formio-form")).toContainText("Thành phố Hà Nội");
  await expect(page.getByTestId("formio-form")).toContainText("Phường Ba Đình");
  // Chữ không bị cắt: ô không thấp hơn chiều cao tự nhiên của nó.
  const duCao = (e: HTMLElement | SVGElement) => {
    const cao = e.clientHeight;
    e.style.height = "auto";
    return cao >= e.clientHeight;
  };
  expect(await page.locator('select[name="data[xa]"]').evaluate(duCao)).toBe(true);
  expect(noiKhac).toEqual([]);
});
