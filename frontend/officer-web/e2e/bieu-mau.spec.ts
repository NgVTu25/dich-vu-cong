/* Test biểu mẫu thủ tục và trình thiết kế (F-OFF-010..012, UT-S83..UT-S95), giả lập API. */
import { expect, test, type Page } from "@playwright/test";

const ADMIN = { id: "9", tenDangNhap: "admin", hoTen: "Quản trị hệ thống", vaiTro: "ADMIN", donVi: null };
const CANBO = { ...ADMIN, id: "1", tenDangNhap: "canbo1", hoTen: "Lê Văn Cường", vaiTro: "OFFICER" };
const BIEU_MAU = {
  display: "form",
  components: [{ type: "textfield", key: "hoTen", label: "Họ tên", input: true, validate: { required: true } }],
};
const pb = (phienBan: number, trangThai: string, tenNguoiTao: string | null = "Quản trị hệ thống") => ({
  phienBan,
  trangThai,
  tenNguoiTao,
  ngayTao: "2026-12-26T01:00:00Z",
});
const danhSach = (trangThaiV4 = "DRAFT") => [
  {
    maThuTuc: "TAM_TRU",
    tenThuTuc: "Đăng ký tạm trú",
    danhSachPhienBan: [
      pb(4, trangThaiV4, null),
      pb(3, trangThaiV4 === "ACTIVE" ? "ARCHIVED" : "ACTIVE"),
      pb(2, "ARCHIVED"),
    ],
  },
  { maThuTuc: "TAM_VANG", tenThuTuc: "Khai báo tạm vắng", danhSachPhienBan: [pb(1, "ACTIVE")] },
];

/** Giả lập phiên đăng nhập và API biểu mẫu; trả về nhật ký các lời gọi ghi. */
async function gia(page: Page, user: object = ADMIN) {
  const daGui: { url: string; than: unknown }[] = [];
  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: user }));
  await page.route("**/api/thu-tuc", (r) => r.fulfill({ json: danhSach() }));
  await page.route("**/api/thu-tuc/*/phien-ban/*", (r) =>
    r.fulfill({ json: { phienBan: 3, trangThai: "ACTIVE", bieuMau: BIEU_MAU } }),
  );
  await page.route("**/api/thu-tuc/*/phien-ban", (r) => {
    daGui.push({ url: r.request().url(), than: r.request().postDataJSON() });
    return r.fulfill({ status: 201, json: { phienBan: 5 } });
  });
  return daGui;
}

async function keoTruong(page: Page, loai: string) {
  const nguon = page.locator(`.formio-scope [data-type="${loai}"]`).first();
  const dich = page.locator(".formio-scope .drag-container.formio-builder-form").first();
  await nguon.dragTo(dich);
}

test("UT-S83 danh sách phiên bản đúng thứ tự và nhãn", async ({ page }) => {
  await gia(page);
  await page.goto("/");
  await page.getByRole("link", { name: "Biểu mẫu" }).click();
  await expect(page.getByTestId("thu-tuc")).toHaveCount(2);
  const dong = page.getByTestId("thu-tuc").first().getByTestId("phien-ban");
  await expect(dong).toContainText(["Bản nháp", "Đang áp dụng", "Lưu trữ"]);
  await expect(dong.nth(0)).toContainText("—");
  await expect(dong.nth(0)).toContainText("26/12/2026 08:00");
  await expect(dong.nth(1).getByRole("button", { name: "Kích hoạt" })).toHaveCount(0);
  await page.screenshot({ path: "test-results/anh/bieu-mau-danh-sach.png", fullPage: true });
});

test("UT-S84 chỉ ADMIN được vào", async ({ page }) => {
  let soLanGoi = 0;
  await page.route("**/api/thu-tuc", (r) => {
    soLanGoi++;
    return r.fulfill({ json: [] });
  });
  await page.goto("/bieu-mau");
  await expect(page.getByRole("main").getByRole("link", { name: "đăng nhập" })).toBeVisible();
  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: CANBO }));
  await page.reload();
  await expect(page.getByTestId("form-error")).toHaveText("Bạn không có quyền sử dụng chức năng này.");
  await expect(page.getByRole("link", { name: "Biểu mẫu" })).toHaveCount(0);
  expect(soLanGoi).toBe(0);
});

