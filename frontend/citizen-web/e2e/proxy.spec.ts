/* Test chuyển tiếp API qua máy chủ Next.js. */
import { createServer, type Server } from "node:http";
import { expect, test } from "@playwright/test";

const BACKEND = new URL(process.env.E2E_API_URL!);
type Seen = { method?: string; url?: string; authorization?: string; body: string };

test.describe("Chuyển tiếp API qua Next.js", () => {
  let server: Server;
  let seen: Seen[];
  let khoaNhan: unknown[];

  test.beforeEach(async () => {
    seen = [];
    khoaNhan = [];
    server = createServer((req, res) => {
      let body = "";
      req.on("data", (chunk) => (body += chunk)).on("end", () => {
        khoaNhan.push(req.headers["x-internal-key"]);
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

  test("Chưa đăng nhập thì gắn khóa nội bộ, đã đăng nhập thì không; bỏ khóa do trình duyệt gửi; không gửi khóa cho API tỉnh/xã", async ({ request }) => {
    await request.get("/api/thu-tuc", { headers: { "X-Internal-Key": "gia-mao" } });
    await request.get("/api/ho-so", { headers: { "X-Internal-Key": "gia-mao", Cookie: "tthc_citizen_token=t" } });
    await request.get("/tinh-thanh/1");
    expect(seen[1].authorization).toBe("Bearer t");
    expect(khoaNhan).toEqual([process.env.INTERNAL_API_KEY, undefined, undefined]);
  });
});

test("Backend không chạy thì trang đăng nhập hiện MSG-E999", async ({ page }) => {
  await page.goto("/dang-nhap");
  await page.getByLabel("Tên đăng nhập").fill("u");
  await page.getByLabel("Mật khẩu").fill("p");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
  await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
});
