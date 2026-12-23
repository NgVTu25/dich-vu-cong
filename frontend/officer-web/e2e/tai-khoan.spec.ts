/* Test duyệt tài khoản người dân của cán bộ (F-OFF-014), giả lập API. */
import { expect, test, type Page } from "@playwright/test";

const USER = { id: "1", username: "canbo1", fullName: "Lê Văn Cường", role: "OFFICER", agency: "Công an phường Ba Đình" };
const ROW = {
  id: "a1", fullName: "Nguyễn Thị Hòa", citizenId: "001090000009", phone: "0912345678", email: "hoa@example.com",
  createdAt: "2026-12-16T01:00:00Z", status: "PENDING", inRegistry: true,
};
const listOf = (...items: object[]) => ({ items, page: 0, size: 20, totalItems: items.length, totalPages: 1 });

async function signIn(page: Page) {
  await page.addInitScript(() => localStorage.setItem("tthc.officer.token", "token-e2e"));
  await page.route("**/api/auth/me", (r) => r.fulfill({ json: USER }));
}

test("Chưa đăng nhập thì chuyển về trang đăng nhập", async ({ page }) => {
  await page.goto("/tai-khoan");
  await expect(page).toHaveURL("/dang-nhap");
});

test("Danh sách hiện tài khoản chờ duyệt và lọc theo trạng thái", async ({ page }) => {
  await signIn(page);
  await page.route("**/api/tai-khoan-cong-dan?*", (r) =>
    r.fulfill({ json: r.request().url().includes("status=PENDING") ? listOf(ROW) : listOf() }));
  await page.goto("/");
  await page.getByRole("link", { name: "Duyệt tài khoản" }).click();
  await expect(page.getByTestId("account-row")).toContainText(["Nguyễn Thị Hòa"]);
  await expect(page.getByTestId("account-row")).toContainText("16/12/2026 08:00");
  await page.getByTestId("status-filter").selectOption("REJECTED");
  await expect(page.getByText("Không có tài khoản.")).toBeVisible();
});

test("Phiên hết hạn giữa chừng (401) thì xóa token và về trang đăng nhập", async ({ page }) => {
  await signIn(page);
  await page.route("**/api/tai-khoan-cong-dan?*", (r) => r.fulfill({ status: 401, json: {} }));
  await page.goto("/tai-khoan");
  await expect(page).toHaveURL("/dang-nhap");
  expect(await page.evaluate(() => localStorage.getItem("tthc.officer.token"))).toBeNull();
});

const detailOf = (over: object = {}, account: object = {}) => ({
  account: {
    ...ROW, provinceCode: 1, provinceName: "Thành phố Hà Nội", wardCode: 8, wardName: "Phường Ngọc Hà",
    addressDetail: "Số 7", reviewedByName: null, reviewedAt: null, reviewNote: null, ...account,
  },
  registry: null,
  summary: { match: 1, mismatch: 0, empty: 0, notFound: 0 },
  items: [{ subject: "TAI_KHOAN", key: "fullName", label: "Họ và tên", type: "TEXT", submitted: "Nguyễn Thị Hòa", registry: "Nguyễn Thị Hoà", result: "MATCH" }],
  basicInfoMatched: true,
  basicInfoMismatches: [],
  ...over,
});

test("Mở chi tiết từ danh sách, hiện đối chiếu và báo không có dữ liệu dân cư", async ({ page }) => {
  await signIn(page);
  await page.route("**/api/tai-khoan-cong-dan?*", (r) => r.fulfill({ json: listOf(ROW) }));
  await page.route("**/api/tai-khoan-cong-dan/a1", (r) => r.fulfill({ json: detailOf() }));
  await page.goto("/tai-khoan");
  await page.getByRole("link", { name: ROW.fullName }).click();
  await expect(page.getByTestId("account-status")).toHaveText("Chờ duyệt");
  await expect(page.getByTestId("verification-row")).toContainText("Khớp");
  await expect(page.getByTestId("registry-info")).toContainText("Không có dữ liệu dân cư của số CCCD này.");
});

test("UT-S42 thông tin cơ bản lệch thì khóa nút Duyệt và nêu trường lệch", async ({ page }) => {
  await signIn(page);
  await page.route("**/api/tai-khoan-cong-dan/a1", (r) =>
    r.fulfill({ json: detailOf({ basicInfoMatched: false, basicInfoMismatches: ["Số điện thoại"] }) }));
  await page.goto("/tai-khoan/a1");
  await expect(page.getByTestId("basic-info-mismatch-warning")).toContainText("Số điện thoại");
  await expect(page.getByTestId("btn-approve")).toBeDisabled();
  await expect(page.getByTestId("btn-reject")).toBeEnabled();
});