test("UT-S85 xem trước và nhập thử, không gửi gì", async ({ page }) => {
  await gia(page);
  const post: string[] = [];
  page.on("request", (r) => {
    if (r.method() === "POST") post.push(r.url());
  });
  await page.goto("/bieu-mau");
  await page.getByRole("button", { name: "Xem trước" }).first().click();
  const khung = page.getByTestId("xem-truoc");
  await expect(khung.locator('[data-ready="true"]')).toBeVisible();
  await khung.getByRole("button", { name: "Kiểm tra thử" }).click();
  await expect(khung.locator(".formio-errors").first()).toContainText(/./);
  await expect(khung.getByText("Dữ liệu nhập thử hợp lệ.")).toHaveCount(0);
  await khung.getByRole("textbox").fill("An");
  await khung.getByRole("button", { name: "Kiểm tra thử" }).click();
  await expect(khung.getByText("Dữ liệu nhập thử hợp lệ.")).toBeVisible();
  await khung.getByRole("button", { name: "Đóng" }).click();
  await expect(khung).toHaveCount(0);
  expect(post).toEqual([]);
});

test("UT-S86 kích hoạt phải xác nhận, xong thì tải lại danh sách", async ({ page }) => {
  await gia(page);
  let daKichHoat = 0;
  await page.route("**/api/thu-tuc", (r) => r.fulfill({ json: danhSach(daKichHoat ? "ACTIVE" : "DRAFT") }));
  await page.route("**/api/thu-tuc/TAM_TRU/phien-ban/4/kich-hoat", (r) => {
    daKichHoat++;
    return r.fulfill({ status: 204 });
  });
  let dongY = false;
  page.on("dialog", (d) => (dongY ? d.accept() : d.dismiss()));
  await page.goto("/bieu-mau");
  const v4 = page.getByTestId("thu-tuc").first().getByTestId("phien-ban").first();
  await v4.getByRole("button", { name: "Kích hoạt" }).click();
  expect(daKichHoat).toBe(0);
  dongY = true;
  await v4.getByRole("button", { name: "Kích hoạt" }).click();
  await expect(page.getByTestId("form-notice")).toHaveText("Đã kích hoạt phiên bản 4.");
  await expect(v4).toContainText("Đang áp dụng");
  expect(daKichHoat).toBe(1);
});

test("UT-S87 lỗi API hiện đúng thông báo", async ({ page }) => {
  await gia(page);
  page.on("dialog", (d) => d.accept());
  let hong = true;
  await page.route("**/api/thu-tuc", (r) =>
    hong ? r.fulfill({ status: 500, json: {} }) : r.fulfill({ json: danhSach() }),
  );
  await page.goto("/bieu-mau");
  await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
  hong = false;
  await page.getByRole("button", { name: "Thử lại" }).click();
  await expect(page.getByTestId("thu-tuc")).toHaveCount(2);
  await page.route("**/api/thu-tuc/TAM_TRU/phien-ban/4/kich-hoat", (r) =>
    r.fulfill({ status: 400, json: { message: "Không thể kích hoạt vì biểu mẫu thiếu trường." } }),
  );
  const nut = page.getByRole("button", { name: "Kích hoạt" }).first();
  await nut.click();
  await expect(page.getByTestId("form-error")).toHaveText("Không thể kích hoạt vì biểu mẫu thiếu trường.");
  await expect(nut).toBeEnabled();
  let soLanTai = 0;
  page.on("request", (r) => {
    if (r.url().endsWith("/api/thu-tuc")) soLanTai++;
  });
  const kichHoat = "**/api/thu-tuc/TAM_TRU/phien-ban/4/kich-hoat";
  await page.route(kichHoat, (r) =>
    r.fulfill({ status: 404, json: { message: "Không tìm thấy phiên bản biểu mẫu." } }),
  );
  await nut.click();
  await expect(page.getByTestId("form-error")).toHaveText("Không tìm thấy phiên bản biểu mẫu.");
  await expect.poll(() => soLanTai).toBe(1);
  await page.route(kichHoat, (r) => r.fulfill({ status: 403 }));
  await nut.click();
  await expect(page.getByTestId("form-error")).toHaveText("Bạn không có quyền sử dụng chức năng này.");
  await page.route(kichHoat, (r) => r.abort());
  await nut.click();
  await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
  await expect(nut).toBeEnabled();
  await page.route("**/api/thu-tuc/TAM_TRU/phien-ban/3", (r) =>
    r.fulfill({ status: 404, json: { message: "Không tìm thấy phiên bản biểu mẫu." } }),
  );
  await page.getByRole("button", { name: "Xem trước" }).nth(1).click();
  await expect(page.getByTestId("form-error")).toHaveText("Không tìm thấy phiên bản biểu mẫu.");
});

