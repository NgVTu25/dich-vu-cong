/* Test phiên đăng nhập qua máy chủ web bằng cookie HttpOnly (F-CM-004), backend giả lập ở E2E_API_URL. */
import { createServer, type Server } from "node:http";
import { expect, test, type BrowserContext, type Page } from "@playwright/test";

const COOKIE = "tthc_citizen_token";
const OTHER_COOKIE = "tthc_officer_token";
const OLD_KEY = "tthc.citizen.token";
const USER = { id: "1", tenDangNhap: "001090000001", hoTen: "Nguyễn Văn An", vaiTro: "CITIZEN" };

const ORIGIN = process.env.E2E_BASE_URL!;
const BACKEND_PORT = Number(new URL(process.env.E2E_API_URL!).port);
const TOKEN = "token-e2e";
const EXPIRES_AT = new Date(Date.now() + 3_600_000).toISOString();
const LOGIN_OK = { token: TOKEN, hetHanLuc: EXPIRES_AT, nguoiDung: USER };
const BUSY = "Hệ thống đang bận, vui lòng thử lại sau.";
const CREDENTIALS = { tenDangNhap: USER.tenDangNhap, matKhau: "mat-khau-gia-lap" };

type Reply = { status: number; body: object | string };
let server: Server | undefined;
let seen: { call: string; authorization?: string; cookie?: string }[];
let replies: Record<string, Reply>;

async function startBackend() {
  const s = createServer((req, res) => {
    const call = `${req.method} ${req.url}`;
    const { authorization, cookie } = req.headers;
    seen.push({ call, authorization, cookie });
    const { status, body } = replies[call] ?? { status: 200, body: {} };
    res.writeHead(status, { "Content-Type": "application/json" }).end(typeof body === "string" ? body : JSON.stringify(body));
  });
  await new Promise<void>((resolve, reject) => s.once("error", reject).listen(BACKEND_PORT, resolve));
  server = s;
}

async function stopBackend() {
  server?.closeAllConnections();
  await new Promise((resolve) => (server ? server.close(resolve) : resolve(null)));
  server = undefined;
}

// Trang chủ tải danh mục thủ tục; giả lập riêng để `seen` chỉ còn request về phiên.
test.beforeEach(({ page }) => page.route("**/api/thu-tuc", (r) => r.fulfill({ json: [] })));
test.beforeEach(async () => {
  seen = [];
  replies = {
    "POST /api/xac-thuc/dang-nhap": { status: 200, body: LOGIN_OK },
    "GET /api/xac-thuc/toi": { status: 200, body: USER },
  };
  await startBackend();
});
test.afterEach(stopBackend);

const header = (page: Page) => page.getByRole("banner");
const loginLink = (page: Page) => header(page).getByRole("link", { name: "Đăng nhập" });
const session = async (context: BrowserContext) => (await context.cookies()).find((c) => c.name === COOKIE);
const addCookie = (context: BrowserContext, name = COOKIE, value = TOKEN) =>
  context.addCookies([{ name, value, domain: "localhost", path: "/api", httpOnly: true, secure: true, sameSite: "Strict" }]);

async function login(page: Page) {
  await page.goto("/dang-nhap");
  return submitLogin(page);
}

async function submitLogin(page: Page) {
  await page.getByLabel("Tên đăng nhập").fill(CREDENTIALS.tenDangNhap);
  await page.getByLabel("Mật khẩu").fill(CREDENTIALS.matKhau);
  const response = page.waitForResponse("**/api/xac-thuc/dang-nhap");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
  return response;
}

test("UT-S45, UT-S46 đăng nhập: token chỉ nằm trong cookie HttpOnly", async ({ page, context }) => {
  const res = await login(page);
  expect(await res.json()).toEqual({ nguoiDung: USER, hetHanLuc: EXPIRES_AT });
  await expect(header(page)).toContainText(USER.hoTen);
  const readable = await page.evaluate(() => document.cookie + JSON.stringify({ ...localStorage, ...sessionStorage }));
  expect(readable).not.toContain(TOKEN);

  const cookie = await session(context);
  expect(cookie).toMatchObject({ value: TOKEN, httpOnly: true, secure: true, sameSite: "Strict", path: "/api" });
  expect(Math.abs(cookie!.expires - Date.parse(EXPIRES_AT) / 1000)).toBeLessThanOrEqual(1);
});

