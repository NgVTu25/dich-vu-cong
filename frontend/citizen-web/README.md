# citizen-web: phân hệ người dân

```bash
cp .env.example .env.local   # sửa NEXT_PUBLIC_API_URL nếu citizen-api không chạy ở 8081
npm install
npm run dev                  # http://localhost:3000
npm run test:e2e             # Playwright, cần citizen-api đang chạy
```

Cấu trúc:
- `src/lib/api.ts`: hàm gọi API, tự gắn JWT, chuẩn hóa lỗi
- `src/components/AuthProvider.tsx`: trạng thái đăng nhập dùng chung
- `src/app/`: các trang (App Router): `/`, `/dang-nhap`, `/dang-ky`, `/thu-tuc/[code]`, `/thu-tuc/[code]/nop-ho-so` (nộp hồ sơ, form.io), `/ho-so` (hồ sơ của tôi), `/ho-so/[id]` (chi tiết hồ sơ)
- `e2e/`: test Playwright, chụp ảnh evidence