test("UT-S88 thông báo đã lưu chỉ hiện một lần", async ({ page }) => {
  await gia(page);
  await page.goto("/bieu-mau?daLuu=4");
  await expect(page.getByTestId("form-notice")).toHaveText("Đã lưu phiên bản 4 (bản nháp).");
  await expect(page).toHaveURL("/bieu-mau");
  await page.reload();
  await expect(page.getByTestId("thu-tuc")).toHaveCount(2);
  await expect(page.getByTestId("form-notice")).toHaveCount(0);
  await page.goto("/bieu-mau?daLuu=abc");
  await expect(page.getByTestId("thu-tuc")).toHaveCount(2);
  await expect(page.getByTestId("form-notice")).toHaveCount(0);
});

test("UT-S89 mở từ phiên bản có sẵn hoặc biểu mẫu trắng", async ({ page }) => {
  await gia(page);
  await page.goto("/bieu-mau/TAM_TRU/thiet-ke?tu=3");
  await expect(page.getByTestId("trinh-thiet-ke").getByText("Họ tên")).toBeVisible();
  await expect(page.getByRole("button", { name: "Lưu phiên bản mới" })).toBeDisabled();
  await page.screenshot({ path: "test-results/anh/bieu-mau-thiet-ke.png", fullPage: true });
  await page.goto("/bieu-mau/TAM_TRU/thiet-ke");
  await expect(page.getByText("Biểu mẫu trắng")).toBeVisible();
  await expect(page.locator('.formio-scope [data-type="textfield"]').first()).toBeVisible();
  await expect(page.getByRole("button", { name: "Lưu phiên bản mới" })).toBeDisabled();
});

test("UT-S90 UT-S91 UT-S92 kéo thêm trường, xem trước rồi lưu", async ({ page }) => {
  const daGui = await gia(page);
  const loiTrang: string[] = [];
  page.on("pageerror", (e) => loiTrang.push(e.message));
  await page.goto("/bieu-mau/TAM_TRU/thiet-ke?tu=3");
  await expect(page.getByTestId("trinh-thiet-ke").getByText("Họ tên")).toBeVisible();
  const loai = await page
    .locator(".formio-scope .formcomponent[data-type]")
    .evaluateAll((ds) => ds.map((d) => d.getAttribute("data-type")).sort());
  expect(loai).toEqual([
    "checkbox",
    "columns",
    "datagrid",
    "datetime",
    "email",
    "htmlelement",
    "number",
    "panel",
    "radio",
    "select",
    "selectboxes",
    "textarea",
    "textfield",
  ]);
  await keoTruong(page, "textfield");
  const hop = page.locator(".formio-dialog");
  await expect(hop).toBeVisible();
  await expect(hop.getByText("Logic", { exact: true })).toHaveCount(0);
  await page.screenshot({ path: "test-results/anh/bieu-mau-hop-sua.png" });
  await hop.getByRole("button", { name: "Save" }).click();
  await expect(hop).toHaveCount(0);
  await page.getByRole("button", { name: "Xem trước" }).click();
  await expect(page.getByTestId("xem-truoc").getByRole("textbox")).toHaveCount(2);
  await page.getByTestId("xem-truoc").getByRole("textbox").first().fill("dữ liệu thử");
  await page.getByRole("button", { name: "Quay lại thiết kế" }).click();
  await page.getByRole("button", { name: "Lưu phiên bản mới" }).click();
  await expect(page.getByTestId("form-notice")).toHaveText("Đã lưu phiên bản 5 (bản nháp).");
  expect(daGui).toHaveLength(1);
  const than = JSON.stringify(daGui[0].than);
  expect(than).toContain('"hoTen"');
  expect((daGui[0].than as { bieuMau: { components: unknown[] } }).bieuMau.components).toHaveLength(2);
  expect(than).not.toContain("dữ liệu thử");

  // Mở lại cùng phiên bản trong cùng phiên trình duyệt: trình thiết kế dựng mới và lưu tiếp được.
  await page.getByTestId("thu-tuc").first().getByRole("link", { name: "Chỉnh sửa" }).nth(1).click();
  await expect(page.getByRole("button", { name: "Lưu phiên bản mới" })).toBeDisabled();
  await keoTruong(page, "textfield");
  await page.locator(".formio-dialog").getByRole("button", { name: "Save" }).click();
  await page.getByRole("button", { name: "Lưu phiên bản mới" }).click();
  await expect(page.getByTestId("form-notice")).toHaveText("Đã lưu phiên bản 5 (bản nháp).");
  expect(daGui).toHaveLength(2);
  expect(loiTrang).toEqual([]);
});