test("UT-S47 tải lại trang vẫn đăng nhập, BE nhận Bearer token", async ({ page }) => {
  await login(page);
  await expect(page).toHaveURL("/");
  await page.reload();
  await expect(header(page)).toContainText(USER.hoTen);
  expect(seen.at(-1)).toEqual({ call: "GET /api/xac-thuc/toi", authorization: `Bearer ${TOKEN}`, cookie: undefined });
});

test("UT-S48 đăng xuất xóa cookie; chưa đăng nhập vẫn trả 204", async ({ page, context }) => {
  await login(page);
  await header(page).getByRole("button", { name: "Đăng xuất" }).click();
  await expect(page).toHaveURL("/dang-nhap");
  expect(await session(context)).toBeUndefined();
  await page.reload();
  await expect(loginLink(page)).toBeVisible();
  const res = await context.request.post("/api/xac-thuc/dang-xuat", { headers: { Origin: ORIGIN } });
  expect(res.status()).toBe(204);
});

for (const [status, kept] of [[401, false], [403, true]] as const) {
  test(`UT-S49 BE trả ${status} thì cookie ${kept ? "còn" : "bị xóa"}`, async ({ context }) => {
    await addCookie(context);
    replies["GET /api/x"] = { status, body: { message: "từ backend" } };
    const res = await context.request.get("/api/x");
    expect(res.status()).toBe(status);
    expect(await res.json()).toEqual({ message: "từ backend" });
    expect(Boolean(await session(context))).toBe(kept);
  });
}

const badOrigins: [string, string | undefined][] = [
  ["thiếu", undefined],
  ["null", "null"],
  ["tên miền khác", "https://example.com"],
  ["cùng host khác cổng", "http://localhost:3999"],
];
for (const [title, origin] of badOrigins) {
  test(`UT-S50 Origin ${title}: trả 403, không gọi BE, cookie không đổi`, async ({ context }) => {
    await addCookie(context);
    for (const path of ["/api/xac-thuc/dang-nhap", "/api/xac-thuc/dang-xuat", "/api/x"]) {
      const res = await context.request.post(path, { headers: origin ? { Origin: origin } : {}, data: CREDENTIALS });
      expect(res.status(), path).toBe(403);
      expect(await res.json()).toEqual({ message: BUSY });
    }
    expect(seen).toEqual([]);
    expect((await session(context))?.value).toBe(TOKEN);
  });
}

test("UT-S51 có cookie của cả 2 web thì BE chỉ nhận token của web này", async ({ context }) => {
  await addCookie(context, OTHER_COOKIE, "token-web-khac");
  await addCookie(context);
  await context.request.get("/api/x");
  expect(seen).toEqual([{ call: "GET /api/x", authorization: `Bearer ${TOKEN}`, cookie: undefined }]);
});

test("UT-S52 bỏ qua Authorization do trình duyệt gửi", async ({ context }) => {
  await context.request.get("/api/x", { headers: { Authorization: "Bearer gia-mao" } });
  expect(seen).toEqual([{ call: "GET /api/x", authorization: undefined, cookie: undefined }]);
});

test("UT-S53 khách mở trang chủ: /api/xac-thuc/toi trả 204, không gọi BE", async ({ page }) => {
  const me = page.waitForResponse("**/api/xac-thuc/toi");
  await page.goto("/");
  expect((await me).status()).toBe(204);
  await expect(loginLink(page)).toBeVisible();
  expect(seen).toEqual([]);
});

for (const [status, body] of [
  [401, { message: "Sai tên đăng nhập hoặc mật khẩu" }],
  [403, { code: "MSG-E017", message: "Tài khoản đang chờ cán bộ duyệt. Vui lòng thử lại sau." }],
] as const) {
  test(`UT-S54 đăng nhập bị BE từ chối ${status}: trả nguyên lỗi, giữ cookie cũ`, async ({ context }) => {
    await addCookie(context);
    replies["POST /api/xac-thuc/dang-nhap"] = { status, body };
    const res = await context.request.post("/api/xac-thuc/dang-nhap", { headers: { Origin: ORIGIN }, data: CREDENTIALS });
    expect(res.status()).toBe(status);
    expect(await res.json()).toEqual(body);
    expect(seen).toEqual([{ call: "POST /api/xac-thuc/dang-nhap", authorization: undefined, cookie: undefined }]);
    expect((await session(context))?.value).toBe(TOKEN);
  });
}

