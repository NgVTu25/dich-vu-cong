/* Test chuyển tiếp API qua máy chủ Next.js. */
import { createServer, type Server } from "node:http";
import { expect, test } from "@playwright/test";

const BACKEND = new URL(process.env.E2E_API_URL!);
type Seen = { method?: string; url?: string; authorization?: string; body: string };

test.describe("Chuyển tiếp API qua Next.js", () => {
  let server: Server;
  let seen: Seen[];
  let khoaNhan: unknown[];
  let ipNhan: unknown[];

  test.beforeEach(async () => {
    seen = [];
    khoaNhan = [];
    ipNhan = [];
    server = createServer((req, res) => {
      let body = "";
      req.on("data", (chunk) => (body += chunk)).on("end", () => {
        khoaNhan.push(req.headers["x-internal-key"]);
        ipNhan.push(req.headers["x-client-ip"]);
        seen.push({ method: req.method, url: req.url, authorization: req.headers.authorization, body });
        res.writeHead(409, { "Content-Type": "application/json" }).end(JSON.stringify({ message: "từ backend" }));
      });
    });
    await new Promise<void>((resolve, reject) => server.once("error", reject).listen(Number(BACKEND.port), resolve));
  });
  test.afterEach(() => {
    server.closeAllConnections();
    server.close();
  });

  test("Giữ nguyên method, đường dẫn, body và mã lỗi; không lộ địa chỉ backend", async ({ request }) => {
    const res = await request.post("/api/ho-so?x=1", { headers: { Origin: process.env.E2E_BASE_URL! }, data: { tenDangNhap: "u" } });
    expect(res.status()).toBe(409);
    expect(await res.json()).toEqual({ message: "từ backend" });
    expect(seen).toEqual([{ method: "POST", url: "/api/ho-so?x=1", authorization: undefined, body: '{"tenDangNhap":"u"}' }]);
    expect(JSON.stringify(res.headers())).not.toContain(BACKEND.host);
  });

  test("Danh mục tỉnh/xã: thêm lại dấu / cuối cho danh sách tỉnh, tự thêm depth=2 cho xã", async ({ request }) => {
    await request.get("/tinh-thanh");
    await request.get("/tinh-thanh/1");
    expect(seen.map((r) => r.url)).toEqual(["/p/", "/p/1?depth=2"]);
  });

  test("IP gửi backend là IP do proxy cuối ghi, bỏ X-Client-IP của trình duyệt", async ({ request }) => {
    await request.get("/api/thu-tuc", { headers: { "X-Forwarded-For": "1.1.1.1, 203.0.113.7", "X-Client-IP": "9.9.9.9" } });
    expect(ipNhan).toEqual(["203.0.113.7"]);
  });

  test("Luôn gắn khóa nội bộ, bỏ khóa do trình duyệt gửi; không gửi khóa cho API tỉnh/xã", async ({ request }) => {
    await request.get("/api/thu-tuc", { headers: { "X-Internal-Key": "gia-mao" } });
    await request.get("/api/ho-so", { headers: { "X-Internal-Key": "gia-mao", Cookie: "tthc_citizen_token=t" } });
    await request.get("/tinh-thanh/1");
    expect(seen[1].authorization).toBe("Bearer t");
    expect(khoaNhan).toEqual([process.env.INTERNAL_API_KEY, process.env.INTERNAL_API_KEY, undefined]);
  });
});

test("Backend không chạy thì trang đăng nhập hiện MSG-E999", async ({ page }) => {
  await page.goto("/dang-nhap");
  await page.getByLabel("Tên đăng nhập").fill("u");
  await page.getByLabel("Mật khẩu").fill("p");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
  await expect(page.getByTestId("form-error")).toHaveText(/^Hệ thống đang bận, vui lòng thử lại sau\. Mã tra cứu: [0-9a-f-]{36}$/);
});

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;

test.describe("Mã tra cứu (DD_F-CM-003)", () => {
  let server: Server;
  let maNhan: unknown[];

  test.beforeEach(async () => {
    maNhan = [];
    server = createServer((req, res) => {
      maNhan.push(req.headers["x-trace-id"]);
      const traLoi = (status: number, body: unknown) =>
        res.writeHead(status, { "Content-Type": "application/json" }).end(JSON.stringify(body));
      if (req.url === "/api/xac-thuc/toi") return traLoi(200, { id: "1", tenDangNhap: "u", hoTen: "Người Thử", vaiTro: "CITIZEN" });
      if (req.url?.startsWith("/api/ho-so?") || req.url === "/api/ho-so")
        return traLoi(500, { message: "Hệ thống đang bận, vui lòng thử lại sau.", traceId: "ma-loi-0001" });
      if (req.url?.startsWith("/api/ho-so/")) return traLoi(404, { message: "Không tìm thấy hồ sơ." });
      return traLoi(200, req.url === "/api/thu-tuc" ? [] : {});
    });
    await new Promise<void>((resolve, reject) => server.once("error", reject).listen(Number(BACKEND.port), resolve));
  });
  test.afterEach(() => {
    server.closeAllConnections();
    server.close();
  });

  test("UT-S102 mỗi lần gọi BE một mã mới, bỏ mã của trình duyệt", async ({ request }) => {
    for (let i = 0; i < 2; i++) await request.get("/api/thu-tuc", { headers: { "X-Trace-Id": "cua-trinh-duyet" } });
    expect(maNhan[0]).toMatch(UUID);
    expect(maNhan[1]).toMatch(UUID);
    expect(maNhan[0]).not.toBe(maNhan[1]);
  });

  test("UT-S103 lỗi 5xx hiện mã tra cứu, lỗi 404 thì không", async ({ page, context }) => {
    await context.addCookies([{ name: "tthc_citizen_token", value: "t", domain: "localhost", path: "/api", httpOnly: true, secure: true, sameSite: "Strict" }]);
    await page.goto("/ho-so");
    await expect(page.getByText("Mã tra cứu: ma-loi-0001")).toBeVisible();
    await page.goto("/ho-so/00000000-0000-0000-0000-000000000001");
    await expect(page.getByText("Không tìm thấy hồ sơ.")).toBeVisible();
    await expect(page.getByText("Mã tra cứu")).toHaveCount(0);
  });

  test("UT-S104 BE tắt lúc làm mới phiên thì vẫn có mã tra cứu", async ({ request }) => {
    server.closeAllConnections();
    server.close();
    const res = await request.get("/api/ho-so", { headers: { Cookie: "tthc_citizen_refresh=r" } });
    expect(res.status()).toBe(502);
    expect((await res.json()).traceId).toMatch(UUID);
  });

  test("UT-S104 BE trả đăng nhập sai cấu trúc thì có mã tra cứu", async ({ request }) => {
    const res = await request.post("/api/xac-thuc/dang-nhap", { headers: { Origin: process.env.E2E_BASE_URL! }, data: {} });
    expect(res.status()).toBe(502);
    expect((await res.json()).traceId).toBe(maNhan[0]);
  });
});