test("UT-S93 UT-S95 lưu lỗi thì giữ phần đang sửa; rời trang phải xác nhận", async ({ page }) => {
  await gia(page);
  await page.route("**/api/thu-tuc/TAM_TRU/phien-ban", (r) =>
    r.fulfill({ status: 400, json: { message: "Biểu mẫu không hợp lệ: khóa a bị trùng." } }),
  );
  await page.goto("/bieu-mau/TAM_TRU/thiet-ke?tu=3");
  await expect(page.getByTestId("trinh-thiet-ke").getByText("Họ tên")).toBeVisible();
  await keoTruong(page, "textfield");
  await page.locator(".formio-dialog").getByRole("button", { name: "Save" }).click();
  const luu = page.getByRole("button", { name: "Lưu phiên bản mới" });
  await luu.click();
  await expect(page.getByTestId("form-error")).toHaveText("Biểu mẫu không hợp lệ: khóa a bị trùng.");
  await expect(luu).toBeEnabled();
  await page.route("**/api/thu-tuc/TAM_TRU/phien-ban", (r) => r.fulfill({ status: 403 }));
  await luu.click();
  await expect(page.getByTestId("form-error")).toHaveText("Bạn không có quyền sử dụng chức năng này.");
  await page.route("**/api/thu-tuc/TAM_TRU/phien-ban", (r) => r.abort());
  await luu.click();
  await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
  await expect(luu).toBeEnabled();
  const hoi: string[] = [];
  page.on("dialog", (d) => {
    hoi.push(d.message());
    d.dismiss();
  });
  await page.getByRole("button", { name: "Quay lại danh sách" }).click();
  expect(hoi).toEqual(["Biểu mẫu có thay đổi chưa lưu. Bạn có chắc muốn rời trang?"]);
  await expect(page).toHaveURL(/thiet-ke/);
  await page.reload({ timeout: 3000 }).catch(() => {});
  expect(hoi).toHaveLength(2);
  await expect(page.getByTestId("trinh-thiet-ke").getByText("Text Field").last()).toBeVisible();
});

test("UT-S95 chưa sửa thì rời trang không hỏi", async ({ page }) => {
  await gia(page);
  const hoi: string[] = [];
  page.on("dialog", (d) => {
    hoi.push(d.type());
    d.accept();
  });
  await page.goto("/bieu-mau/TAM_TRU/thiet-ke?tu=3");
  await expect(page.getByTestId("trinh-thiet-ke").getByText("Họ tên")).toBeVisible();
  await page.reload();
  await page.getByRole("button", { name: "Quay lại danh sách" }).click();
  await expect(page).toHaveURL("/bieu-mau");
  expect(hoi).toEqual([]);
});

test("UT-S94 không mở trình thiết kế khi sai quyền, sai mã hoặc sai phiên bản", async ({ page }) => {
  await gia(page);
  await page.goto("/bieu-mau/KHONG_CO/thiet-ke");
  await expect(page.getByTestId("form-error")).toHaveText("Không tìm thấy thủ tục.");
  await page.route("**/api/thu-tuc/TAM_TRU/phien-ban/999", (r) =>
    r.fulfill({ status: 404, json: { message: "Không tìm thấy phiên bản biểu mẫu." } }),
  );
  await page.goto("/bieu-mau/TAM_TRU/thiet-ke?tu=999");
  await expect(page.getByTestId("form-error")).toHaveText("Không tìm thấy phiên bản biểu mẫu.");
  await expect(page.getByTestId("trinh-thiet-ke")).toHaveCount(0);
  await page.route("**/api/xac-thuc/toi", (r) => r.fulfill({ json: CANBO }));
  await page.reload();
  await expect(page.getByTestId("form-error")).toHaveText("Bạn không có quyền sử dụng chức năng này.");
});

