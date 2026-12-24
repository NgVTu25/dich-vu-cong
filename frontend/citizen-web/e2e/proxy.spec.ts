/* Test chuyển tiếp API qua máy chủ Next.js. */
import { createServer, type Server } from "node:http";
import { expect, test } from "@playwright/test";

const BACKEND = new URL(process.env.E2E_API_URL!);
type Seen = { method?: string; url?: string; authorization?: string; body: string };

test.describe("Chuyển tiếp API qua Next.js", () => {
  let server: Server;
  let seen: Seen[];

  test.beforeEach(async () => {
    seen = [];
    server = createServer((req, res) => {
      let body = "";
      req.on("data", (chunk) => (body += chunk)).on("end", () => {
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

  test("Giữ nguyên method, đường dẫn, token, body và mã lỗi; không lộ địa chỉ backend", async ({ request }) => {
    const res = await request.post("/api/xac-thuc/dang-nhap?x=1", { headers: { Authorization: "Bearer t" }, data: { tenDangNhap: "u" } });
    expect(res.status()).toBe(409);
    expect(await res.json()).toEqual({ message: "từ backend" });
    expect(seen).toEqual([{ method: "POST", url: "/api/xac-thuc/dang-nhap?x=1", authorization: "Bearer t", body: '{"tenDangNhap":"u"}' }]);
    expect(JSON.stringify(res.headers())).not.toContain(BACKEND.host);
  });

  test("Request đúng 12 MB được chuyển đủ; lớn hơn thì trả 413 MSG-E013 và không gọi backend", async ({ request }) => {
    const gui = (soByte: number) =>
      request.post("/api/ho-so", { headers: { "Content-Type": "text/plain" }, data: "a".repeat(soByte) });
    expect((await gui(12 * 1024 * 1024)).status()).toBe(409);
    expect(seen[0].body.length).toBe(12 * 1024 * 1024);

    const res = await gui(12 * 1024 * 1024 + 1);
    expect(res.status()).toBe(413);
    expect(await res.json()).toEqual({ code: "MSG-E013", message: "Tệp không được vượt quá 10 MB." });
    expect(seen).toHaveLength(1);
  });

  test("Danh mục tỉnh/xã: thêm lại dấu / cuối cho danh sách tỉnh, tự thêm depth=2 cho xã", async ({ request }) => {
    await request.get("/tinh-thanh");
    await request.get("/tinh-thanh/1");
    expect(seen.map((r) => r.url)).toEqual(["/p/", "/p/1?depth=2"]);
  });
});

test("Backend không chạy thì trang đăng nhập hiện MSG-E999", async ({ page }) => {
  await page.goto("/dang-nhap");
  await page.getByLabel("Tên đăng nhập").fill("u");
  await page.getByLabel("Mật khẩu").fill("p");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
  await expect(page.getByTestId("form-error")).toHaveText("Hệ thống đang bận, vui lòng thử lại sau.");
});