test("UT-S31 duyệt thành công; UT-S32 từ chối bắt buộc có lý do", async ({ page }) => {
  await signIn(page);
  const sent: unknown[] = [];
  await page.route("**/api/tai-khoan-cong-dan/a1", (r) => r.fulfill({ json: detailOf() }));
  await page.route("**/api/tai-khoan-cong-dan/a1/review", (r) => {
    sent.push(r.request().postDataJSON());
    return r.fulfill({ json: detailOf({}, { status: "ACTIVE" }) });
  });
  page.on("dialog", (d) => d.accept());
  await page.goto("/tai-khoan/a1");
  await page.getByTestId("btn-reject").click();
  await expect(page.getByTestId("note-error")).toHaveText("Vui lòng nhập Lý do từ chối.");
  expect(sent).toEqual([]);
  await page.getByTestId("btn-approve").click();
  await expect(page.getByTestId("form-notice")).toHaveText("Đã duyệt tài khoản.");
  await expect(page.getByTestId("review-actions")).toBeHidden();
  expect(sent).toEqual([{ decision: "APPROVE" }]);
});

test("Từ chối phải xác nhận; bấm Hủy thì không gửi, đồng ý thì gửi lý do đã cắt khoảng trắng", async ({ page }) => {
  await signIn(page);
  const sent: unknown[] = [];
  await page.route("**/api/tai-khoan-cong-dan/a1", (r) => r.fulfill({ json: detailOf() }));
  await page.route("**/api/tai-khoan-cong-dan/a1/review", (r) => {
    sent.push(r.request().postDataJSON());
    return r.fulfill({ json: detailOf({}, { status: "REJECTED", reviewNote: "Sai CCCD" }) });
  });
  await page.goto("/tai-khoan/a1");
  await page.getByTestId("btn-reject").click();
  await expect(page.getByTestId("note-error")).toBeVisible();
  await page.getByLabel("Lý do từ chối").fill(" Sai CCCD ");

  const messages: string[] = [];
  page.once("dialog", (d) => { messages.push(d.message()); return d.dismiss(); });
  await page.getByTestId("btn-reject").click();
  await expect(page.getByTestId("note-error")).toBeHidden();
  expect(messages).toEqual(["Từ chối tài khoản này?"]);
  expect(sent).toEqual([]);

  page.once("dialog", (d) => d.accept());
  await page.getByTestId("btn-reject").click();
  await expect(page.getByTestId("form-notice")).toHaveText("Đã từ chối tài khoản.");
  await expect(page.getByTestId("account-status")).toHaveText("Đã từ chối");
  expect(sent).toEqual([{ decision: "REJECT", note: "Sai CCCD" }]);
});

test("Dữ liệu dân cư vừa đổi (400 MSG-E021) thì tải lại đối chiếu và khóa nút Duyệt", async ({ page }) => {
  await signIn(page);
  let changed = false;
  await page.route("**/api/tai-khoan-cong-dan/a1", (r) =>
    r.fulfill({ json: detailOf(changed ? { basicInfoMatched: false, basicInfoMismatches: ["Số điện thoại"] } : {}) }));
  await page.route("**/api/tai-khoan-cong-dan/a1/review", (r) => {
    changed = true;
    return r.fulfill({ status: 400, json: { code: "MSG-E021", message: "Không thể phê duyệt." } });
  });
  page.on("dialog", (d) => d.accept());
  await page.goto("/tai-khoan/a1");
  await page.getByTestId("btn-approve").click();
  await expect(page.getByText("Không thể phê duyệt.", { exact: true })).toBeVisible();
  await expect(page.getByTestId("basic-info-mismatch-warning")).toContainText("Số điện thoại");
  await expect(page.getByTestId("btn-approve")).toBeDisabled();
});

test("Cán bộ khác đã xử lý (409) thì báo lỗi và tải lại trạng thái mới", async ({ page }) => {
  await signIn(page);
  let processed = false;
  await page.route("**/api/tai-khoan-cong-dan/a1", (r) =>
    r.fulfill({ json: detailOf({}, processed ? { status: "REJECTED" } : {}) }));
  await page.route("**/api/tai-khoan-cong-dan/a1/review", (r) => {
    processed = true;
    return r.fulfill({ status: 409, json: { message: "Tài khoản không ở trạng thái chờ duyệt." } });
  });
  page.on("dialog", (d) => d.accept());
  await page.goto("/tai-khoan/a1");
  await page.getByLabel("Lý do từ chối").fill("Sai thông tin");
  await page.getByTestId("btn-reject").click();
  await expect(page.getByTestId("form-error")).toHaveText("Tài khoản không ở trạng thái chờ duyệt.");
  await expect(page.getByTestId("account-status")).toHaveText("Đã từ chối");
});