test("UT-S93 hết phiên khi lưu thì vẫn giữ phần đang thiết kế", async ({ page }) => {
  await gia(page);
  await page.route("**/api/thu-tuc/TAM_TRU/phien-ban", (r) => r.fulfill({ status: 401, json: {} }));
  await page.goto("/bieu-mau/TAM_TRU/thiet-ke?tu=3");
  await expect(page.getByTestId("trinh-thiet-ke").getByText("Họ tên")).toBeVisible();
  await keoTruong(page, "textfield");
  await page.locator(".formio-dialog").getByRole("button", { name: "Save" }).click();
  await page.getByRole("button", { name: "Lưu phiên bản mới" }).click();
  await expect(page.getByRole("link", { name: "Đăng nhập lại ở thẻ mới" })).toBeVisible();
  await expect(page.getByTestId("trinh-thiet-ke").getByText("Text Field").last()).toBeVisible();
  await expect(page.getByRole("button", { name: "Lưu phiên bản mới" })).toBeEnabled();
});

test("UT-S95 rời bằng liên kết ở đầu trang cũng hỏi; khung xem trước đóng khi rời trang", async ({ page }) => {
  await gia(page);
  await page.goto("/bieu-mau");
  await page.getByRole("button", { name: "Xem trước" }).first().click();
  await expect(page.getByTestId("xem-truoc")).toBeVisible();
  await page.getByRole("link", { name: "Thống kê" }).click();
  await page.getByRole("link", { name: "Biểu mẫu" }).click();
  await expect(page.getByTestId("thu-tuc")).toHaveCount(2);
  await expect(page.getByTestId("xem-truoc")).toHaveCount(0);
  await page.getByTestId("thu-tuc").first().getByRole("link", { name: "Chỉnh sửa" }).nth(1).click();
  await expect(page.getByTestId("trinh-thiet-ke").getByText("Họ tên")).toBeVisible();
  await keoTruong(page, "textfield");
  await page.locator(".formio-dialog").getByRole("button", { name: "Save" }).click();
  const hoi: string[] = [];
  page.on("dialog", (d) => {
    hoi.push(d.message());
    d.dismiss();
  });
  await page.getByRole("link", { name: "Thống kê" }).click();
  expect(hoi).toEqual(["Biểu mẫu có thay đổi chưa lưu. Bạn có chắc muốn rời trang?"]);
  await expect(page).toHaveURL(/thiet-ke/);
});

test("UT-S113 chỉ bản nháp có nút Xóa; hỏi xác nhận, xóa xong tải lại danh sách", async ({ page }) => {
  await gia(page);
  let daXoa = 0;
  await page.route("**/api/thu-tuc", (r) => {
    const ds = danhSach();
    if (daXoa) ds[0].danhSachPhienBan.shift();
    return r.fulfill({ json: ds });
  });
  await page.route("**/api/thu-tuc/TAM_TRU/phien-ban/4", (r) => {
    if (r.request().method() === "DELETE") daXoa++;
    return r.fulfill({ status: 204 });
  });
  let dongY = false;
  page.on("dialog", (d) => (dongY ? d.accept() : d.dismiss()));
  await page.goto("/bieu-mau");
  const dong = page.getByTestId("thu-tuc").first().getByTestId("phien-ban");
  await expect(page.getByRole("button", { name: "Xóa" })).toHaveCount(1);
  await dong.first().getByRole("button", { name: "Xóa" }).click();
  expect(daXoa).toBe(0);
  dongY = true;
  await dong.first().getByRole("button", { name: "Xóa" }).click();
  await expect(page.getByTestId("form-notice")).toHaveText("Đã xóa bản nháp 4.");
  await expect(dong).toHaveCount(2);
  expect(daXoa).toBe(1);
});

test("UT-S114 xóa bản không còn là nháp: hiện lỗi và tải lại", async ({ page }) => {
  await gia(page);
  page.on("dialog", (d) => d.accept());
  let soLanTai = 0;
  await page.route("**/api/thu-tuc", (r) => {
    soLanTai++;
    return r.fulfill({ json: danhSach() });
  });
  await page.route("**/api/thu-tuc/TAM_TRU/phien-ban/4", (r) =>
    r.fulfill({ status: 409, json: { message: "Chỉ xóa được bản nháp." } }),
  );
  await page.goto("/bieu-mau");
  await expect(page.getByTestId("thu-tuc")).toHaveCount(2);
  const truoc = soLanTai;
  await page.getByRole("button", { name: "Xóa" }).click();
  await expect(page.getByTestId("form-error")).toHaveText("Chỉ xóa được bản nháp.");
  await expect.poll(() => soLanTai).toBeGreaterThan(truoc);
});