const badLogins: [string, object | string][] = [
  ["không phải JSON", "<html>"],
  ["thiếu token", { ...LOGIN_OK, token: undefined }],
  ["thiếu nguoiDung", { ...LOGIN_OK, nguoiDung: undefined }],
  ["hetHanLuc sai", { ...LOGIN_OK, hetHanLuc: "sai" }],
];
for (const [title, body] of badLogins) {
  test(`UT-S55 BE trả đăng nhập ${title}: 502, không đặt cookie`, async ({ context }) => {
    replies["POST /api/xac-thuc/dang-nhap"] = { status: 200, body };
    const res = await context.request.post("/api/xac-thuc/dang-nhap", { headers: { Origin: ORIGIN }, data: CREDENTIALS });
    expect(res.status()).toBe(502);
    expect(await res.json()).toEqual({ message: BUSY });
    expect(await session(context)).toBeUndefined();
  });
}

test("UT-S56 BE không chạy: 502, cookie còn; BE chạy lại thì vẫn đăng nhập", async ({ page, context }) => {
  await addCookie(context);
  await stopBackend();
  expect((await login(page)).status()).toBe(502);
  await expect(page.getByTestId("form-error")).toHaveText(BUSY);
  const me = page.waitForResponse("**/api/xac-thuc/toi");
  await page.reload();
  expect((await me).status()).toBe(502);
  expect((await session(context))?.value).toBe(TOKEN);
  await startBackend();
  await page.reload();
  await expect(header(page)).toContainText(USER.hoTen);
});

test("UT-S57 lỗi mạng khi đăng xuất: ở lại trang, vẫn đăng nhập, hiện MSG-E999", async ({ page, context }) => {
  await addCookie(context);
  await page.route("**/api/xac-thuc/dang-xuat", (r) => r.abort());
  await page.goto("/");
  await header(page).getByRole("button", { name: "Đăng xuất" }).click();
  await expect(header(page).getByRole("alert")).toHaveText(BUSY);
  await expect(header(page)).toContainText(USER.hoTen);
  await expect(page).toHaveURL("/");
});

test("Đăng nhập lại thì thông báo lỗi đăng xuất cũ không còn", async ({ page }) => {
  await login(page);
  await expect(page).toHaveURL("/");
  await page.route("**/api/xac-thuc/dang-xuat", (r) => r.abort());
  await header(page).getByRole("button", { name: "Đăng xuất" }).click();
  await expect(header(page).getByRole("alert")).toBeVisible();
  await page.goBack();
  await expect(page).toHaveURL("/dang-nhap");
  await submitLogin(page);
  await expect(page).toHaveURL("/");
  await expect(header(page)).toContainText(USER.hoTen);
  await expect(header(page).getByRole("alert")).toHaveCount(0);
});

for (const path of ["/api/xac-thuc/%64ang-nhap", "/api/xac-thuc/dang-nhap;x=1", "/api/xac-thuc/lam-moi"]) {
  test(`${path} không đi vòng qua route đăng nhập: 404, không gọi BE`, async ({ context }) => {
    const res = await context.request.post(path, { headers: { Origin: ORIGIN }, data: CREDENTIALS });
    expect(res.status()).toBe(404);
    expect(seen).toEqual([]);
  });
}

test("UT-S58 xóa token cũ trong localStorage, coi như chưa đăng nhập", async ({ page }) => {
  await page.goto("/");
  await page.evaluate((key) => localStorage.setItem(key, "token-cu"), OLD_KEY);
  await page.reload();
  await expect(loginLink(page)).toBeVisible();
  expect(await page.evaluate((key) => localStorage.getItem(key), OLD_KEY)).toBeNull();
});

test("UT-S59 mọi response /api/... đều có Cache-Control: no-store", async ({ context }) => {
  replies["GET /api/loi-401"] = { status: 401, body: {} };
  const headers = { Origin: ORIGIN };
  const check = async (status: number, res: Awaited<ReturnType<typeof context.request.get>>) => {
    expect(res.status()).toBe(status);
    expect(res.headers()["cache-control"], String(status)).toBe("no-store");
  };
  await check(200, await context.request.get("/api/x"));
  await check(200, await context.request.post("/api/xac-thuc/dang-nhap", { headers, data: CREDENTIALS }));
  await check(204, await context.request.post("/api/xac-thuc/dang-xuat", { headers }));
  await check(204, await context.request.get("/api/xac-thuc/toi"));
  await check(401, await context.request.get("/api/loi-401"));
  await check(403, await context.request.post("/api/x"));
  await stopBackend();
  await check(502, await context.request.get("/api/x"));
});
