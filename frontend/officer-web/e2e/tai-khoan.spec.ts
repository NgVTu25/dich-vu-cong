/* DD-SCR-OFF-004, 005 – duyệt tài khoản người dân (UT-S30..UT-S32). */
import { expect, test, type Page } from "@playwright/test";
import { citizenLogin, evidence, loginOfficer, randomCitizenId, registerCitizen, sql } from "./helpers";

async function openAccount(page: Page, fullName: string) {
  await page.getByTestId("nav-accounts").click();
  const row = page.getByTestId("account-row").filter({ hasText: fullName });
  await expect(row).toHaveCount(1);
  await row.getByRole("link", { name: fullName }).click();
  await expect(page.getByRole("heading", { name: `Duyệt tài khoản: ${fullName}` })).toBeVisible();
}

test("UT-S30 danh sách chờ duyệt có tài khoản mới; lọc Đã duyệt có 001090000001", async ({ page }) => {
  const cccd = randomCitizenId();
  const name = `Người Chờ ${cccd.slice(-4)}`;
  await registerCitizen(cccd, name);
  await loginOfficer(page);
  await page.getByTestId("nav-accounts").click();
  const row = page.getByTestId("account-row").filter({ hasText: cccd });
  await expect(row).toContainText(name);
  await expect(row.getByTestId("in-registry")).toHaveText("Không có");
  await evidence(page, "21-can-bo-tai-khoan-cho-duyet");
  await page.getByTestId("status-filter").filter({ visible: true }).selectOption("ACTIVE");
  await expect(page.getByTestId("account-row").filter({ hasText: "001090000001" })).toContainText("Nguyễn Văn An");
});

test("UT-S31 duyệt tài khoản thì người dân đăng nhập được", async ({ page }) => {
  const cccd = randomCitizenId();
  const name = `Người Duyệt ${cccd.slice(-4)}`;
  sql(`INSERT INTO CONG_DAN (SO_CCCD, HO_TEN, NGAY_SINH, GIOI_TINH, SO_DIEN_THOAI, NGUOI_TAO, NGUOI_SUA)
    SELECT '${cccd}', '${name}', '1994-11-02', 'NU', '0912345678', ID, ID FROM NGUOI_DUNG WHERE TEN_DANG_NHAP = 'canbo1'`);
  try {
    await registerCitizen(cccd, name);
    expect((await citizenLogin(cccd)).status).toBe(403);

    await loginOfficer(page);
    await openAccount(page, name);
    await expect(page.getByTestId("registry-info")).toContainText(name);
    await evidence(page, "22-can-bo-xem-tai-khoan");
    page.once("dialog", (d) => d.accept());
    await page.getByRole("button", { name: "Duyệt", exact: true }).click();
    await expect(page.getByTestId("form-notice")).toHaveText("Đã duyệt tài khoản.");
    await expect(page.getByTestId("account-status")).toHaveText("Đã duyệt");
    await expect(page.getByTestId("review-actions")).toHaveCount(0);
    await evidence(page, "23-can-bo-duyet-tai-khoan");
    expect((await citizenLogin(cccd)).status).toBe(200);
  } finally {
    sql(`DELETE FROM CONG_DAN WHERE SO_CCCD = '${cccd}'`);
  }
});

test("UT-S32 từ chối: bắt buộc lý do, người dân thấy lý do khi đăng nhập", async ({ page }) => {
  const cccd = randomCitizenId();
  const name = `Người Từ Chối ${cccd.slice(-4)}`;
  await registerCitizen(cccd, name);
  await loginOfficer(page);
  await openAccount(page, name);

  let calls = 0;
  page.on("request", (r) => {
    if (r.url().includes("/review")) calls++;
  });
  await page.getByRole("button", { name: "Từ chối" }).click();
  await expect(page.getByTestId("note-error")).toHaveText("Vui lòng nhập Lý do từ chối.");
  expect(calls).toBe(0);

  await page.getByLabel("Lý do từ chối").fill("Không có trong dữ liệu dân cư");
  page.once("dialog", (d) => d.accept());
  await page.getByRole("button", { name: "Từ chối" }).click();
  await expect(page.getByTestId("form-notice")).toHaveText("Đã từ chối tài khoản.");
  await expect(page.getByTestId("account-status")).toHaveText("Đã từ chối");
  await evidence(page, "24-can-bo-tu-choi-tai-khoan");
  expect(await citizenLogin(cccd)).toEqual({
    status: 403,
    message: "Tài khoản đã bị từ chối. Lý do: Không có trong dữ liệu dân cư",
  });
});
